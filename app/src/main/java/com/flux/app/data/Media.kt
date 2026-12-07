package com.flux.app.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** A picked attachment already copied into app storage. */
data class StoredFile(val path: String, val name: String, val size: Long)

/**
 * Media kept on disk instead of in the database (iOS keeps it in SwiftData external storage):
 * filesDir/media for message payloads, filesDir/avatars for profile photos.
 */
class MediaStore(private val context: Context) {
    private val mediaDir get() = File(context.filesDir, "media").apply { mkdirs() }
    private val avatarDir get() = File(context.filesDir, "avatars").apply { mkdirs() }

    /** iOS ImageStore.downsample(maxPixel: 1600) for chat photos. */
    suspend fun importPhoto(uri: Uri): StoredFile? = withContext(Dispatchers.IO) {
        val bmp = decode(uri, 1600) ?: return@withContext null
        val file = File(mediaDir, "${UUID.randomUUID()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()
        StoredFile(file.absolutePath, "photo.jpg", file.length())
    }

    /** Any document, copied byte for byte with its display name. */
    suspend fun importFile(uri: Uri): StoredFile? = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: "file"
        val ext = name.substringAfterLast('.', "").take(10).filter { it.isLetterOrDigit() }
        val file = File(mediaDir, UUID.randomUUID().toString() + if (ext.isNotEmpty()) ".$ext" else "")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { inp -> file.outputStream().use { inp.copyTo(it) } }
            StoredFile(file.absolutePath, name, file.length())
        } catch (e: Exception) {
            file.delete()
            null
        }
    }

    /** Profile photo: 512 px JPEG (iOS EditProfileView downsample maxPixel 512). */
    suspend fun importAvatar(uri: Uri, accountId: String): String? = withContext(Dispatchers.IO) {
        val bmp = decode(uri, 512) ?: return@withContext null
        // A new name each time so image caches never show the previous photo.
        val file = File(avatarDir, "$accountId-${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        bmp.recycle()
        file.absolutePath
    }

    fun newVoiceFile(): File = File(mediaDir, "voice-${UUID.randomUUID()}.m4a")

    fun delete(path: String?) {
        if (path != null) File(path).delete()
    }

    fun mediaBytes(): Long = listOf(mediaDir, avatarDir).sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }

    /** Share sheet with the original file name (iOS FileExport + ActivityView). */
    fun share(path: String, name: String) {
        val uri = exportUri(path, name) ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime(name)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        start(Intent.createChooser(send, null))
    }

    /** Opens the file in a viewer app; falls back to the share sheet when none handles it. */
    fun open(path: String, name: String) {
        val uri = exportUri(path, name) ?: return
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime(name))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (!start(view)) share(path, name)
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    /** Copies the payload to cache/share/<random>/<name> so the receiving app sees the real file name. */
    private fun exportUri(path: String, name: String): Uri? {
        val src = File(path)
        if (!src.exists()) return null
        val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { src.name }
        val dir = File(context.cacheDir, "share/${UUID.randomUUID()}").apply { mkdirs() }
        val out = File(dir, safe)
        src.copyTo(out, overwrite = true)
        return FileProvider.getUriForFile(context, "${context.packageName}.files", out)
    }

    private fun mime(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "*/*"

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    /** Decodes with EXIF orientation applied (API 28+) and scales the longest side down to maxPixel. */
    private fun decode(uri: Uri, maxPixel: Int): Bitmap? = try {
        val bmp = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > maxPixel) {
                    val k = maxPixel.toFloat() / longest
                    decoder.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPixel) sample *= 2
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
            raw?.let { scaleDown(it, maxPixel) }
        }
        bmp
    } catch (e: Exception) {
        null
    }

    private fun scaleDown(src: Bitmap, maxPixel: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxPixel) return src
        val k = maxPixel.toFloat() / longest
        val out = Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
        if (out !== src) src.recycle()
        return out
    }
}

/** Voice notes as AAC in .m4a, mono 44.1 kHz (iOS VoiceRecorder). */
class VoiceRecorder(private val context: Context, private val media: MediaStore) {
    var isRecording by mutableStateOf(false)
        private set
    var elapsed by mutableFloatStateOf(0f)
        private set
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L
    private var ticker: Job? = null
    private val scope: CoroutineScope = MainScope()

    /** Caller must hold RECORD_AUDIO. Returns false if the recorder could not start. */
    fun start(): Boolean {
        if (isRecording) return true
        val out = media.newVoiceFile()
        val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioChannels(1)
            rec.setAudioSamplingRate(44_100)
            rec.setAudioEncodingBitRate(64_000)
            rec.setOutputFile(out.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            file = out
            startedAt = System.currentTimeMillis()
            elapsed = 0f
            isRecording = true
            ticker = scope.launch {
                while (isActive) {
                    elapsed = (System.currentTimeMillis() - startedAt) / 1000f
                    delay(200)
                }
            }
            true
        } catch (e: Exception) {
            rec.release()
            out.delete()
            false
        }
    }

    /** Returns the file and its duration; null when cancelled or shorter than 0.5 s. */
    fun stop(keep: Boolean): Pair<StoredFile, Double>? {
        val rec = recorder ?: return null
        val duration = (System.currentTimeMillis() - startedAt) / 1000.0
        ticker?.cancel()
        ticker = null
        val ok = try { rec.stop(); true } catch (e: Exception) { false }
        rec.release()
        recorder = null
        isRecording = false
        val out = file
        file = null
        if (!keep || !ok || duration < 0.5 || out == null) {
            out?.delete()
            return null
        }
        return StoredFile(out.absolutePath, "voice.m4a", out.length()) to duration
    }
}

/** One shared player, so starting a voice note stops the previous one (iOS AudioPlayerCenter). */
class AudioPlayerCenter {
    var playingId by mutableStateOf<String?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private val scope: CoroutineScope = MainScope()

    fun toggle(id: String, path: String?) {
        if (playingId == id) { stop(); return }
        stop()
        if (path == null || !File(path).exists()) return
        try {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.setOnCompletionListener { stop() }
            mp.prepare()
            mp.start()
            player = mp
            playingId = id
            progress = 0f
            ticker = scope.launch {
                while (isActive) {
                    val p = player ?: break
                    if (p.duration > 0) progress = p.currentPosition.toFloat() / p.duration
                    delay(50)
                }
            }
        } catch (e: Exception) {
            stop()
        }
    }

    fun stop() {
        ticker?.cancel()
        ticker = null
        player?.release()
        player = null
        playingId = null
        progress = 0f
    }
}
