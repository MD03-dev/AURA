package com.aura.app.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/** Lossless trim (stream copy, no re-encode) using MediaExtractor + MediaMuxer. */
object VideoTrimmer {
    private const val DEFAULT_BUFFER = 2 * 1024 * 1024

    fun durationMs(context: Context, source: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, source)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Trims [startMs]..[endMs] and stores the result in Movies/ZUSE AI. Returns the file name. */
    fun trimToGallery(context: Context, source: Uri, startMs: Long, endMs: Long): String {
        val name = "ZUSE_${System.currentTimeMillis()}.mp4"
        val temp = File(context.cacheDir, name)
        try {
            trim(context, source, temp, startMs, endMs)
            saveToGallery(context, temp, name)
        } finally {
            temp.delete()
        }
        return name
    }

    fun trim(context: Context, source: Uri, output: File, startMs: Long, endMs: Long) {
        require(endMs > startMs) { "Điểm kết thúc phải sau điểm bắt đầu." }
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(context, source, null)
            val m = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = m
            val trackMap = HashMap<Int, Int>()
            var bufferSize = DEFAULT_BUFFER
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                extractor.selectTrack(i)
                trackMap[i] = m.addTrack(format)
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    bufferSize = maxOf(bufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
            require(trackMap.isNotEmpty()) { "Không tìm thấy track video/audio trong tệp." }
            m.setOrientationHint(rotationOf(context, source))
            m.start()
            started = true

            extractor.seekTo(startMs * 1000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buffer = ByteBuffer.allocate(bufferSize)
            val info = MediaCodec.BufferInfo()
            val endUs = endMs * 1000
            var baseUs = -1L
            while (true) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val timeUs = extractor.sampleTime
                if (timeUs < 0 || timeUs > endUs) break
                if (baseUs < 0) baseUs = timeUs
                info.offset = 0
                info.size = size
                info.presentationTimeUs = timeUs - baseUs
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                val outTrack = trackMap[extractor.sampleTrackIndex]
                if (outTrack != null) m.writeSampleData(outTrack, buffer, info)
                extractor.advance()
            }
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    private fun rotationOf(context: Context, source: Uri): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, source)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (_: Exception) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveToGallery(context: Context, file: File, displayName: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/ZUSE AI")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Không tạo được mục trong thư viện video.")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Không mở được tệp đích.")
            out.use { stream -> file.inputStream().use { it.copyTo(stream) } }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }
}
