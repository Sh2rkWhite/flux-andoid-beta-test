package com.flux.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.flux.app.gifts.Nft
import com.flux.app.gifts.NftConfig
import com.flux.app.gifts.NftLook
import com.flux.app.ui.L10n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

/** iOS OwnedGift. A gift is "NFT" (upgraded) once nftModel is set. */
@Entity(tableName = "gifts", indices = [Index("ownerId")])
data class OwnedGiftEntity(
    @PrimaryKey val id: String,
    val catalogId: String,
    val ownerId: String,
    val senderId: String? = null,
    val senderName: String = "",
    val note: String = "",
    val serial: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val nftModel: String? = null,
    val nftBackdrop: String? = null,
    val nftPattern: String? = null,
    val nftNumber: Int? = null,
    val nftOwnerName: String? = null,
    val upgradedAt: Long? = null,
    val nftIssued: Int? = null,
    val nftTotal: Int? = null,
    val nftValueStars: Int? = null,
    val worn: Boolean = false,
    val hidden: Boolean = false,
) {
    val isNft: Boolean get() = nftModel != null
}

@Dao
interface GiftDao {
    @Query("SELECT * FROM gifts WHERE ownerId = :owner ORDER BY isPinned DESC, createdAt DESC") fun forOwner(owner: String): Flow<List<OwnedGiftEntity>>
    @Query("SELECT * FROM gifts") suspend fun allOnce(): List<OwnedGiftEntity>
    @Query("SELECT * FROM gifts WHERE id = :id") fun observe(id: String): Flow<OwnedGiftEntity?>
    @Query("SELECT * FROM gifts WHERE id = :id") suspend fun get(id: String): OwnedGiftEntity?
    @Upsert suspend fun upsert(gift: OwnedGiftEntity)
    @Query("DELETE FROM gifts WHERE id = :id") suspend fun delete(id: String)
    @Query("UPDATE gifts SET worn = 0 WHERE ownerId = :owner") suspend fun clearWorn(owner: String)
    @Query("DELETE FROM gifts WHERE ownerId = :owner") suspend fun deleteForOwner(owner: String)
    @Query("SELECT COUNT(*) FROM gifts WHERE ownerId = :owner AND isPinned = 1 AND hidden = 0") suspend fun pinnedCount(owner: String): Int
}

/** v2 -> v3: owned gifts table (same columns as the entity above). */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `gifts` (`id` TEXT NOT NULL, `catalogId` TEXT NOT NULL, `ownerId` TEXT NOT NULL, " +
                "`senderId` TEXT, `senderName` TEXT NOT NULL, `note` TEXT NOT NULL, `serial` INTEGER NOT NULL, " +
                "`isPinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `nftModel` TEXT, `nftBackdrop` TEXT, " +
                "`nftPattern` TEXT, `nftNumber` INTEGER, `nftOwnerName` TEXT, `upgradedAt` INTEGER, `nftIssued` INTEGER, " +
                "`nftTotal` INTEGER, `nftValueStars` INTEGER, `worn` INTEGER NOT NULL, `hidden` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_gifts_ownerId` ON `gifts` (`ownerId`)")
    }
}

/** iOS GiftService: buy, upgrade, transfer, sell, wear, hide, pin. Errors are L10n keys. */
class GiftRepo(private val db: FluxDatabase, context: Context, private val chats: ChatRepo,
               private val sync: SyncRepo, private val language: () -> String) {
    private val prefs = context.getSharedPreferences("flux_gifts", Context.MODE_PRIVATE)

    fun gifts(owner: String): Flow<List<OwnedGiftEntity>> = db.gifts().forOwner(owner)
    fun gift(id: String): Flow<OwnedGiftEntity?> = db.gifts().observe(id)

    fun sold(catalogId: String): Int = prefs.getInt("gift.sold.$catalogId", 0)
    fun remaining(cfg: NftConfig): Int = maxOf(0, cfg.limit - sold(cfg.catalogId))

    /**
     * Buys the gift for `recipient`. As on iOS the chat gets a service line ("You sent a gift worth
     * N stars") and then the gift card itself, which shows the gift's model, rarity and recipient.
     */
    suspend fun send(cfg: NftConfig, senderId: String, recipient: AccountEntity, note: String): String? =
        withContext(Dispatchers.IO) {
            val sender = db.accounts().get(senderId) ?: return@withContext "save_failed"
            if (remaining(cfg) <= 0) return@withContext "gift_sold_out"
            if (sender.stars < cfg.price) return@withContext "not_enough_stars"
            val serial = sold(cfg.catalogId) + 1
            prefs.edit().putInt("gift.sold.${cfg.catalogId}", serial).apply()
            db.accounts().update(sender.copy(stars = sender.stars - cfg.price))
            val giftId = UUID.randomUUID().toString()
            val owned = OwnedGiftEntity(giftId, cfg.catalogId, recipient.id, sender.id, sender.name, note.trim(), serial)
            db.gifts().upsert(owned)
            sync.pushGift(owned)
            if (recipient.id != sender.id) {
                val chat = chats.openDirect(sender, recipient)
                val lang = language()
                chats.send(chat.id, sender, OutgoingMessage(kind = "system",
                    text = String.format(L10n.t("gift_sent_service", lang), cfg.price),
                    incomingText = String.format(L10n.t("gift_received_service", lang), cfg.price)))
                chats.send(chat.id, sender, OutgoingMessage(kind = "gift", text = note.trim(),
                    giftCatalogId = cfg.catalogId, giftId = giftId))
            }
            null
        }

    suspend fun canPay(accountId: String, amount: Int): Boolean = withContext(Dispatchers.IO) {
        (db.accounts().get(accountId)?.stars ?: 0) >= amount
    }

    /** Applies a look rolled before the roulette started. */
    suspend fun upgrade(giftId: String, payerId: String, look: NftLook, cfg: NftConfig): String? = withContext(Dispatchers.IO) {
        val gift = db.gifts().get(giftId) ?: return@withContext "save_failed"
        if (gift.isNft) return@withContext null
        val payer = db.accounts().get(payerId) ?: return@withContext "save_failed"
        if (payer.stars < Nft.UPGRADE_PRICE) return@withContext "not_enough_stars"
        val key = "nft.number.${cfg.catalogId}"
        val number = minOf(prefs.getInt(key, 0) + 1, cfg.supply)
        prefs.edit().putInt(key, number).apply()
        db.accounts().update(payer.copy(stars = payer.stars - Nft.UPGRADE_PRICE))
        val updated = gift.copy(nftModel = look.model.name, nftBackdrop = look.backdrop.name, nftPattern = look.pattern.name,
            nftNumber = number, nftOwnerName = payer.name, upgradedAt = System.currentTimeMillis(), nftIssued = number,
            nftTotal = cfg.supply, nftValueStars = Nft.valueStars(look, cfg.price))
        db.gifts().upsert(updated)
        sync.pushGift(updated)
        null
    }

    fun sellPrice(gift: OwnedGiftEntity): Int {
        val cfg = Nft.config(gift.catalogId) ?: return 0
        return gift.nftValueStars?.let { maxOf(1, it) } ?: maxOf(1, cfg.price * 85 / 100)
    }

    suspend fun sell(gift: OwnedGiftEntity, ownerId: String): Int = withContext(Dispatchers.IO) {
        val stars = sellPrice(gift)
        db.accounts().get(ownerId)?.let { db.accounts().update(it.copy(stars = it.stars + stars)) }
        db.gifts().delete(gift.id)
        sync.deleteGift(gift.id)
        stars
    }

    /** iOS GiftService.transfer: new owner, sender becomes the current owner, gift card in the DM. */
    suspend fun transfer(gift: OwnedGiftEntity, recipient: AccountEntity) = withContext(Dispatchers.IO) {
        val sender = db.accounts().get(gift.ownerId)
        val updated = gift.copy(ownerId = recipient.id, nftOwnerName = if (gift.isNft) recipient.name else null,
            senderId = sender?.id ?: gift.senderId, senderName = sender?.name ?: gift.senderName,
            worn = false, isPinned = false, hidden = false)
        db.gifts().upsert(updated)
        sync.pushGift(updated)
        if (sender != null && sender.id != recipient.id) {
            val chat = chats.openDirect(sender, recipient)
            val lang = language()
            chats.send(chat.id, sender, OutgoingMessage(kind = "system",
                text = String.format(L10n.t("gift_transfer_service", lang), recipient.name),
                incomingText = String.format(L10n.t("gift_transfer_received", lang), sender.name)))
            chats.send(chat.id, sender, OutgoingMessage(kind = "gift", giftCatalogId = gift.catalogId, giftId = gift.id))
        }
    }

    /** Only one worn gift per owner. */
    suspend fun toggleWorn(gift: OwnedGiftEntity) = withContext(Dispatchers.IO) {
        val wear = !gift.worn
        if (wear) db.gifts().clearWorn(gift.ownerId)
        db.gifts().upsert(gift.copy(worn = wear))
        sync.pushGiftsOf(gift.ownerId)
    }

    /** Hiding a gift also takes it off the avatar orbit. */
    suspend fun toggleHidden(gift: OwnedGiftEntity) = withContext(Dispatchers.IO) {
        val updated = gift.copy(hidden = !gift.hidden, isPinned = if (!gift.hidden) false else gift.isPinned)
        db.gifts().upsert(updated)
        sync.pushGift(updated)
    }

    /** Pin = show around the avatar (8 slots). Returns an L10n error key when all slots are taken. */
    suspend fun togglePin(gift: OwnedGiftEntity): String? = withContext(Dispatchers.IO) {
        if (!gift.isPinned && db.gifts().pinnedCount(gift.ownerId) >= MAX_PINNED) return@withContext "gift_pin_limit"
        val updated = gift.copy(isPinned = !gift.isPinned)
        db.gifts().upsert(updated)
        sync.pushGift(updated)
        null
    }

    companion object { const val MAX_PINNED = 8 }
}
