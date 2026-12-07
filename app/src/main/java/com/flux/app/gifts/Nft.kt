package com.flux.app.gifts

import android.content.Context
import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import kotlin.random.Random

@Immutable data class NftModel(val name: String, val file: String, val rarity: Int)
@Immutable data class NftBackdrop(val name: String, val center: Color, val edge: Color, val pattern: Color, val text: Color, val rarity: Int)
@Immutable data class NftPattern(val name: String, val index: Int, val rarity: Int)
@Immutable data class NftLook(val model: NftModel, val backdrop: NftBackdrop, val pattern: NftPattern)

/** iOS NFTCollectionConfig: same IDs, prices, limits, supplies and defaults. */
@Immutable
data class NftConfig(
    val catalogId: String, val title: String, val dir: String, val json: String,
    val price: Int, val limit: Int, val supply: Int, val tint: Long,
    val defaultBackdrop: String, val defaultPattern: String?,
)

class NftCollection(
    val config: NftConfig,
    val giftName: String,
    val originalFile: String,
    val atlasFile: String,
    val cell: Int,
    val columns: Int,
    val models: List<NftModel>,
    val backdrops: List<NftBackdrop>,
    val patterns: List<NftPattern>,
    val packFile: String?,
    val pack: Map<String, IntArray>,
) {
    val defaultBackdrop: NftBackdrop = backdrops.firstOrNull { it.name == config.defaultBackdrop } ?: backdrops.firstOrNull()
        ?: NftBackdrop("Black", Color(0xFF363738), Color(0xFF0E0F0F), Color(0xFF6C6868), Color(0xFFA9A9A9), 10)
    val defaultPattern: NftPattern = patterns.firstOrNull { it.name == config.defaultPattern } ?: patterns.firstOrNull()
        ?: NftPattern("", 0, 0)
    val isEmpty: Boolean get() = models.isEmpty()

    fun look(model: String?, backdrop: String?, pattern: String?): NftLook? {
        val m = models.firstOrNull { it.name == model } ?: return null
        val b = backdrops.firstOrNull { it.name == backdrop } ?: return null
        val p = patterns.firstOrNull { it.name == pattern } ?: return null
        return NftLook(m, b, p)
    }

    /** Random result weighted by rarityPermille, as iOS NFTCollection.roll(). */
    fun roll(): NftLook? {
        val m = weighted(models) { it.rarity } ?: return null
        val b = weighted(backdrops) { it.rarity } ?: return null
        val p = weighted(patterns) { it.rarity } ?: return null
        return NftLook(m, b, p)
    }

    fun randomModel(exclude: String?) = models.filter { it.name != exclude }.randomOrNull() ?: models.first()
    fun randomBackdrop(exclude: String?) = backdrops.filter { it.name != exclude }.randomOrNull() ?: defaultBackdrop
    fun randomPattern(exclude: String?) = patterns.filter { it.name != exclude }.randomOrNull() ?: defaultPattern

    companion object {
        fun <T> weighted(items: List<T>, weight: (T) -> Int): T? {
            if (items.isEmpty()) return null
            val total = items.sumOf { maxOf(weight(it), 0) }
            if (total <= 0) return items.random()
            var roll = Random.nextInt(total)
            for (item in items) {
                roll -= maxOf(weight(item), 0)
                if (roll < 0) return item
            }
            return items.last()
        }
    }
}

/**
 * Offline gift assets (copied from the iOS resources into assets/gifts by Gradle).
 * Logs every stage under the tag "FluxGifts".
 */
object Nft {
    private const val TAG = "FluxGifts"
    const val UPGRADE_PRICE = 250

    val configs: List<NftConfig> = listOf(
        NftConfig("gift_limited_pepe", "Plush Pepe", "gifts/PlushPepe", "plush_pepe.json", 5000, 100, 2_850, 0x16A34A, "Pacific Green", "Clover"),
        NftConfig("gift_durovs_cap", "Durov's Cap", "gifts/NFT/durovs_cap", "nft_durovs_cap.json", 25000, 100, 6_100, 0x2563EB, "Midnight Blue", null),
        NftConfig("gift_precious_peach", "Precious Peach", "gifts/NFT/precious_peach", "nft_precious_peach.json", 10000, 150, 3_400, 0xF97316, "Sky Blue", null),
        NftConfig("gift_heart_locket", "Heart Locket", "gifts/NFT/heart_locket", "nft_heart_locket.json", 15000, 100, 1_500, 0xE11D48, "French Violet", null),
        NftConfig("gift_astral_shard", "Astral Shard", "gifts/NFT/astral_shard", "nft_astral_shard.json", 7500, 200, 4_200, 0x7C3AED, "Electric Purple", null),
    )

    private lateinit var assets: AssetManager
    private val loaded = ConcurrentHashMap<String, NftCollection>()
    private val errors = ConcurrentHashMap<String, String>()

    fun init(context: Context) {
        assets = context.applicationContext.assets
        val root = runCatching { assets.list("gifts")?.toList() }.getOrNull()
        Log.i(TAG, "init: assets/gifts = $root")
    }

    fun config(catalogId: String?): NftConfig? = configs.firstOrNull { it.catalogId == catalogId }

    fun collection(catalogId: String?): NftCollection? {
        val cfg = config(catalogId) ?: return null
        loaded[cfg.catalogId]?.let { return it }
        val c = load(cfg)
        loaded[cfg.catalogId] = c
        return c
    }

    fun error(catalogId: String): String? = errors[catalogId]

    private fun color(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

    private fun load(cfg: NftConfig): NftCollection {
        val path = "${cfg.dir}/${cfg.json}"
        return try {
            val text = assets.open(path).use { it.readBytes().toString(Charsets.UTF_8) }
            Log.i(TAG, "read $path (${text.length} chars)")
            val d = JSONObject(text)
            val atlas = d.getJSONObject("patternAtlas")
            val m = d.getJSONArray("models")
            val models = (0 until m.length()).map { i -> m.getJSONObject(i).let { NftModel(it.getString("name"), it.getString("file"), it.optInt("rarityPermille", 10)) } }
            val b = d.getJSONArray("backdrops")
            val backdrops = (0 until b.length()).map { i ->
                b.getJSONObject(i).let {
                    NftBackdrop(it.getString("name"), color(it.getString("center")), color(it.getString("edge")),
                        color(it.getString("pattern")), color(it.getString("text")), it.optInt("rarityPermille", 10))
                }
            }
            val p = d.getJSONArray("patterns")
            val patterns = (0 until p.length()).map { i -> p.getJSONObject(i).let { NftPattern(it.getString("name"), it.getInt("index"), it.optInt("rarityPermille", 10)) } }
            var packFile: String? = null
            val pack = HashMap<String, IntArray>()
            d.optJSONObject("pack")?.let { pk ->
                packFile = pk.getString("file")
                val entries = pk.getJSONObject("entries")
                entries.keys().forEach { k ->
                    val r = entries.getJSONArray(k)
                    if (r.length() == 2) pack[k] = intArrayOf(r.getInt(0), r.getInt(1))
                }
            }
            val c = NftCollection(cfg, d.optString("gift", cfg.title), d.optString("original", ""), atlas.getString("file"),
                atlas.optInt("cell", 96), atlas.optInt("columns", 20), models, backdrops, patterns, packFile, pack)
            Log.i(TAG, "parsed ${cfg.title}: models=${models.size} backdrops=${backdrops.size} patterns=${patterns.size} pack=${packFile ?: "-"} entries=${pack.size}")
            if (models.isEmpty()) errors[cfg.catalogId] = "no models in $path"
            c
        } catch (e: Exception) {
            Log.e(TAG, "failed to load $path", e)
            errors[cfg.catalogId] = "${e.javaClass.simpleName}: ${e.message}"
            NftCollection(cfg, cfg.title, "", "", 96, 20, emptyList(), emptyList(), emptyList(), null, emptyMap())
        }
    }

    /** "N collections, M models, B backdrops, P patterns" for the debug screen. */
    fun stats(): String {
        val all = configs.mapNotNull { collection(it.catalogId) }
        val ok = all.count { !it.isEmpty }
        val lines = all.joinToString("\n") { "${it.config.title}: ${it.models.size} / ${it.backdrops.size} / ${it.patterns.size}" + (error(it.config.catalogId)?.let { e -> "  ERROR $e" } ?: "") }
        return "collections $ok/${configs.size}, models ${all.sumOf { it.models.size }}, backdrops ${all.sumOf { it.backdrops.size }}, " +
            "patterns ${all.sumOf { it.patterns.size }}\n$lines"
    }

    // ---- raw bytes: pack range or loose file ----

    fun bytes(c: NftCollection, name: String, ext: String): ByteArray? {
        if (name.isEmpty()) return null
        val range = c.pack["$name.$ext"]
        if (range != null && c.packFile != null) {
            readRange("${c.config.dir}/${c.packFile}.bin", range[0], range[1])?.let { return it }
        }
        return try {
            assets.open("${c.config.dir}/$name.$ext").use { it.readBytes() }
        } catch (e: Exception) {
            Log.w(TAG, "missing ${c.config.dir}/$name.$ext")
            null
        }
    }

    private fun readRange(path: String, offset: Int, length: Int): ByteArray? = try {
        assets.openFd(path).createInputStream().use { ins ->
            val ch = ins.channel
            val start = ins.channel.position()
            val buf = ByteBuffer.allocate(length)
            var pos = start + offset
            while (buf.hasRemaining()) {
                val n = ch.read(buf, pos)
                if (n <= 0) break
                pos += n
            }
            buf.array()
        }
    } catch (e: Exception) {
        // Compressed asset (no openFd): stream and skip.
        try {
            assets.open(path).use { s ->
                var skip = offset.toLong()
                while (skip > 0) { val k = s.skip(skip); if (k <= 0) break; skip -= k }
                val out = ByteArray(length)
                var read = 0
                while (read < length) { val n = s.read(out, read, length - read); if (n < 0) break; read += n }
                out
            }
        } catch (e2: Exception) {
            Log.e(TAG, "cannot read $path", e2)
            null
        }
    }

    // ---- decoded images (cached) ----

    private val images = object : LruCache<String, ImageBitmap>(40 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cachedThumb(c: NftCollection, file: String, px: Int): ImageBitmap? = images.get("t|${c.config.catalogId}|$file|$px")

    /** Static model PNG, downsampled to about `px` pixels. Call off the main thread. */
    fun thumb(c: NftCollection, file: String, px: Int): ImageBitmap? {
        val key = "t|${c.config.catalogId}|$file|$px"
        images.get(key)?.let { return it }
        val data = bytes(c, file, "png") ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= px) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val img = bmp.asImageBitmap().also { it.prepareToDraw() }
        images.put(key, img)
        return img
    }

    private val decoders = ConcurrentHashMap<String, BitmapRegionDecoder>()

    fun cachedPattern(c: NftCollection, index: Int): ImageBitmap? = images.get("p|${c.config.catalogId}|$index")

    /** One cell of the pattern atlas (white symbol, tinted when drawn). Call off the main thread. */
    @Suppress("DEPRECATION")
    fun pattern(c: NftCollection, index: Int): ImageBitmap? {
        val key = "p|${c.config.catalogId}|$index"
        images.get(key)?.let { return it }
        if (c.atlasFile.isEmpty()) return null
        val path = "${c.config.dir}/${c.atlasFile}.png"
        val decoder = decoders[path] ?: try {
            assets.open(path).use { BitmapRegionDecoder.newInstance(it, false) }?.also { decoders[path] = it }
        } catch (e: Exception) {
            Log.e(TAG, "atlas $path", e); null
        } ?: return null
        val x = (index % c.columns) * c.cell
        val y = (index / c.columns) * c.cell
        val bmp = synchronized(decoder) {
            runCatching { decoder.decodeRegion(Rect(x, y, x + c.cell, y + c.cell), null) }.getOrNull()
        } ?: return null
        val img = bmp.asImageBitmap()
        images.put(key, img)
        return img
    }

    private val compositions = LruCache<String, LottieComposition>(14)

    fun cachedComposition(c: NftCollection, file: String): LottieComposition? = compositions.get("${c.config.catalogId}|$file")

    /** .tgs = gzip Lottie JSON. Call off the main thread. */
    fun composition(c: NftCollection, file: String): LottieComposition? {
        val key = "${c.config.catalogId}|$file"
        compositions.get(key)?.let { return it }
        val data = bytes(c, file, "tgs") ?: return null
        val comp = try {
            GZIPInputStream(ByteArrayInputStream(data)).use { LottieCompositionFactory.fromJsonInputStreamSync(it, "tgs:$key").value }
        } catch (e: Exception) {
            Log.e(TAG, "tgs $file", e); null
        } ?: return null
        compositions.put(key, comp)
        return comp
    }

    /** Decode every model thumbnail and pattern cell before the roulette starts (no decoding during it). */
    fun prewarm(c: NftCollection, px: Int) {
        c.models.forEach { thumb(c, it.file, px) }
        c.patterns.forEach { pattern(c, it.index) }
    }

    /** iOS NFTStats.valueStars. */
    fun valueStars(look: NftLook, basePrice: Int): Int {
        val boost = 30.0 / maxOf(look.model.rarity, 1) * 0.6 + 20.0 / maxOf(look.backdrop.rarity, 1) * 0.25 +
            5.0 / maxOf(look.pattern.rarity, 1) * 0.15
        val value = basePrice * minOf(boost, 6.0) * (0.9 + Random.nextDouble() * 0.25)
        return maxOf(25, Math.round(value / 25).toInt() * 25)
    }

    fun rarity(permille: Int): String {
        val v = permille / 10.0
        return if (v == Math.floor(v)) "${v.toInt()}%" else String.format("%.1f%%", v)
    }

    fun grouped(v: Int): String = String.format("%,d", v).replace(',', '\u00A0')
}
