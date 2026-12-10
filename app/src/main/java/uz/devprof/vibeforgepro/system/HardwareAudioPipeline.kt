package uz.devprof.vibeforgepro.system

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import uz.devprof.vibeforgepro.bridge.NativeAudioBridge
import uz.devprof.vibeforgepro.model.EffectConfig
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt

object HardwareAudioPipeline {

    // 1, 2, 6 (5.1) yoki 8 (7.1) kanalli PCM ni sifat yo'qotishsiz 2 kanalli Stereo ga o'tkazish
    fun downmixToStereo(rawShorts: ShortArray, channels: Int): ShortArray {
        if (channels == 2) return rawShorts
        if (channels <= 1) {
            return ShortArray(rawShorts.size * 2).also { out ->
                for (i in rawShorts.indices) {
                    out[i * 2] = rawShorts[i]
                    out[i * 2 + 1] = rawShorts[i]
                }
            }
        }
        val frames = rawShorts.size / channels
        val out = ShortArray(frames * 2)
        for (f in 0 until frames) {
            val base = f * channels
            var left = rawShorts[base].toFloat()
            var right = rawShorts[base + 1].toFloat()

            // Center (3-kanal - vokal!) va LFE/Surround kanallarni muvozanatli qo'shish
            if (channels >= 3) {
                val center = rawShorts[base + 2].toFloat() * 0.707f
                left += center
                right += center
            }
            if (channels >= 6) {
                val lfe = rawShorts[base + 3].toFloat() * 0.50f
                val ls = rawShorts[base + 4].toFloat() * 0.65f
                val rs = rawShorts[base + 5].toFloat() * 0.65f
                left += lfe + ls
                right += lfe + rs
            }
            if (channels >= 8) {
                val rls = rawShorts[base + 6].toFloat() * 0.55f
                val rrs = rawShorts[base + 7].toFloat() * 0.55f
                left += rls
                right += rrs
            }

            out[f * 2] = (left * 0.72f).roundToInt().coerceIn(-32768, 32767).toShort()
            out[f * 2 + 1] = (right * 0.72f).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    fun processAudioFile(
        context: Context,
        inputUri: Uri,
        outputFd: Int,
        config: EffectConfig
    ): Boolean {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var sessionPtr = 0L
        val pfd = ParcelFileDescriptor.adoptFd(outputFd)

        try {
            val id3HeaderBytes = buildId3v2HeaderFromUri(context, inputUri)
            if (id3HeaderBytes.isNotEmpty()) {
                FileOutputStream(pfd.fileDescriptor).write(id3HeaderBytes)
            }

            extractor.setDataSource(context, inputUri, null)

            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }

            if (audioTrackIndex < 0 || inputFormat == null) return false

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            sessionPtr = NativeAudioBridge.createSession(
                sampleRate = sampleRate,
                outputFd = pfd.fd,
                cfg = config
            )

            val batchCapacity = 65536
            val batchShorts = ShortArray(batchCapacity)
            var batchCursor = 0

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false
            var processedFrames = 0L

            while (!sawOutputEOS) {
                if (!sawInputEOS) {
                    val inBufIdx = decoder.dequeueInputBuffer(2_000)
                    if (inBufIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inBufIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(
                                inBufIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            sawInputEOS = true
                        } else {
                            decoder.queueInputBuffer(
                                inBufIdx, 0, sampleSize, extractor.sampleTime, 0
                            )
                            extractor.advance()
                        }
                    }
                }

                val outBufIdx = decoder.dequeueOutputBuffer(bufferInfo, 2_000)
                if (outBufIdx >= 0) {
                    val outBuf = decoder.getOutputBuffer(outBufIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)

                        val shortCount = bufferInfo.size / 2
                        val rawShorts = ShortArray(shortCount)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)

                        val stereoShorts = downmixToStereo(rawShorts, channels)
                        val stereoCount = stereoShorts.size

                        if (batchCursor + stereoCount > batchCapacity && batchCursor > 0) {
                            val frames = batchCursor / 2
                            NativeAudioBridge.nativeProcessPcm(sessionPtr, batchShorts, frames)
                            processedFrames += frames
                            batchCursor = 0
                        }

                        if (stereoCount <= batchCapacity) {
                            System.arraycopy(stereoShorts, 0, batchShorts, batchCursor, stereoCount)
                            batchCursor += stereoCount
                        } else {
                            NativeAudioBridge.nativeProcessPcm(sessionPtr, stereoShorts, stereoCount / 2)
                            processedFrames += stereoCount / 2
                        }
                    }

                    decoder.releaseOutputBuffer(outBufIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                }
            }

            if (batchCursor > 0) {
                val frames = batchCursor / 2
                NativeAudioBridge.nativeProcessPcm(sessionPtr, batchShorts, frames)
                processedFrames += frames
            }

            if (sessionPtr != 0L) {
                NativeAudioBridge.nativeFinishAndDestroySession(sessionPtr)
                sessionPtr = 0L
            }
            return processedFrames > 0
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            if (sessionPtr != 0L) NativeAudioBridge.nativeFinishAndDestroySession(sessionPtr)
            try { decoder?.stop(); decoder?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
            try { pfd.close() } catch (_: Exception) {}
        }
    }

    private fun buildId3v2HeaderFromUri(context: Context, uri: Uri): ByteArray {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val coverArt = retriever.embeddedPicture

            val framesOut = ByteArrayOutputStream()
            if (!title.isNullOrBlank()) framesOut.write(createTextFrame("TIT2", title))
            if (!artist.isNullOrBlank()) framesOut.write(createTextFrame("TPE1", artist))
            if (!album.isNullOrBlank()) framesOut.write(createTextFrame("TALB", album))
            if (coverArt != null && coverArt.isNotEmpty()) {
                framesOut.write(createApicFrame(coverArt))
            }

            val body = framesOut.toByteArray()
            if (body.isEmpty()) return ByteArray(0)

            val sz = body.size
            val header = byteArrayOf(
                'I'.code.toByte(),
                'D'.code.toByte(),
                '3'.code.toByte(),
                3,
                0,
                0,
                ((sz shr 21) and 0x7F).toByte(),
                ((sz shr 14) and 0x7F).toByte(),
                ((sz shr 7) and 0x7F).toByte(),
                (sz and 0x7F).toByte()
            )
            header + body
        } catch (_: Exception) {
            ByteArray(0)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun createTextFrame(frameId: String, text: String): ByteArray {
        val textBytes = text.toByteArray(StandardCharsets.UTF_16)
        val size = 1 + textBytes.size
        val out = ByteArrayOutputStream()
        out.write(frameId.toByteArray(StandardCharsets.US_ASCII))
        out.write(intToBytesBE(size))
        out.write(byteArrayOf(0, 0))
        out.write(1)
        out.write(textBytes)
        return out.toByteArray()
    }
    private fun createApicFrame(imageBytes: ByteArray): ByteArray {
        val mime = "image/jpeg".toByteArray(StandardCharsets.US_ASCII)
        val size = 1 + mime.size + 1 + 1 + 1 + imageBytes.size
        val out = ByteArrayOutputStream()
        out.write("APIC".toByteArray(StandardCharsets.US_ASCII))
        out.write(intToBytesBE(size))
        out.write(byteArrayOf(0, 0))
        out.write(0)
        out.write(mime)
        out.write(0)
        out.write(3)
        out.write(0)
        out.write(imageBytes)
        return out.toByteArray()
    }
    private fun intToBytesBE(value: Int): ByteArray = byteArrayOf(
        ((value shr 24) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )
}