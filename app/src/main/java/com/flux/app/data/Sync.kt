package com.flux.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface SyncState {
    /** app/google-services.json is missing: the app stays fully local. */
    data object Disabled : SyncState
    /** Turned off in Settings. */
    data object Off : SyncState
    /** Firebase session is gone for the current account (sign in with the password again). */
    data object SignedOut : SyncState
    data class Online(val email: String) : SyncState
    data class Error(val message: String) : SyncState
}

/** Result of creating the Firebase side of a new account. `error` is an L10n key. */
data class RemoteAuth(val uid: String?, val error: String? = null)

/** Result of signing in on a device where the account does not exist yet. */
data class RemoteSignIn(val account: AccountEntity?, val error: String? = null)

/**
 * Firestore mirror of chats and messages. Room stays the source the UI reads; this class listens to
 * Firestore and writes changes into Room, and pushes local sends / state changes up.
 *
 * Data layout:
 *   users/{uid}                                name, username, email, bio, createdAt
 *   chats/{chatId}                             kind, title, about, members, peerUid, lastMessage, lastActivity
 *   chats/{chatId}/messages/{messageId}        senderUid, text, kind, createdAt, readBy, ...
 *   chats/{chatId}/members/{uid}               pinned, muted, draft, lastReadAt
 *
 * chatId: dm_<uid>_<uid> for DMs, saved_<uid> for Saved Messages, g_<groupKey> for groups.
 * Photos, voice notes and files stay on the device that sent them (no Storage selected yet).
 */
class SyncRepo(private val context: Context, private val db: FluxDatabase, private val settings: SettingsRepo) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val configured: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()

    private val auth: FirebaseAuth? get() = if (configured) FirebaseAuth.getInstance() else null
    private val fdb: FirebaseFirestore? get() = if (configured) FirebaseFirestore.getInstance() else null

    private val _state = MutableStateFlow<SyncState>(if (configured) SyncState.Off else SyncState.Disabled)
    val state: StateFlow<SyncState> = _state

    private var uid: String? = null
    private var meId: String? = null
    private var me: AccountEntity? = null
    private var job: Job? = null
    private var chatsListener: ListenerRegistration? = null
    private var giftsListener: ListenerRegistration? = null
    private val chatListeners = HashMap<String, ListenerRegistration>()
    private val extra = mutableListOf<ListenerRegistration>()
    private val peerListeners = HashMap<String, ListenerRegistration>()
    private val lastRead = HashMap<String, Long>()
    /** Chat documents deleted on this phone; they are not re-created by the listeners. */
    private val prefs = context.getSharedPreferences("flux_sync", Context.MODE_PRIVATE)

    private fun hiddenIds(): Set<String> = prefs.getStringSet("hidden.chats", emptySet()) ?: emptySet()

    fun hideChat(chat: ChatEntity) {
        val sid = chat.syncId ?: return
        prefs.edit().putStringSet("hidden.chats", hiddenIds() + sid).apply()
    }

    private fun unhide(sid: String) {
        val ids = hiddenIds()
        if (sid in ids) prefs.edit().putStringSet("hidden.chats", ids - sid).apply()
    }

    // ------------------------------------------------------------------------------------------
    // Auth
    // ------------------------------------------------------------------------------------------

    /**
     * Creates the Firebase user for a new account and its profile document. When Firebase is not
     * configured or unreachable the account is still created locally (uid null).
     */
    suspend fun createUser(email: String, password: String, name: String, username: String,
                           bio: String, createdAt: Long): RemoteAuth = withContext(Dispatchers.IO) {
        val a = auth ?: return@withContext RemoteAuth(null)
        try {
            val res = a.createUserWithEmailAndPassword(email.trim(), password).await()
            val u = res.user?.uid ?: return@withContext RemoteAuth(null)
            fdb?.collection("users")?.document(u)?.set(
                mapOf("name" to name, "username" to username, "email" to email.trim().lowercase(),
                    "bio" to bio, "createdAt" to createdAt)
            )?.await()
            RemoteAuth(u)
        } catch (e: FirebaseAuthUserCollisionException) {
            // The address already belongs to an account created on another phone.
            RemoteAuth(null, "email_taken")
        } catch (e: FirebaseAuthWeakPasswordException) {
            RemoteAuth(null, "password_min_8")
        } catch (e: Exception) {
            RemoteAuth(null)
        }
    }

    /** Local sign-in: attach the Firebase user with the same address and password (best effort). */
    suspend fun linkSignIn(account: AccountEntity, password: String) = withContext(Dispatchers.IO) {
        val a = auth ?: return@withContext
        try {
            val res = a.signInWithEmailAndPassword(account.email, password).await()
            val u = res.user?.uid ?: return@withContext
            val fresh = account.copy(firebaseUid = u)
            if (account.firebaseUid != u) db.accounts().update(fresh)
            // A user registered here before Firebase was added has no profile document yet.
            val exists = try { fdb?.collection("users")?.document(u)?.get()?.await()?.exists() } catch (e: Exception) { true }
            if (exists != true) publishProfile(fresh)
        } catch (e: FirebaseAuthInvalidUserException) {
            // Account created before Firebase was added: register it now with the same password.
            try {
                val res = a.createUserWithEmailAndPassword(account.email, password).await()
                val u = res.user?.uid ?: return@withContext
                db.accounts().update(account.copy(firebaseUid = u))
                db.accounts().get(account.id)?.let { publishProfile(it) }
            } catch (e2: Exception) { }
        } catch (e: Exception) {
            // Offline, or the Firebase password differs from the local one.
        }
        Unit
    }

    /** Sign-in on a phone where this account does not exist yet: Firebase Auth + the users document. */
    suspend fun remoteAccount(email: String, password: String): RemoteSignIn = withContext(Dispatchers.IO) {
        val a = auth ?: return@withContext RemoteSignIn(null, "account_not_found")
        val res = try {
            a.signInWithEmailAndPassword(email.trim(), password).await()
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            return@withContext RemoteSignIn(null, "wrong_password")
        } catch (e: FirebaseAuthInvalidUserException) {
            return@withContext RemoteSignIn(null, "account_not_found")
        } catch (e: Exception) {
            return@withContext RemoteSignIn(null, "account_not_found")
        }
        val u = res.user?.uid ?: return@withContext RemoteSignIn(null, "account_not_found")
        val doc = try { fdb?.collection("users")?.document(u)?.get()?.await() } catch (e: Exception) { null }
        val fallback = email.trim().substringBefore('@').replaceFirstChar { it.uppercase() }
        val local = AccountEntity(
            id = UUID.randomUUID().toString(),
            name = doc?.getString("name") ?: fallback,
            username = doc?.getString("username") ?: ("user_" + u.take(8)).lowercase(),
            email = doc?.getString("email") ?: email.trim().lowercase(),
            bio = doc?.getString("bio") ?: "",
            createdAt = doc?.getLong("createdAt") ?: System.currentTimeMillis(),
            firebaseUid = u,
        )
        db.accounts().insert(local)
        // Accounts created before the profile document existed: publish one now.
        if (doc == null || !doc.exists()) publishProfile(local)
        RemoteSignIn(local)
    }

    suspend fun updatePassword(newPassword: String) = withContext(Dispatchers.IO) {
        try { auth?.currentUser?.updatePassword(newPassword)?.await() } catch (e: Exception) { /* needs recent login */ }
        Unit
    }

    suspend fun publishProfile(account: AccountEntity) = withContext(Dispatchers.IO) {
        val u = account.firebaseUid ?: uid ?: return@withContext
        try {
            fdb?.collection("users")?.document(u)?.set(
                mapOf("name" to account.name, "username" to account.username, "bio" to account.bio,
                    "email" to account.email, "createdAt" to account.createdAt), SetOptions.merge()
            )?.await()
        } catch (e: Exception) { }
        Unit
    }

    /** Removes the Firebase user (profile document and sign-in); chats stay for the other side. */
    suspend fun deleteRemote(account: AccountEntity) = withContext(Dispatchers.IO) {
        stopListeners()
        try { fdb?.collection("users")?.document(account.firebaseUid ?: uid ?: "")?.delete()?.await() } catch (e: Exception) { }
        try { auth?.currentUser?.delete()?.await() } catch (e: Exception) { }
        Unit
    }

    // ------------------------------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------------------------------

    fun start(account: AccountEntity) {
        if (!configured) { _state.value = SyncState.Disabled; return }
        if (!settings.state.value.syncEnabled) { stopListeners(); me = account; meId = account.id; _state.value = SyncState.Off; return }
        val a = auth ?: return
        val current = a.currentUser
        me = account
        meId = account.id
        val linked = account.firebaseUid
        val useUid = when {
            current == null -> null
            current.uid == linked -> current.uid
            // Session restored while the Firebase user is the same person: adopt the UID.
            linked == null && current.email?.equals(account.email, ignoreCase = true) == true -> current.uid
            else -> null
        }
        if (useUid == null) {
            stopListeners()
            uid = linked
            _state.value = SyncState.SignedOut
            return
        }
        if (linked != useUid) scope.launch { db.accounts().get(account.id)?.let { db.accounts().update(it.copy(firebaseUid = useUid)) } }
        attach(account, useUid)
    }

    /** Re-evaluates after the sync toggle changed. */
    fun restart() {
        val account = me ?: return
        if (settings.state.value.syncEnabled) start(account) else { stopListeners(); _state.value = if (configured) SyncState.Off else SyncState.Disabled }
    }

    fun stop() {
        job?.cancel(); job = null
        stopListeners()
        scope.launch { try { auth?.signOut() } catch (e: Exception) { } }
        uid = null
        _state.value = if (configured) SyncState.Off else SyncState.Disabled
    }

    private fun stopListeners() {
        chatsListener?.remove(); chatsListener = null
        giftsListener?.remove(); giftsListener = null
        chatListeners.values.forEach { it.remove() }; chatListeners.clear()
        extra.forEach { it.remove() }; extra.clear()
        peerListeners.values.forEach { it.remove() }; peerListeners.clear()
        lastRead.clear()
    }

    private fun attach(account: AccountEntity, u: String) {
        stopListeners()
        uid = u
        _state.value = SyncState.Online(account.email)
        job?.cancel()
        job = scope.launch {
            val fs = fdb ?: return@launch
            try {
                publishProfile(account)
                pushLocalChats(account, u)
                backfillMessages(account, u)
                pushLocalGifts(account, u)
                extra += fs.collection("users").document(u).addSnapshotListener { doc, _ ->
                    if (doc != null && doc.exists()) scope.launch { applyUser(account.id, doc) }
                }
                chatsListener = fs.collection("chats").whereArrayContains("members", u)
                    .addSnapshotListener { snap, err ->
                        when {
                            err != null -> _state.value = SyncState.Error(err.message ?: "sync error")
                            snap != null -> scope.launch { applyChats(account.id, u, snap) }
                        }
                    }
                giftsListener = fs.collection("gifts").whereEqualTo("ownerUid", u)
                    .addSnapshotListener { snap, _ -> if (snap != null) scope.launch { applyGifts(account.id, u, snap) } }
            } catch (e: Exception) {
                _state.value = SyncState.Error(e.message ?: "sync error")
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // Local -> remote
    // ------------------------------------------------------------------------------------------

    private suspend fun targetId(chat: ChatEntity, u: String): String? = when (chat.kind) {
        "saved" -> "saved_$u"
        "direct" -> {
            val peerUid = chat.peerUid ?: chat.peerId?.let { db.accounts().get(it)?.firebaseUid }
            if (peerUid == null) null else "dm_" + listOf(u, peerUid).sorted().joinToString("_")
        }
        else -> chat.peerId?.let { "g_$it" }
    }

    private suspend fun memberUids(chat: ChatEntity, u: String): List<String> = when (chat.kind) {
        "saved" -> listOf(u)
        "direct" -> {
            val peerUid = chat.peerUid ?: chat.peerId?.let { db.accounts().get(it)?.firebaseUid }
            if (peerUid == null) listOf(u) else listOf(u, peerUid)
        }
        else -> chat.members.split(",").filter { it.isNotBlank() }
            .mapNotNull { db.accounts().get(it)?.firebaseUid }.plus(u).distinct()
    }

    /** Gives every local chat of this account a Firestore document (first sync, or a chat created offline). */
    private suspend fun pushLocalChats(account: AccountEntity, u: String) {
        for (chat in db.chats().unsynced(account.id)) pushChatNow(chat, account, u)
    }

    private suspend fun pushChatNow(chat: ChatEntity, account: AccountEntity, u: String): String? {
        val fs = fdb ?: return null
        val sid = targetId(chat, u) ?: return null
        // Opening or messaging the chat again brings it back after a local delete.
        unhide(sid)
        val members = memberUids(chat, u)
        if (chat.kind != "direct" && chat.kind != "saved" && members.size <= 1) return null
        val peerUid = if (chat.kind == "direct") members.firstOrNull { it != u } else null
        return try {
            fs.collection("chats").document(sid).set(
                mapOf(
                    "kind" to chat.kind, "title" to chat.title, "about" to chat.about, "username" to chat.username,
                    // Union, so a member's device never drops the others from the list.
                    "members" to com.google.firebase.firestore.FieldValue.arrayUnion(*members.toTypedArray()),
                    "peerUid" to peerUid, "groupPeer" to chat.peerId,
                    "lastMessage" to chat.lastMessageText, "lastActivity" to chat.lastActivity,
                    "createdAt" to chat.lastActivity,
                ), SetOptions.merge()
            ).await()
            db.chats().get(chat.id)?.let { db.chats().upsert(it.copy(syncId = sid, peerUid = peerUid ?: it.peerUid)) }
            sid
        } catch (e: Exception) {
            null
        }
    }

    /** A chat was created (direct / group / channel) or its title changed. */
    suspend fun pushChat(chat: ChatEntity, account: AccountEntity) = withContext(Dispatchers.IO) {
        val u = uid ?: return@withContext
        pushChatNow(db.chats().get(chat.id) ?: chat, account, u)
        Unit
    }

    // ------------------------------------------------------------------------------------------
    // Public channel handles (@username -> flux.app/@username)
    // ------------------------------------------------------------------------------------------

    /** True when nobody has claimed this channel @username (checked in Firestore when signed in). */
    suspend fun handleAvailable(username: String): Boolean = withContext(Dispatchers.IO) {
        val fs = fdb ?: return@withContext true
        if (auth?.currentUser == null) return@withContext true
        try {
            !fs.collection("handles").document(username.trim().removePrefix("@").lowercase()).get().await().exists()
        } catch (e: Exception) {
            true // offline: the local check is all we have
        }
    }

    /** Reserves the handle for a channel. Returns an L10n key when it is already taken. */
    suspend fun claimHandle(username: String, chatId: String): String? = withContext(Dispatchers.IO) {
        val fs = fdb ?: return@withContext null
        val u = uid ?: auth?.currentUser?.uid ?: return@withContext null
        val key = username.trim().removePrefix("@").lowercase()
        try {
            val ref = fs.collection("handles").document(key)
            if (ref.get().await().exists()) return@withContext "username_taken"
            ref.set(mapOf("chatId" to chatId, "uid" to u, "username" to key, "createdAt" to System.currentTimeMillis())).await()
            null
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            // A racing client created it first: the rules turn the overwrite into PERMISSION_DENIED.
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) "username_taken" else null
        } catch (e: Exception) {
            null // offline: the local username still works
        }
    }

    /** Sends one message. Returns nothing: Room is already updated locally. */
    suspend fun pushMessage(chat: ChatEntity, sender: AccountEntity, m: MessageEntity, preview: String,
                            incomingText: String? = null) = withContext(Dispatchers.IO) {
        val u = uid ?: return@withContext
        val fs = fdb ?: return@withContext
        val syncId = m.syncId ?: return@withContext
        val fresh = db.chats().get(chat.id) ?: chat
        val sid = fresh.syncId ?: pushChatNow(fresh, sender, u) ?: return@withContext
        try {
            fs.collection("chats").document(sid).collection("messages").document(syncId)
                .set(messageData(m, u, sender.name, incomingText), SetOptions.merge()).await()
            fs.collection("chats").document(sid).set(
                mapOf("lastMessage" to preview, "lastActivity" to m.createdAt), SetOptions.merge()
            ).await()
        } catch (e: Exception) { }
        Unit
    }

    private fun messageData(m: MessageEntity, u: String, senderName: String, incomingText: String? = null): Map<String, Any?> = mapOf(
        "senderUid" to u, "senderName" to senderName, "kind" to m.kind, "text" to m.text,
        "textIncoming" to incomingText,
        "fileName" to m.fileName, "fileSize" to m.fileSize, "duration" to m.duration,
        "giftCatalogId" to m.giftCatalogId, "giftId" to m.giftId, "createdAt" to m.createdAt,
        "replyText" to m.replyText, "replySender" to m.replySender,
    )

    /** Uploads this account's earlier messages so a new phone gets its history back (once per account). */
    private suspend fun backfillMessages(account: AccountEntity, u: String) {
        val fs = fdb ?: return
        if (prefs.getBoolean("backfilled.$u", false)) return
        for (chat in db.chats().forOwnerOnce(account.id)) {
            val sid = chat.syncId ?: continue
            val mine = db.messages().allForChat(chat.id).filter { it.senderId == account.id }.takeLast(300)
            for (m in mine) {
                val mid = m.syncId ?: continue
                try {
                    fs.collection("chats").document(sid).collection("messages").document(mid)
                        .set(messageData(m, u, account.name), SetOptions.merge()).await()
                } catch (e: Exception) { }
            }
        }
        prefs.edit().putBoolean("backfilled.$u", true).apply()
    }

    // ------------------------------------------------------------------------------------------
    // Gifts
    // ------------------------------------------------------------------------------------------

    /** A local id -> Firebase uid; null when the local account is not linked yet. */
    private suspend fun uidOf(localId: String?): String? {
        if (localId == null) return null
        val acc = db.accounts().get(localId) ?: return localId // already a Firebase uid
        return acc.firebaseUid
    }

    private suspend fun pushLocalGifts(account: AccountEntity, u: String) {
        for (g in db.gifts().allOnce()) {
            val owner = uidOf(g.ownerId)
            val sender = uidOf(g.senderId)
            if (owner != u && sender != u) continue
            pushGiftNow(g, owner, sender)
        }
    }

    private suspend fun pushGiftNow(g: OwnedGiftEntity, ownerUid: String?, senderUid: String?): Boolean {
        val fs = fdb ?: return false
        // Without the owner's Firebase uid the gift cannot be delivered yet; it is uploaded once
        // that account is linked (from its own session).
        if (ownerUid == null) return false
        return try {
            fs.collection("gifts").document(g.id).set(giftData(g, ownerUid, senderUid), SetOptions.merge()).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun giftData(g: OwnedGiftEntity, ownerUid: String?, senderUid: String?): Map<String, Any?> = mapOf(
        "ownerUid" to ownerUid, "senderUid" to senderUid, "catalogId" to g.catalogId,
        "senderName" to g.senderName, "note" to g.note, "serial" to g.serial, "createdAt" to g.createdAt,
        "nftModel" to g.nftModel, "nftBackdrop" to g.nftBackdrop, "nftPattern" to g.nftPattern,
        "nftNumber" to g.nftNumber, "nftOwnerName" to g.nftOwnerName, "upgradedAt" to g.upgradedAt,
        "nftIssued" to g.nftIssued, "nftTotal" to g.nftTotal, "nftValueStars" to g.nftValueStars,
        "worn" to g.worn, "pinned" to g.isPinned, "hidden" to g.hidden,
    )

    /** Called by GiftRepo after every change, so gifts survive a reinstall and reach another phone. */
    suspend fun pushGift(gift: OwnedGiftEntity) = withContext(Dispatchers.IO) {
        if (uid == null) return@withContext
        pushGiftNow(gift, uidOf(gift.ownerId), uidOf(gift.senderId))
        Unit
    }

    /** Wear changes several gifts of one owner (only one is worn), so push the whole set. */
    suspend fun pushGiftsOf(ownerId: String) = withContext(Dispatchers.IO) {
        if (uid == null) return@withContext
        for (g in db.gifts().allOnce()) if (g.ownerId == ownerId) pushGiftNow(g, uidOf(g.ownerId), uidOf(g.senderId))
        Unit
    }

    suspend fun deleteGift(id: String) = withContext(Dispatchers.IO) {
        if (uid == null) return@withContext
        try { fdb?.collection("gifts")?.document(id)?.delete()?.await() } catch (e: Exception) { }
        Unit
    }

    private suspend fun applyGifts(meId: String, u: String, snap: QuerySnapshot) {
        for (doc in snap.documents) {
            val ownerUid = doc.getString("ownerUid") ?: continue
            val existing = db.gifts().get(doc.id)
            val catalogId = doc.getString("catalogId") ?: existing?.catalogId ?: continue
            val ownerId = if (ownerUid == u) meId else db.accounts().byFirebaseUid(ownerUid)?.id ?: ownerUid
            val senderUid = doc.getString("senderUid")
            val senderId = senderUid?.let { db.accounts().byFirebaseUid(it)?.id ?: it } ?: existing?.senderId
            db.gifts().upsert(OwnedGiftEntity(
                id = doc.id,
                catalogId = catalogId,
                ownerId = ownerId,
                senderId = senderId,
                senderName = doc.getString("senderName") ?: existing?.senderName ?: "",
                note = doc.getString("note") ?: existing?.note ?: "",
                serial = (doc.getLong("serial") ?: existing?.serial?.toLong() ?: 0L).toInt(),
                isPinned = doc.getBoolean("pinned") ?: existing?.isPinned ?: false,
                createdAt = doc.getLong("createdAt") ?: existing?.createdAt ?: System.currentTimeMillis(),
                nftModel = doc.getString("nftModel") ?: existing?.nftModel,
                nftBackdrop = doc.getString("nftBackdrop") ?: existing?.nftBackdrop,
                nftPattern = doc.getString("nftPattern") ?: existing?.nftPattern,
                nftNumber = (doc.getLong("nftNumber") ?: existing?.nftNumber?.toLong())?.toInt(),
                nftOwnerName = doc.getString("nftOwnerName") ?: existing?.nftOwnerName,
                upgradedAt = doc.getLong("upgradedAt") ?: existing?.upgradedAt,
                nftIssued = (doc.getLong("nftIssued") ?: existing?.nftIssued?.toLong())?.toInt(),
                nftTotal = (doc.getLong("nftTotal") ?: existing?.nftTotal?.toLong())?.toInt(),
                nftValueStars = (doc.getLong("nftValueStars") ?: existing?.nftValueStars?.toLong())?.toInt(),
                worn = doc.getBoolean("worn") ?: existing?.worn ?: false,
                hidden = doc.getBoolean("hidden") ?: existing?.hidden ?: false,
            ))
        }
    }

    /** Pinned / muted / draft travel with the account (iOS keeps them per device; this is the cloud part). */
    suspend fun pushState(chat: ChatEntity) = withContext(Dispatchers.IO) {
        val u = uid ?: return@withContext
        val fs = fdb ?: return@withContext
        val sid = chat.syncId ?: return@withContext
        try {
            fs.collection("chats").document(sid).collection("members").document(u)
                .set(mapOf("pinned" to chat.isPinned, "muted" to chat.isMuted, "draft" to chat.draft), SetOptions.merge()).await()
        } catch (e: Exception) { }
        Unit
    }

    /** Opening a chat: clears the badge everywhere and turns the sender's ticks blue. */
    suspend fun pushRead(chat: ChatEntity, readerId: String) = withContext(Dispatchers.IO) {
        val u = uid ?: return@withContext
        val fs = fdb ?: return@withContext
        val sid = chat.syncId ?: return@withContext
        try {
            fs.collection("chats").document(sid).collection("members").document(u)
                .set(mapOf("lastReadAt" to System.currentTimeMillis()), SetOptions.merge()).await()
            val batch = fs.batch()
            var n = 0
            for (m in db.messages().unreadMessages(chat.id, readerId).take(300)) {
                val mid = m.syncId ?: continue
                batch.update(fs.collection("chats").document(sid).collection("messages").document(mid), "readBy.$u", true)
                n++
            }
            if (n > 0) batch.commit().await()
        } catch (e: Exception) { }
        Unit
    }

    fun detachChat(chatId: String) {
        chatListeners.remove(chatId)?.remove()
        lastRead.remove(chatId)
    }

    // ------------------------------------------------------------------------------------------
    // Remote -> local
    // ------------------------------------------------------------------------------------------

    private suspend fun applyUser(accountId: String, doc: DocumentSnapshot) {
        val acc = db.accounts().get(accountId) ?: return
        val name = doc.getString("name") ?: acc.name
        val username = doc.getString("username") ?: acc.username
        val bio = doc.getString("bio") ?: acc.bio
        if (name != acc.name || username != acc.username || bio != acc.bio) {
            db.accounts().update(acc.copy(name = name, username = username, bio = bio))
        }
    }

    private suspend fun applyChats(owner: String, u: String, snap: QuerySnapshot) {
        val hidden = hiddenIds()
        for (doc in snap.documents) if (doc.id !in hidden) applyChat(owner, u, doc)
    }

    private suspend fun applyChat(owner: String, u: String, doc: DocumentSnapshot) {
        val kind = doc.getString("kind") ?: return
        val peerUid = doc.getString("peerUid")
        val localPeer = peerUid?.let { db.accounts().byFirebaseUid(it) }
        // The owner id of the group / channel on this device is the same key the creator used.
        val groupPeer = doc.getString("groupPeer")
        // Reuse a chat that was created locally (offline / on this phone) instead of duplicating it.
        val existing = db.chats().bySync(owner, doc.id) ?: when (kind) {
            "direct" -> localPeer?.let { db.chats().direct(owner, it.id) }
            "saved" -> db.chats().direct(owner, owner)
            else -> groupPeer?.let { key -> db.chats().groupCopies(key).firstOrNull { it.ownerId == owner } }
        }?.takeIf { it.syncId == null }
        val memberUids = (doc.get("members") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val localMembers = memberUids.mapNotNull { db.accounts().byFirebaseUid(it)?.id }
        val title = when {
            kind == "saved" -> ""
            kind == "direct" -> localPeer?.name ?: existing?.title ?: remoteName(peerUid)
            else -> doc.getString("title") ?: existing?.title ?: ""
        }
        val updated = (existing ?: ChatEntity(
            id = UUID.randomUUID().toString(), ownerId = owner, kind = kind, title = title,
            peerId = if (kind == "saved") owner
                else localPeer?.id ?: if (kind == "group" || kind == "channel") groupPeer else peerUid,
            syncId = doc.id, peerUid = peerUid, username = doc.getString("username"),
        )).copy(
            title = title,
            about = doc.getString("about") ?: existing?.about ?: "",
            username = doc.getString("username") ?: existing?.username,
            lastMessageText = doc.getString("lastMessage") ?: existing?.lastMessageText ?: "",
            lastActivity = doc.getLong("lastActivity") ?: existing?.lastActivity ?: System.currentTimeMillis(),
            peerId = if (kind == "saved") owner
                else localPeer?.id ?: existing?.peerId
                    ?: if (kind == "group" || kind == "channel") groupPeer else peerUid,
            peerUid = peerUid ?: existing?.peerUid,
            members = if (kind == "group" || kind == "channel") localMembers.joinToString(",") else existing?.members ?: "",
        )
        db.chats().upsert(updated)
        attachChat(updated)
        if (kind == "direct" && peerUid != null) watchPeer(owner, peerUid)
    }

    private suspend fun remoteName(peerUid: String?): String {
        val pu = peerUid ?: return ""
        return try {
            fdb?.collection("users")?.document(pu)?.get()?.await()?.getString("name") ?: ""
        } catch (e: Exception) { "" }
    }

    /** Renames DM rows when the other person changes their name. */
    private fun watchPeer(owner: String, peerUid: String) {
        val fs = fdb ?: return
        if (peerListeners.containsKey(peerUid)) return
        peerListeners[peerUid] = fs.collection("users").document(peerUid).addSnapshotListener { doc, _ ->
            val name = doc?.getString("name") ?: return@addSnapshotListener
            scope.launch {
                for (chat in db.chats().forOwnerOnce(owner)) {
                    if (chat.peerUid == peerUid && chat.title != name) db.chats().upsert(chat.copy(title = name))
                }
            }
        }
    }

    private fun attachChat(chat: ChatEntity) {
        val sid = chat.syncId ?: return
        val u = uid ?: return
        val fs = fdb ?: return
        if (chatListeners.containsKey(chat.id)) return
        chatListeners[chat.id] = fs.collection("chats").document(sid).collection("messages")
            .orderBy("createdAt").limitToLast(300)
            .addSnapshotListener { snap, _ -> if (snap != null) scope.launch { applyMessages(chat.id, u, snap) } }
        extra += fs.collection("chats").document(sid).collection("members").document(u)
            .addSnapshotListener { doc, _ ->
                scope.launch {
                    if (doc != null && doc.exists()) applyMemberState(chat.id, u, doc)
                    else if (doc != null) {
                        // First visit: history that is already there counts as read.
                        runCatching {
                            fs.collection("chats").document(sid).collection("members").document(u)
                                .set(mapOf("lastReadAt" to System.currentTimeMillis()), SetOptions.merge()).await()
                        }
                    }
                }
            }
    }

    private suspend fun applyMessages(chatId: String, u: String, snap: QuerySnapshot) {
        val me = meId ?: return
        val chat = db.chats().get(chatId) ?: return
        var newestAt = 0L
        var newestText: String? = null
        for (doc in snap.documents) {
            val senderUid = doc.getString("senderUid") ?: continue
            val sender = db.accounts().byFirebaseUid(senderUid)
            val senderId = sender?.id ?: senderUid
            val outgoing = senderId == me
            @Suppress("UNCHECKED_CAST")
            val readBy = (doc.get("readBy") as? Map<*, *>)?.keys?.mapNotNull { it as? String } ?: emptyList()
            val status = when {
                !outgoing -> "incoming"
                doc.metadata.hasPendingWrites() -> "sent"
                readBy.any { it != u } -> "read"
                else -> "delivered"
            }
            val existing = db.messages().bySync(chatId, doc.id)
            val createdAt = doc.getLong("createdAt") ?: 0L
            val outText = doc.getString("text") ?: ""
            val inText = doc.getString("textIncoming") ?: outText
            val msg = MessageEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                chatId = chatId,
                senderId = senderId,
                senderName = sender?.name ?: doc.getString("senderName") ?: "",
                text = if (outgoing) outText else inText,
                kind = doc.getString("kind") ?: "text",
                status = status,
                createdAt = createdAt,
                replyText = doc.getString("replyText"),
                replySender = doc.getString("replySender"),
                // Payloads are not uploaded yet (Storage was not selected): keep the local file if any.
                payloadPath = existing?.payloadPath,
                fileName = doc.getString("fileName"),
                fileSize = doc.getLong("fileSize") ?: 0,
                duration = doc.getDouble("duration") ?: 0.0,
                giftCatalogId = doc.getString("giftCatalogId"),
                syncId = doc.id,
                giftId = doc.getString("giftId") ?: existing?.giftId,
            )
            db.messages().insert(msg)
            if (createdAt >= newestAt) {
                newestAt = createdAt
                newestText = if (existing != null && createdAt == existing.createdAt) existing.text else msg.text
            }
        }
        val latest = db.chats().get(chatId) ?: return
        if (newestAt > latest.lastActivity) {
            db.chats().upsert(latest.copy(lastActivity = newestAt, lastMessageText = newestText ?: latest.lastMessageText))
        }
        recomputeUnread(chatId, me)
    }

    private suspend fun applyMemberState(chatId: String, u: String, doc: DocumentSnapshot) {
        val me = meId ?: return
        val chat = db.chats().get(chatId) ?: return
        doc.getLong("lastReadAt")?.let { lastRead[chatId] = it }
        val next = chat.copy(
            isPinned = doc.getBoolean("pinned") ?: chat.isPinned,
            isMuted = doc.getBoolean("muted") ?: chat.isMuted,
            draft = doc.getString("draft") ?: chat.draft,
        )
        db.chats().upsert(next)
        recomputeUnread(chatId, me)
    }

    private suspend fun recomputeUnread(chatId: String, me: String) {
        val since = lastRead[chatId] ?: return
        val chat = db.chats().get(chatId) ?: return
        val unread = db.messages().countAfter(chatId, me, since)
        if (chat.unread != unread) db.chats().upsert(chat.copy(unread = unread))
    }
}
