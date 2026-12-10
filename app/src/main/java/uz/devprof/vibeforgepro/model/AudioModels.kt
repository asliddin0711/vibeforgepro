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
    val liveRealismEnabled: Boolean = true,
    val multibandCompEnabled: Boolean = true,

    val aiRestoreEnabled: Boolean = true,
    val stage3dEnabled: Boolean = true,
    val transientAnalogEnabled: Boolean = true,
    val bassEnabled: Boolean = true,
    val superBassXEnabled: Boolean = false,
    val carizerEnabled: Boolean = true,
    val concertEnabled: Boolean = false,
    val echoEnabled: Boolean = false,
    val audio8dEnabled: Boolean = false,
    val lufsNormEnabled: Boolean = true,

    // Mikro-aniqlikdagi Vokal, Mid, Stereo va Bass parametrlari
    val vocalFocusAmount: Float = 0.72f,
    val deEsserAmount: Float = 0.60f,
    val midPresenceAmount: Float = 0.58f,
    val instClarityAmount: Float = 0.70f,
    val stereoWidthAmount: Float = 0.65f,
    val tubeWarmthAmount: Float = 0.52f,
    val liveRealismAmount: Float = 0.62f,
    val carTimeAlignMs: Float = 1.40f,

    val aiRestoreAmount: Float = 0.78f,
    val stage3dAmount: Float = 0.68f,
    val transientAnalogAmount: Float = 0.58f,
    val bassAmount: Float = 0.48f,
    val punchBassAmount: Float = 0.50f,
    val superBassXAmount: Float = 0.62f,
    val carizerAmount: Float = 0.62f,
    val concertAmount: Float = 0.22f,
    val echoAmount: Float = 0.25f,
    val audio8dSpeed: Float = 0.32f,
    val audio8dDepth: Float = 0.85f,

    val bypassOriginal: Boolean = false,
    val bitrateKbps: Int = 320
)

data class HardwareTelemetry(
    val totalRamGb: Float = 8.0f,
    val availableRamMb: Long = 4096L,
    val thermalStatus: Int = 0,
    val activeThreads: Int = 4
)
