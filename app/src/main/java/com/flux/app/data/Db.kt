package com.flux.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val username: String,
    val email: String,
    val bio: String = "",
    val stars: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val plusUntil: Long = 0,
    /** Absolute path of the profile photo (512 px JPEG in filesDir/avatars), null = initials. */
    val avatarPath: String? = null,
    /** Firebase Auth UID once the account is linked; null = local only. */
    val firebaseUid: String? = null,
) {
    val plusActive: Boolean get() = plusUntil > System.currentTimeMillis()
    val handle: String get() = "@$username"
}

@Entity(tableName = "chats", indices = [Index("ownerId")])
data class ChatEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val kind: String,
    val title: String,
    val about: String = "",
    val peerId: String? = null,
    val lastMessageText: String = "",
    val lastActivity: Long = System.currentTimeMillis(),
    val unread: Int = 0,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val draft: String = "",
    /** Comma-separated member account IDs (groups / channels). */
    val members: String = "",
    /** Firestore document id in the chats collection once the chat is synced. */
    val syncId: String? = null,
    /** DM partner's Firebase UID (the partner may not exist as a local account). */
    val peerUid: String? = null,
    /** Public channel handle (channels only): flux.app/@username. */
    val username: String? = null,
)

@Entity(tableName = "messages", indices = [Index("chatId")])
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val kind: String = "text",
    val status: String = "sent",
    val createdAt: Long = System.currentTimeMillis(),
    val replyText: String? = null,
    val replySender: String? = null,
    /** image / file / voice: absolute path in filesDir/media. Copies of one message share the file. */
    val payloadPath: String? = null,
    val fileName: String? = null,
    val fileSize: Long = 0,
    /** Voice length in seconds. */
    val duration: Double = 0.0,
    val giftCatalogId: String? = null,
    /** Firestore message document id; shared by every local copy of one sent message. */
    val syncId: String? = null,
    /** OwnedGift id for gift messages: the bubble shows that gift's model / rarity / recipient. */
    val giftId: String? = null,
)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY name") fun all(): Flow<List<AccountEntity>>
    @Query("SELECT * FROM accounts ORDER BY name") suspend fun allOnce(): List<AccountEntity>
    @Query("SELECT * FROM accounts WHERE id = :id") fun observe(id: String): Flow<AccountEntity?>
    @Query("SELECT * FROM accounts WHERE id = :id") suspend fun get(id: String): AccountEntity?
    @Query("SELECT * FROM accounts WHERE lower(email) = lower(:email) LIMIT 1") suspend fun byEmail(email: String): AccountEntity?
    @Query("SELECT * FROM accounts WHERE lower(username) = lower(:username) LIMIT 1") suspend fun byUsername(username: String): AccountEntity?
    @Query("SELECT * FROM accounts WHERE firebaseUid = :uid LIMIT 1") suspend fun byFirebaseUid(uid: String): AccountEntity?
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(account: AccountEntity)
    @Update suspend fun update(account: AccountEntity)
    @Query("DELETE FROM accounts WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats WHERE ownerId = :owner ORDER BY isPinned DESC, lastActivity DESC") fun forOwner(owner: String): Flow<List<ChatEntity>>
    @Query("SELECT * FROM chats WHERE id = :id") fun observe(id: String): Flow<ChatEntity?>
    @Query("SELECT * FROM chats WHERE id = :id") suspend fun get(id: String): ChatEntity?
    @Query("SELECT * FROM chats WHERE ownerId = :owner AND peerId = :peer LIMIT 1") suspend fun direct(owner: String, peer: String): ChatEntity?
    @Query("SELECT * FROM chats WHERE ownerId = :owner AND peerId = :peer AND kind = 'direct' LIMIT 1")
    fun observeDirect(owner: String, peer: String): Flow<ChatEntity?>
    @Query("SELECT * FROM chats WHERE peerId = :key AND kind IN ('group','channel')") suspend fun groupCopies(key: String): List<ChatEntity>
    @Query("SELECT * FROM chats WHERE ownerId = :owner AND syncId = :syncId LIMIT 1") suspend fun bySync(owner: String, syncId: String): ChatEntity?
    @Query("SELECT * FROM chats WHERE ownerId = :owner AND syncId IS NULL") suspend fun unsynced(owner: String): List<ChatEntity>
    @Query("SELECT * FROM chats WHERE lower(username) = lower(:username) AND kind = 'channel' LIMIT 1")
    suspend fun channelByUsername(username: String): ChatEntity?
    @Query("SELECT COUNT(*) FROM chats WHERE ownerId = :owner") suspend fun count(owner: String): Int
    @Query("SELECT * FROM chats WHERE ownerId = :owner") suspend fun forOwnerOnce(owner: String): List<ChatEntity>
    @Query("SELECT * FROM chats WHERE peerId = :peer AND kind = 'direct'") suspend fun directWithPeer(peer: String): List<ChatEntity>
    @Upsert suspend fun upsert(chat: ChatEntity)
    @Query("DELETE FROM chats WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC") fun forChat(chatId: String): Flow<List<MessageEntity>>
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC") suspend fun allForChat(chatId: String): List<MessageEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(message: MessageEntity)
    @Query("DELETE FROM messages WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM messages WHERE chatId = :chatId") suspend fun clear(chatId: String)
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt DESC LIMIT 1") suspend fun last(chatId: String): MessageEntity?
    @Query("SELECT COUNT(*) FROM messages WHERE chatId IN (SELECT id FROM chats WHERE ownerId = :owner)") suspend fun countForOwner(owner: String): Int
    @Query("SELECT COALESCE(SUM(fileSize), 0) FROM messages WHERE chatId IN (SELECT id FROM chats WHERE ownerId = :owner)") suspend fun mediaBytesForOwner(owner: String): Long
    @Query("UPDATE messages SET status = 'read' WHERE chatId = :chatId AND senderId = :sender AND status != 'read'")
    suspend fun markRead(chatId: String, sender: String)
    @Query("UPDATE messages SET status = 'delivered' WHERE id = :id AND status = 'sent'") suspend fun markDelivered(id: String)
    @Query("SELECT payloadPath FROM messages WHERE chatId = :chatId AND payloadPath IS NOT NULL") suspend fun payloads(chatId: String): List<String>
    @Query("SELECT COUNT(*) FROM messages WHERE payloadPath = :path") suspend fun payloadUses(path: String): Int
    @Query("SELECT * FROM messages WHERE chatId = :chatId AND syncId = :syncId LIMIT 1") suspend fun bySync(chatId: String, syncId: String): MessageEntity?
    @Query("SELECT COUNT(*) FROM messages WHERE chatId = :chatId AND senderId != :me AND createdAt > :since") suspend fun countAfter(chatId: String, me: String, since: Long): Int
    @Query("SELECT * FROM messages WHERE chatId = :chatId AND senderId != :me AND status != 'read'") suspend fun unreadMessages(chatId: String, me: String): List<MessageEntity>
}

@Database(entities = [AccountEntity::class, ChatEntity::class, MessageEntity::class, OwnedGiftEntity::class], version = 7, exportSchema = false)
abstract class FluxDatabase : RoomDatabase() {
    abstract fun accounts(): AccountDao
    abstract fun chats(): ChatDao
    abstract fun messages(): MessageDao
    abstract fun gifts(): GiftDao
}

/** v1 -> v2: Flux+ expiry on accounts, member list on group / channel chats. */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN plusUntil INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE chats ADD COLUMN members TEXT NOT NULL DEFAULT ''")
    }
}

/** v3 -> v4: profile photos, media / voice / gift messages (iOS Account.avatarData, Message.payload...). */
val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN avatarPath TEXT")
        db.execSQL("ALTER TABLE messages ADD COLUMN payloadPath TEXT")
        db.execSQL("ALTER TABLE messages ADD COLUMN fileName TEXT")
        db.execSQL("ALTER TABLE messages ADD COLUMN fileSize INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE messages ADD COLUMN duration REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE messages ADD COLUMN giftCatalogId TEXT")
    }
}

/** v4 -> v5: Firebase linking (account UID, Firestore chat / message ids). */
val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN firebaseUid TEXT")
        db.execSQL("ALTER TABLE chats ADD COLUMN syncId TEXT")
        db.execSQL("ALTER TABLE chats ADD COLUMN peerUid TEXT")
        db.execSQL("ALTER TABLE messages ADD COLUMN syncId TEXT")
    }
}

/** v5 -> v6: public @username of channels. */
val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE chats ADD COLUMN username TEXT")
    }
}

/** v6 -> v7: gift messages point at the owned gift they show. */
val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN giftId TEXT")
    }
}
