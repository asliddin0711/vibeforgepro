package uz.devprof.vibeforgepro.model

import android.net.Uri
import java.util.UUID

enum class TrackStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val name: String,
    val artist: String = "Noma'lum ijrochi",
    val album: String = "VibeForge Studio",
    val durationMs: Long = 0L,
    val extension: String = "MP3",
    val sizeBytes: Long = 0L,
    val folderName: String = "Music",
    val parentTreeUri: Uri? = null,
    val status: TrackStatus = TrackStatus.PENDING,
    val progress: Float = 0f
)

data class EffectConfig(
    val autoMasteringEnabled: Boolean = true,
    val vocalInstEnabled: Boolean = true,
    val graphicEqEnabled: Boolean = true,

    val transientAnalogEnabled: Boolean = true,
    val bassEnabled: Boolean = true,
    val superBassXEnabled: Boolean = false,
    val carizerEnabled: Boolean = true,
    val stage3dEnabled: Boolean = true,
    val concertEnabled: Boolean = false,
    val echoEnabled: Boolean = false,
    val audio8dEnabled: Boolean = false,
    val lufsNormEnabled: Boolean = true,

    val vocalFocusAmount: Float = 0.72f,
    val deEsserAmount: Float = 0.60f,
    val midPresenceAmount: Float = 0.58f,
    val instClarityAmount: Float = 0.70f,
    val stereoWidthAmount: Float = 0.65f,
    val tubeWarmthAmount: Float = 0.52f,

    // 10-Band Grafik Ekvalayzer (32Hz, 64Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz)
    val eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),

    val transientAnalogAmount: Float = 0.65f,
    val bassAmount: Float = 0.50f,
    val punchBassAmount: Float = 0.52f,
    val superBassXAmount: Float = 0.65f,
    val carizerAmount: Float = 0.65f,
    val stage3dAmount: Float = 0.72f,
    val concertAmount: Float = 0.24f,
    val echoAmount: Float = 0.25f,
    val audio8dSpeed: Float = 0.32f,
    val audio8dDepth: Float = 0.88f,

    val bypassOriginal: Boolean = false,
    val bitrateKbps: Int = 320
)

data class HardwareTelemetry(
    val totalRamGb: Float = 8.0f,
    val availableRamMb: Long = 4096L,
    val thermalStatus: Int = 0,
    val activeThreads: Int = 4
)
