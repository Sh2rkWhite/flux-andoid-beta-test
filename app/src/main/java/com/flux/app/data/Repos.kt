package com.flux.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.flux.app.ui.L10n
import com.flux.app.ui.theme.Accent
import com.flux.app.ui.theme.AppearanceMode
import com.flux.app.ui.theme.Wallpaper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

val Context.fluxStore: DataStore<Preferences> by preferencesDataStore(name = "flux")

class AppContainer(context: Context) {
    val db: FluxDatabase = Room.databaseBuilder(context, FluxDatabase::class.java, "flux.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsRepo(context.fluxStore, scope)
    val media = MediaStore(context)
    val sync = SyncRepo(context, db, settings)
    val chats = ChatRepo(db, media, { settings.state.value.language }, sync)
    val session = SessionRepo(db, context.fluxStore, scope, chats, media, sync)
    val gifts = GiftRepo(db, context, chats, sync) { settings.state.value.language }
    val recorder = VoiceRecorder(context, media)
    val player = AudioPlayerCenter()
}

data class UiSettings(
    val language: String = defaultLanguage(),
    val appearance: AppearanceMode = AppearanceMode.Dark,
    val accent: Accent = Accent.Blue,
    val wallpaper: Wallpaper = Wallpaper.Classic,
    val fontSize: Float = 16f,
    val bubbleRadius: Float = 16f,
    val animatedWallpaper: Boolean = true,
    val notifications: Boolean = true,
    val notificationSound: Boolean = true,
    val messagePreview: Boolean = true,
    val haptics: Boolean = true,
    val reduceAnimations: Boolean = false,
    val autoplayMedia: Boolean = true,
    val showFolders: Boolean = true,
    val lastSeenPrivacy: String = "everybody",
    val avatarPrivacy: String = "everybody",
    val forwardPrivacy: String = "everybody",
    val giftPrivacy: String = "everybody",
    /** Firestore sync of chats and messages (needs app/google-services.json). */
    val syncEnabled: Boolean = true,
    /** Archived chat IDs (iOS AppSettings.archivedChats). Not reset with the other settings. */
    val archivedChats: Set<String> = emptySet(),
)

private fun defaultLanguage(): String = when (Locale.getDefault().language) {
    "uk" -> "uk"
    "en" -> "en"
    else -> "ru"
}

class SettingsRepo(private val store: DataStore<Preferences>, private val scope: CoroutineScope) {
    private object K {
        val lang = stringPreferencesKey("settings.language")
        val mode = stringPreferencesKey("settings.appearance")
        val accent = stringPreferencesKey("settings.accent")
        val wall = stringPreferencesKey("settings.wallpaper")
        val font = floatPreferencesKey("settings.fontSize")
        val radius = floatPreferencesKey("settings.bubbleRadius")
        val motion = booleanPreferencesKey("settings.wallpaperMotion")
        val archived = stringSetPreferencesKey("chats.archived")
    }

    val state: StateFlow<UiSettings> = store.data.map { p ->
        val d = UiSettings()
        UiSettings(
            language = p[K.lang] ?: d.language,
            appearance = p[K.mode]?.let { v -> AppearanceMode.entries.firstOrNull { it.name == v } } ?: d.appearance,
            accent = p[K.accent]?.let { v -> Accent.entries.firstOrNull { it.name == v } } ?: d.accent,
            wallpaper = p[K.wall]?.let { v -> Wallpaper.entries.firstOrNull { it.name == v } } ?: d.wallpaper,
            fontSize = p[K.font] ?: d.fontSize,
            bubbleRadius = p[K.radius] ?: d.bubbleRadius,
            animatedWallpaper = p[K.motion] ?: d.animatedWallpaper,
            notifications = p[booleanPreferencesKey("settings.notifications")] ?: true,
            notificationSound = p[booleanPreferencesKey("settings.notificationSound")] ?: true,
            messagePreview = p[booleanPreferencesKey("settings.messagePreview")] ?: true,
            haptics = p[booleanPreferencesKey("settings.haptics")] ?: true,
            reduceAnimations = p[booleanPreferencesKey("settings.reduceAnimations")] ?: false,
            autoplayMedia = p[booleanPreferencesKey("settings.autoplayMedia")] ?: true,
            showFolders = p[booleanPreferencesKey("settings.showFolders")] ?: true,
            lastSeenPrivacy = p[stringPreferencesKey("settings.lastSeenPrivacy")] ?: "everybody",
            avatarPrivacy = p[stringPreferencesKey("settings.avatarPrivacy")] ?: "everybody",
            forwardPrivacy = p[stringPreferencesKey("settings.forwardPrivacy")] ?: "everybody",
            giftPrivacy = p[stringPreferencesKey("settings.giftPrivacy")] ?: "everybody",
            syncEnabled = p[booleanPreferencesKey("settings.syncEnabled")] ?: true,
            archivedChats = p[K.archived] ?: emptySet(),
        )
    }.stateIn(scope, SharingStarted.Eagerly, UiSettings())

    fun setLanguage(v: String) = put { it[K.lang] = v }
    fun setAppearance(v: AppearanceMode) = put { it[K.mode] = v.name }
    fun setAccent(v: Accent) = put { it[K.accent] = v.name }
    fun setWallpaper(v: Wallpaper) = put { it[K.wall] = v.name }
    fun setFontSize(v: Float) = put { it[K.font] = v }
    fun setBubbleRadius(v: Float) = put { it[K.radius] = v }
    fun setAnimatedWallpaper(v: Boolean) = put { it[K.motion] = v }
    /** Generic toggles / pickers: `name` is the iOS AppSettings property name. */
    fun setFlag(name: String, v: Boolean) = put { it[booleanPreferencesKey("settings.$name")] = v }
    fun setChoice(name: String, v: String) = put { it[stringPreferencesKey("settings.$name")] = v }
    fun setSyncEnabled(v: Boolean) = put { it[booleanPreferencesKey("settings.syncEnabled")] = v }

    fun toggleArchive(chatId: String) = put {
        val now = it[K.archived] ?: emptySet()
        it[K.archived] = if (chatId in now) now - chatId else now + chatId
    }

    fun unarchive(chatIds: Collection<String>) = put { it[K.archived] = (it[K.archived] ?: emptySet()) - chatIds.toSet() }

    /** iOS "Reset settings": everything back to defaults (language kept). */
    fun resetAll() = put { prefs ->
        val lang = prefs[K.lang]
        prefs.asMap().keys.filter { it.name.startsWith("settings.") }.forEach { prefs.remove(it) }
        if (lang != null) prefs[K.lang] = lang
    }

    fun resetAppearance() = put {
        it.remove(K.mode); it.remove(K.accent); it.remove(K.wall); it.remove(K.font); it.remove(K.radius); it.remove(K.motion)
    }

    private fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        scope.launch { store.edit { block(it) } }
    }
}

sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val accountId: String) : SessionState
}

/** Local auth. Error results carry L10n keys, as on iOS. */
class SessionRepo(
    private val db: FluxDatabase,
    private val store: DataStore<Preferences>,
    private val scope: CoroutineScope,
    private val chats: ChatRepo,
    private val media: MediaStore,
    private val sync: SyncRepo,
) {
    private val sessionKey = stringPreferencesKey("session.current")
    private fun pwKey(id: String) = stringPreferencesKey("pw.$id")

    val state: StateFlow<SessionState> = store.data.map { p ->
        val id = p[sessionKey]
        if (id.isNullOrEmpty()) SessionState.LoggedOut else SessionState.LoggedIn(id)
    }.stateIn(scope, SharingStarted.Eagerly, SessionState.Loading)

    init {
        // Sessions restored on launch (and account switches) start the Firestore listeners for that account.
        scope.launch {
            state.collect { s ->
                when (s) {
                    is SessionState.LoggedIn -> db.accounts().get(s.accountId)?.let { sync.start(it) }
                    SessionState.LoggedOut -> sync.stop()
                    SessionState.Loading -> Unit
                }
            }
        }
    }

    fun account(id: String): Flow<AccountEntity?> = db.accounts().observe(id)
    fun allAccounts(): Flow<List<AccountEntity>> = db.accounts().all()

    /** Sign-up form check before the verification code is issued (iOS validateSignUp). */
    suspend fun validateSignUp(name: String, email: String, username: String, password: String): String? = withContext(Dispatchers.Default) {
        val user = username.trim().removePrefix("@")
        if (name.isBlank() || email.isBlank() || user.isBlank() || password.isEmpty()) return@withContext "fill_all_fields"
        if (!EMAIL.matches(email.trim())) return@withContext "invalid_email"
        if (!USERNAME.matches(user)) return@withContext "invalid_username"
        if (password.length < 8) return@withContext "password_min_8"
        if (db.accounts().byUsername(user) != null) return@withContext "username_taken"
        if (db.accounts().byEmail(email.trim()) != null) return@withContext "email_taken"
        null
    }

    suspend fun signUp(name: String, email: String, username: String, password: String): String? = withContext(Dispatchers.Default) {
        validateSignUp(name, email, username, password)?.let { return@withContext it }
        val user = username.trim().removePrefix("@")
        // The Firebase account is created first: a collision means the address is used on another phone.
        val remote = sync.createUser(email.trim().lowercase(), password, name.trim(), user, "", System.currentTimeMillis())
        if (remote.error != null) return@withContext remote.error
        val acc = AccountEntity(UUID.randomUUID().toString(), name.trim(), user, email.trim().lowercase(), firebaseUid = remote.uid)
        db.accounts().insert(acc)
        val hashed = PasswordHasher.hash(password)
        store.edit { it[pwKey(acc.id)] = KeystoreCipher.encrypt(hashed) }
        chats.ensureSaved(acc)
        store.edit { it[sessionKey] = acc.id }
        null
    }

    /**
     * "Next" on the email step: only the format is checked here. Whether the account exists locally
     * or in Firebase is decided at the password step (the account may live on another phone).
     */
    suspend fun checkEmail(email: String): String? = withContext(Dispatchers.Default) {
        val e = email.trim()
        if (e.isEmpty()) return@withContext "fill_all_fields"
        if (!EMAIL.matches(e)) return@withContext "invalid_email"
        null
    }

    suspend fun signIn(email: String, password: String): String? = withContext(Dispatchers.IO) {
        if (email.isBlank() || password.isEmpty()) return@withContext "fill_all_fields"
        val acc = db.accounts().byEmail(email.trim())
        if (acc == null) {
            // First launch on this phone for an account that lives in Firebase.
            val remote = sync.remoteAccount(email, password)
            remote.error?.let { return@withContext it }
            val remoteAcc = remote.account ?: return@withContext "account_not_found"
            store.edit { it[pwKey(remoteAcc.id)] = KeystoreCipher.encrypt(PasswordHasher.hash(password)) }
            chats.ensureSaved(remoteAcc)
            store.edit { it[sessionKey] = remoteAcc.id }
            return@withContext null
        }
        if (!checkPassword(acc.id, password)) return@withContext "wrong_password"
        chats.ensureSaved(acc)
        store.edit { it[sessionKey] = acc.id }
        // Link this local account to its Firebase user in the background, then start syncing.
        scope.launch {
            sync.linkSignIn(acc, password)
            db.accounts().get(acc.id)?.let { sync.start(it) }
        }
        null
    }

    suspend fun changePassword(id: String, old: String, new: String): String? = withContext(Dispatchers.Default) {
        if (old.isEmpty() || new.isEmpty()) return@withContext "fill_all_fields"
        if (!checkPassword(id, old)) return@withContext "wrong_password"
        if (new.length < 8) return@withContext "password_min_8"
        store.edit { it[pwKey(id)] = KeystoreCipher.encrypt(PasswordHasher.hash(new)) }
        sync.updatePassword(new)
        null
    }

    private suspend fun checkPassword(id: String, password: String): Boolean {
        val stored = store.data.first()[pwKey(id)]?.let { KeystoreCipher.decrypt(it) }
        return stored != null && PasswordHasher.verify(password, stored)
    }

    suspend fun signOut() {
        sync.stop()
        store.edit { it.remove(sessionKey) }
    }

    /** iOS deleteCurrentAccount: own chats with their messages, gifts, photo, password, then sign out. */
    suspend fun deleteAccount(id: String) = withContext(Dispatchers.IO) {
        db.accounts().get(id)?.let { sync.deleteRemote(it) }
        for (chat in db.chats().forOwnerOnce(id)) chats.deleteChat(chat)
        db.gifts().deleteForOwner(id)
        media.delete(db.accounts().get(id)?.avatarPath)
        db.accounts().delete(id)
        store.edit { it.remove(pwKey(id)); it.remove(sessionKey) }
    }

    suspend fun addStars(id: String, amount: Int) = withContext(Dispatchers.Default) {
        db.accounts().get(id)?.let { db.accounts().update(it.copy(stars = maxOf(0, it.stars + amount))) }
    }

    /** Flux+ for 30 days, paid in stars. Returns an L10n error key or null. */
    suspend fun activatePlus(id: String, price: Int): String? = withContext(Dispatchers.Default) {
        val acc = db.accounts().get(id) ?: return@withContext "save_failed"
        if (acc.stars < price) return@withContext "not_enough_stars"
        val base = maxOf(acc.plusUntil, System.currentTimeMillis())
        db.accounts().update(acc.copy(stars = acc.stars - price, plusUntil = base + 30L * 24 * 3600 * 1000))
        null
    }

    suspend fun accountByUsername(username: String): AccountEntity? =
        db.accounts().byUsername(username.trim().removePrefix("@"))

    /** Chats, messages and the bytes of their attachments (iOS StorageSettings). */
    suspend fun storageStats(owner: String): Triple<Int, Int, Long> = withContext(Dispatchers.IO) {
        Triple(db.chats().count(owner), db.messages().countForOwner(owner), db.messages().mediaBytesForOwner(owner))
    }

    /**
     * Name, username, bio and photo. `avatarPath` is a freshly imported photo (null keeps the current
     * one); `removeAvatar` drops it. A replaced photo file is deleted.
     */
    suspend fun updateProfile(id: String, name: String, username: String, bio: String,
                              avatarPath: String? = null, removeAvatar: Boolean = false): String? = withContext(Dispatchers.IO) {
        val acc = db.accounts().get(id) ?: return@withContext "save_failed"
        val user = username.trim().removePrefix("@")
        if (name.isBlank()) return@withContext "enter_name"
        if (!USERNAME.matches(user)) return@withContext "invalid_username"
        val other = db.accounts().byUsername(user)
        if (other != null && other.id != id) return@withContext "username_taken"
        val photo = when {
            removeAvatar -> null
            avatarPath != null -> avatarPath
            else -> acc.avatarPath
        }
        db.accounts().update(acc.copy(name = name.trim(), username = user, bio = bio.trim(), avatarPath = photo))
        if (photo != acc.avatarPath) media.delete(acc.avatarPath)
        // Other accounts' DM rows show this name (iOS keeps the mirrors in sync too).
        chats.renamePeer(id, name.trim())
        db.accounts().get(id)?.let { sync.publishProfile(it) }
        null
    }

    /** Matches name, @username or the start of the email (iOS SessionStore.search). */
    fun matches(acc: AccountEntity, query: String): Boolean {
        val q = query.trim().lowercase().replace("@", "")
        if (q.isEmpty()) return false
        return acc.name.lowercase().contains(q) || acc.username.lowercase().contains(q) || acc.email.lowercase().startsWith(q)
    }

    companion object {
        private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val USERNAME = Regex("^[A-Za-z0-9_]{3,32}$")
    }
}

/** What the input bar hands to ChatRepo.send (iOS OutgoingMessage). */
data class OutgoingMessage(
    val kind: String = "text",
    val text: String = "",
    val file: StoredFile? = null,
    val duration: Double = 0.0,
    val giftCatalogId: String? = null,
    val giftId: String? = null,
    val replyTo: MessageEntity? = null,
    /** Text stored in the other side's copy (service lines read differently for sender and receiver). */
    val incomingText: String? = null,
)

/** Chats are per-owner copies; a direct message is delivered into the peer's own copy (iOS ChatService). */
class ChatRepo(private val db: FluxDatabase, private val media: MediaStore, private val language: () -> String,
               private val sync: SyncRepo) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun chats(owner: String): Flow<List<ChatEntity>> = db.chats().forOwner(owner)
    fun chat(id: String): Flow<ChatEntity?> = db.chats().observe(id)
    fun messages(chatId: String): Flow<List<MessageEntity>> = db.messages().forChat(chatId)
    /** The owner's DM row with `peer`, if they have written to each other. */
    fun direct(owner: String, peer: String): Flow<ChatEntity?> = db.chats().observeDirect(owner, peer)

    suspend fun ensureSaved(owner: AccountEntity): ChatEntity {
        db.chats().direct(owner.id, owner.id)?.let { return it }
        val chat = ChatEntity(UUID.randomUUID().toString(), owner.id, "saved", "", peerId = owner.id)
        db.chats().upsert(chat)
        sync.pushChat(chat, owner)
        return chat
    }

    suspend fun openDirect(owner: AccountEntity, peer: AccountEntity): ChatEntity {
        if (owner.id == peer.id) return ensureSaved(owner)
        db.chats().direct(owner.id, peer.id)?.let { return it }
        val chat = ChatEntity(UUID.randomUUID().toString(), owner.id, "direct", peer.name, peerId = peer.id,
            peerUid = peer.firebaseUid)
        db.chats().upsert(chat)
        sync.pushChat(chat, owner)
        return chat
    }

    /**
     * Group or channel: one copy per member, linked by a shared key stored in peerId (as iOS shares
     * groupID), opened with a "Group created" / "Channel created" line like iOS createGroup.
     * A channel also gets its public @username, from which the link is built.
     */
    suspend fun createGroup(owner: AccountEntity, kind: String, title: String, about: String, memberIds: List<String>,
                            username: String? = null): ChatEntity {
        val key = UUID.randomUUID().toString()
        val all = (listOf(owner.id) + memberIds).distinct()
        val now = System.currentTimeMillis()
        val system = L10n.t(if (kind == "channel") "channel_created" else "group_created", language())
        val handle = if (kind == "channel") username?.trim()?.removePrefix("@")?.ifEmpty { null } else null
        var mine: ChatEntity? = null
        for (memberId in all) {
            val chat = ChatEntity(UUID.randomUUID().toString(), memberId, kind, title.trim(), about = about.trim(), peerId = key,
                lastMessageText = system, lastActivity = now, members = all.joinToString(","), username = handle)
            db.chats().upsert(chat)
            db.messages().insert(MessageEntity(UUID.randomUUID().toString(), chat.id, owner.id, owner.name, system,
                status = "read", createdAt = now))
            if (memberId == owner.id) mine = chat
        }
        mine?.let { sync.pushChat(it, owner) }
        return mine!!
    }

    /** A channel with this @username already exists on this phone. */
    suspend fun channelUsernameTaken(username: String): Boolean =
        db.chats().channelByUsername(username.trim().removePrefix("@")) != null

    suspend fun send(chatId: String, sender: AccountEntity, draft: OutgoingMessage) {
        val chat = db.chats().get(chatId) ?: return
        val now = System.currentTimeMillis()
        // One Firestore document per sent message; every local copy carries the same syncId.
        val syncId = UUID.randomUUID().toString()
        fun make(target: String, status: String, text: String) = MessageEntity(
            UUID.randomUUID().toString(), target, sender.id, sender.name, text, kind = draft.kind, status = status,
            createdAt = now, replyText = draft.replyTo?.let { previewText(it) }, replySender = draft.replyTo?.senderName,
            payloadPath = draft.file?.path, fileName = draft.file?.name, fileSize = draft.file?.size ?: 0,
            duration = draft.duration, giftCatalogId = draft.giftCatalogId, syncId = syncId, giftId = draft.giftId,
        )
        val incomingText = draft.incomingText ?: draft.text
        if ((chat.kind == "group" || chat.kind == "channel") && chat.peerId != null) {
            var mineMsg: MessageEntity? = null
            for (copy in db.chats().groupCopies(chat.peerId)) {
                val mine = copy.ownerId == sender.id
                val m = make(copy.id, if (mine) "delivered" else "incoming", if (mine) draft.text else incomingText)
                db.messages().insert(m)
                db.chats().upsert(copy.copy(lastMessageText = previewText(m), lastActivity = now,
                    unread = if (mine || copy.isMuted) copy.unread else copy.unread + 1, draft = if (mine) "" else copy.draft))
                if (mine) mineMsg = m
            }
            mineMsg?.let { sync.pushMessage(chat, sender, it, previewText(it), draft.incomingText) }
            return
        }
        var delivered = chat.kind != "direct"
        if (chat.kind == "direct" && chat.peerId != null && chat.peerId != sender.id) {
            val peer = db.accounts().get(chat.peerId)
            if (peer != null) {
                val target = openDirect(peer, sender)
                val copy = make(target.id, "incoming", incomingText)
                db.messages().insert(copy)
                db.chats().upsert(target.copy(lastMessageText = previewText(copy), lastActivity = now,
                    unread = if (target.isMuted) target.unread else target.unread + 1))
                delivered = true
            }
        }
        // As on iOS: one tick first, two ticks a moment later once the copy is in the peer's chat.
        val m = make(chat.id, if (chat.kind == "saved") "read" else "sent", draft.text)
        db.messages().insert(m)
        db.chats().upsert(chat.copy(lastMessageText = previewText(m), lastActivity = now, draft = ""))
        sync.pushMessage(chat, sender, m, previewText(m), draft.incomingText)
        if (delivered && chat.kind != "saved") scope.launch {
            delay(450)
            db.messages().markDelivered(m.id)
        }
    }

    /** iOS ChatService.previewText, localized. */
    fun previewText(m: MessageEntity): String {
        val lang = language()
        return when (m.kind) {
            "image" -> L10n.t("photo", lang) + if (m.text.isNotEmpty()) ", " + m.text else ""
            "file" -> m.fileName ?: L10n.t("file", lang)
            "voice" -> L10n.t("voice_message", lang) + " " + clockText(m.duration)
            "gift" -> L10n.t("gift", lang) + ": " + (com.flux.app.gifts.Nft.config(m.giftCatalogId ?: "")?.title ?: "")
            else -> m.text
        }
    }

    /** Opening a chat clears its badge and turns the peer's ticks blue. */
    suspend fun markRead(chatId: String, readerId: String) {
        val chat = db.chats().get(chatId) ?: return
        if (chat.unread > 0) db.chats().upsert(chat.copy(unread = 0))
        sync.pushRead(chat, readerId)
        val peerId = chat.peerId ?: return
        if (chat.kind != "direct") return
        val peerChat = db.chats().direct(peerId, readerId) ?: return
        db.messages().markRead(peerChat.id, peerId)
    }

    suspend fun saveDraft(chatId: String, draft: String) {
        val chat = db.chats().get(chatId) ?: return
        if (chat.draft != draft) {
            val updated = chat.copy(draft = draft)
            db.chats().upsert(updated)
            sync.pushState(updated)
        }
    }

    /** Keeps the title of other accounts' DM rows equal to the peer's current name. */
    suspend fun renamePeer(peerId: String, name: String) {
        for (chat in db.chats().directWithPeer(peerId)) {
            if (chat.ownerId != peerId && chat.title != name) db.chats().upsert(chat.copy(title = name))
        }
    }

    suspend fun togglePin(chat: ChatEntity) {
        val updated = chat.copy(isPinned = !chat.isPinned)
        db.chats().upsert(updated)
        sync.pushState(updated)
    }

    suspend fun toggleMute(chat: ChatEntity) {
        val updated = chat.copy(isMuted = !chat.isMuted)
        db.chats().upsert(updated)
        sync.pushState(updated)
    }

    suspend fun markUnread(chat: ChatEntity) = db.chats().upsert(chat.copy(unread = maxOf(1, chat.unread)))

    suspend fun deleteChat(chat: ChatEntity) {
        val files = db.messages().payloads(chat.id)
        db.messages().clear(chat.id)
        db.chats().delete(chat.id)
        sync.hideChat(chat)
        sync.detachChat(chat.id)
        dropUnused(files)
    }

    suspend fun deleteMessage(message: MessageEntity) {
        db.messages().delete(message.id)
        dropUnused(listOfNotNull(message.payloadPath))
        val chat = db.chats().get(message.chatId) ?: return
        val last = db.messages().last(chat.id)
        db.chats().upsert(chat.copy(lastMessageText = last?.let { previewText(it) } ?: ""))
    }

    suspend fun clearHistory(chat: ChatEntity) {
        val files = db.messages().payloads(chat.id)
        db.messages().clear(chat.id)
        db.chats().get(chat.id)?.let { db.chats().upsert(it.copy(lastMessageText = "", unread = 0)) }
        dropUnused(files)
    }

    /** Copies of one message (peer chat, group members) share a file; it goes with the last copy. */
    private suspend fun dropUnused(paths: List<String>) {
        for (path in paths.distinct()) if (db.messages().payloadUses(path) == 0) media.delete(path)
    }
}

/** iOS TimeInterval.clock: 0:07, 1:25. */
fun clockText(seconds: Double): String {
    val total = Math.round(seconds).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}
