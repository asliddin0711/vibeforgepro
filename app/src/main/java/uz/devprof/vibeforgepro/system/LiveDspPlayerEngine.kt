package uz.devprof.vibeforgepro.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.devprof.vibeforgepro.bridge.NativeAudioBridge
import uz.devprof.vibeforgepro.model.AudioTrackItem
import java.nio.ByteOrder
import kotlin.math.abs

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

object LiveDspPlayerEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    private val _currentTrack = MutableStateFlow<AudioTrackItem?>(null)
    val currentTrack = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs = _durationMs.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled = _isShuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.ALL)
    val repeatMode = _repeatMode.asStateFlow()

    private val _spectrumBars = MutableStateFlow(List(16) { 0.12f })
    val spectrumBars = _spectrumBars.asStateFlow()

    @Volatile
    private var paused = false

    @Volatile
    private var seekTargetUs = -1L

    private var originalQueue: List<AudioTrackItem> = emptyList()
    private var activeQueue: List<AudioTrackItem> = emptyList()
    private var currentIndex = -1
    private var appContext: Context? = null

    fun playQueue(context: Context, tracks: List<AudioTrackItem>, startIndex: Int, forceShuffle: Boolean? = null) {
        if (tracks.isEmpty()) return
        appContext = context.applicationContext
        originalQueue = tracks

        val shuffle = forceShuffle ?: _isShuffleEnabled.value
        _isShuffleEnabled.value = shuffle

        if (shuffle) {
            val picked = tracks.getOrNull(startIndex)
            val rest = tracks.filterIndexed { idx, _ -> idx != startIndex }.shuffled()
            activeQueue = if (picked != null) listOf(picked) + rest else tracks.shuffled()
            currentIndex = 0
        } else {
            activeQueue = tracks
            currentIndex = startIndex.coerceIn(0, tracks.lastIndex)
        }
        startTrackInternal(activeQueue[currentIndex])
    }

    fun toggleShuffle() {
        val nextShuffle = !_isShuffleEnabled.value
        _isShuffleEnabled.value = nextShuffle
        val current = _currentTrack.value ?: return
        if (nextShuffle) {
            val rest = originalQueue.filter { it.id != current.id }.shuffled()
            activeQueue = listOf(current) + rest
            currentIndex = 0
        } else {
            activeQueue = originalQueue
            currentIndex = originalQueue.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        }
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    fun togglePlayPause() {
        if (_currentTrack.value == null) return
        paused = !paused
        _isPlaying.value = !paused
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _durationMs.value.coerceAtLeast(1L))
        seekTargetUs = clamped * 1000L
        _positionMs.value = clamped
    }

    fun skipBy(deltaMs: Long) {
        if (_currentTrack.value == null) return
        seekTo(_positionMs.value + deltaMs)
    }

    fun playNext(fromAutoComplete: Boolean = false) {
        if (activeQueue.isEmpty()) return
        if (fromAutoComplete && _repeatMode.value == RepeatMode.ONE) {
            startTrackInternal(activeQueue[currentIndex])
            return
        }
        if (currentIndex + 1 >= activeQueue.size) {
            if (fromAutoComplete && _repeatMode.value == RepeatMode.OFF) {
                paused = true
                _isPlaying.value = false
                return
            }
            currentIndex = 0
        } else {
            currentIndex++
        }
        startTrackInternal(activeQueue[currentIndex])
    }

    fun playPrevious() {
        if (activeQueue.isEmpty()) return
        if (_positionMs.value > 4000L) {
            seekTo(0L)
            return
        }
        currentIndex = if (currentIndex - 1 < 0) activeQueue.lastIndex else currentIndex - 1
        startTrackInternal(activeQueue[currentIndex])
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
        _isPlaying.value = false
        _currentTrack.value = null
        _positionMs.value = 0L
        _spectrumBars.value = List(16) { 0.08f }
    }

    private fun startTrackInternal(track: AudioTrackItem) {
        val ctx = appContext ?: return
        playbackJob?.cancel()
        paused = false
        seekTargetUs = -1L
        _currentTrack.value = track
        _isPlaying.value = true
        _positionMs.value = 0L
        _durationMs.value = track.durationMs

        playbackJob = scope.launch {
            val extractor = MediaExtractor()
            var decoder: MediaCodec? = null
            var audioTrack: AudioTrack? = null
            var sessionPtr = 0L

            try {
                extractor.setDataSource(ctx, track.uri, null)
                var audioIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                        audioIdx = i
                        format = fmt
                        break
                    }
                }
                if (audioIdx < 0 || format == null) return@launch

                extractor.selectTrack(audioIdx)
                val mime = format.getString(MediaFormat.KEY_MIME)!!
                val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    _durationMs.value = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                }

                decoder = MediaCodec.createDecoderByType(mime).apply {
                    configure(format, null, null, 0)
                    start()
                }

                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(16384)

                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build().apply { play() }

                sessionPtr = NativeAudioBridge.nativeCreateLivePlayerSession(sampleRate)
                val info = MediaCodec.BufferInfo()
                var sawInEOS = false
                var sawOutEOS = false

                while (isActive && !sawOutEOS) {
                    if (paused) {
                        delay(40L)
                        continue
                    }
                    val targetUs = seekTargetUs
                    if (targetUs >= 0L) {
                        extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        decoder.flush()
                        sawInEOS = false
                        seekTargetUs = -1L
                    }
                    if (!sawInEOS) {
                        val inIdx = decoder.dequeueInputBuffer(5_000)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)!!
                            val sz = extractor.readSampleData(inBuf, 0)
                            if (sz < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInEOS = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIdx = decoder.dequeueOutputBuffer(info, 5_000)
                    if (outIdx >= 0) {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val rawShorts = ShortArray(info.size / 2)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)
                            val stereoShorts = HardwareAudioPipeline.downmixToStereo(rawShorts, channels)
                            NativeAudioBridge.nativeProcessPcm(sessionPtr, stereoShorts, stereoShorts.size / 2)
                            updateVisualizer(stereoShorts)
                            audioTrack.write(stereoShorts, 0, stereoShorts.size)
                            _positionMs.value = info.presentationTimeUs / 1000L
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutEOS = true
                    }
                }
                if (isActive && sawOutEOS) playNext(fromAutoComplete = true)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (sessionPtr != 0L) NativeAudioBridge.nativeFinishAndDestroySession(sessionPtr)
                try { audioTrack?.stop(); audioTrack?.release() } catch (_: Exception) {}
                try { decoder?.stop(); decoder?.release() } catch (_: Exception) {}
                try { extractor.release() } catch (_: Exception) {}
            }
        }
    }
    private fun updateVisualizer(pcm: ShortArray) {
        if (pcm.size < 32) return
        val step = (pcm.size / 16).coerceAtLeast(1)
        _spectrumBars.value = List(16) { idx ->
            val sample = abs(pcm[(idx * step).coerceAtMost(pcm.lastIndex)].toInt()) / 32768f
            (sample * 2.4f).coerceIn(0.08f, 1.0f)
        }
    }
}