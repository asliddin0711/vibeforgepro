package uz.devprof.vibeforgepro.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.devprof.vibeforgepro.model.EffectConfig
import uz.devprof.vibeforgepro.system.PresetStorageManager
import java.util.concurrent.ConcurrentHashMap

data class TargetAudioApp(
    val packageName: String,
    val appName: String,
    val isSelected: Boolean
)

object GlobalDolbyAtmosEngine {

    private data class SessionEffectsBundle(
        val packageName: String,
        val dp: DynamicsProcessing?,
        val eq: Equalizer?,
        val bass: BassBoost?
    )

    private val activeSessions = ConcurrentHashMap<Int, SessionEffectsBundle>()
    private var sessionReceiver: BroadcastReceiver? = null

    private val _isGlobalDolbyEnabled = MutableStateFlow(false)
    val isGlobalDolbyEnabled = _isGlobalDolbyEnabled.asStateFlow()

    private val _statusMessage = MutableStateFlow("O'chiq • Ilovalarni belgilab yoqing")
    val statusMessage = _statusMessage.asStateFlow()

    private val _selectedPackages = MutableStateFlow<Set<String>>(emptySet())
    val selectedPackages = _selectedPackages.asStateFlow()

    private var lastConfig: EffectConfig = EffectConfig()

    private val bandFrequencies = floatArrayOf(
        32f, 64f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
    )

    fun loadInstalledAudioApps(context: Context): List<TargetAudioApp> {
        val prefs = context.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)
        val savedSet = prefs.getStringSet("selected_target_apps", null)

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val launchables = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val popularKeywords = listOf(
            "youtube", "telegram", "music", "spotify", "yandex", "tiktok",
            "player", "audio", "sound", "vk", "deezer", "chrome", "vlc", "mxtech", "fm", "instagram"
        )

        val seenPackages = HashSet<String>()
        val defaultSelected = mutableSetOf<String>()
        val result = mutableListOf<TargetAudioApp>()

        for (resolveInfo in launchables) {
            val pkg = resolveInfo.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = resolveInfo.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
            val pkgLower = pkg.lowercase()
            val labelLower = label.lowercase()
            val isMediaRelated = popularKeywords.any {
                pkgLower.contains(it) || labelLower.contains(it)
            }

            if (isMediaRelated) defaultSelected.add(pkg)
            val checked = savedSet?.contains(pkg) ?: isMediaRelated
            result.add(TargetAudioApp(pkg, label, checked))
        }

        val finalSet = savedSet ?: defaultSelected
        _selectedPackages.value = finalSet
        if (savedSet == null) {
            prefs.edit().putStringSet("selected_target_apps", finalSet).apply()
        }

        return result.sortedWith(compareByDescending<TargetAudioApp> { it.isSelected }.thenBy { it.appName })
    }

    fun toggleAppSelection(context: Context, packageName: String, selected: Boolean) {
        val updated = _selectedPackages.value.toMutableSet().apply {
            if (selected) add(packageName) else remove(packageName)
        }
        _selectedPackages.value = updated
        context.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)
            .edit().putStringSet("selected_target_apps", updated).apply()

        if (!selected) {
            activeSessions.filterValues { it.packageName == packageName }.keys.forEach { detachFromSession(it) }
        }
        updateStatusText(lastConfig.bypassOriginal)
    }

    fun enableGlobalDolby(context: Context, cfg: EffectConfig? = null): Boolean {
        val appCtx = context.applicationContext
        val activeCfg = cfg ?: PresetStorageManager(appCtx).loadLastConfig()
        lastConfig = activeCfg

        if (_selectedPackages.value.isEmpty()) loadInstalledAudioApps(appCtx)

        attachToSession(0, "global_mix")
        registerSessionInterceptor(appCtx)
        applyConfigToAllSessions(activeCfg)

        _isGlobalDolbyEnabled.value = true
        updateStatusText(activeCfg.bypassOriginal)

        appCtx.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("global_dolby_active", true).apply()
        return true
    }

    fun disableGlobalDolby(context: Context) {
        val appCtx = context.applicationContext
        unregisterSessionInterceptor(appCtx)
        releaseAllSessions()
        _isGlobalDolbyEnabled.value = false
        _statusMessage.value = "O'chiq • Ilovalarni belgilab yoqing"
        appCtx.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("global_dolby_active", false).apply()
    }

    fun updateFromConfig(cfg: EffectConfig) {
        lastConfig = cfg
        if (_isGlobalDolbyEnabled.value) {
            applyConfigToAllSessions(cfg)
            updateStatusText(cfg.bypassOriginal)
        }
    }

    private fun registerSessionInterceptor(appCtx: Context) {
        if (sessionReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null || !_isGlobalDolbyEnabled.value) return
                val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                val pkgName = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME).orEmpty()
                if (sessionId <= 0) return

                val allowedApps = _selectedPackages.value
                if (pkgName.isNotEmpty() && allowedApps.isNotEmpty() && pkgName !in allowedApps) return

                when (intent.action) {
                    AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                        attachToSession(sessionId, pkgName)
                        applyConfigToSession(activeSessions[sessionId], lastConfig)
                        updateStatusText(lastConfig.bypassOriginal)
                    }
                    AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                        detachFromSession(sessionId)
                        updateStatusText(lastConfig.bypassOriginal)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appCtx.registerReceiver(receiver, filter)
        }
        sessionReceiver = receiver
    }

    private fun unregisterSessionInterceptor(appCtx: Context) {
        sessionReceiver?.let { try { appCtx.unregisterReceiver(it) } catch (_: Exception) {} }
        sessionReceiver = null
    }

    private fun attachToSession(sessionId: Int, packageName: String) {
        if (activeSessions.containsKey(sessionId)) return
        var dp: DynamicsProcessing? = null
        var eq: Equalizer? = null
        var bass: BassBoost? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val builder = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2, true, 10, true, 4, true, 10, true
                )
                dp = DynamicsProcessing(Int.MAX_VALUE, sessionId, builder.build()).apply { enabled = true }
            } catch (_: Exception) {}
        }
        try { eq = Equalizer(Int.MAX_VALUE, sessionId).apply { enabled = true } } catch (_: Exception) {}
        try { bass = BassBoost(Int.MAX_VALUE, sessionId).apply { enabled = true } } catch (_: Exception) {}

        if (dp != null || eq != null || bass != null) {
            activeSessions[sessionId] = SessionEffectsBundle(packageName, dp, eq, bass)
        }
    }

    private fun detachFromSession(sessionId: Int) {
        activeSessions.remove(sessionId)?.let { releaseBundle(it) }
    }

    private fun releaseAllSessions() {
        activeSessions.values.forEach { releaseBundle(it) }
        activeSessions.clear()
    }

    private fun releaseBundle(b: SessionEffectsBundle) {
        try { b.dp?.enabled = false; b.dp?.release() } catch (_: Exception) {}
        try { b.eq?.enabled = false; b.eq?.release() } catch (_: Exception) {}
        try { b.bass?.enabled = false; b.bass?.release() } catch (_: Exception) {}
    }

    private fun updateStatusText(isBypassed: Boolean) {
        if (isBypassed) {
            _statusMessage.value = "PAUZA • Tepa tugma 'ASL OVOZ' holatida"
            return
        }
        val activeExternal = activeSessions.keys.count { it > 0 }
        val selectedCount = _selectedPackages.value.size
        _statusMessage.value = when {
            activeExternal > 0 -> "FAOL • $activeExternal ta ilova sessiyasi ulangan"
            activeSessions.containsKey(0) -> "FAOL • $selectedCount ta belgilangan ilova + Tizim"
            else -> "TAYYOR ($selectedCount ta ilova) • Ilovani oching"
        }
    }
    private fun applyConfigToAllSessions(cfg: EffectConfig) {
        activeSessions.values.forEach { applyConfigToSession(it, cfg) }
    }
    private fun applyConfigToSession(bundle: SessionEffectsBundle?, cfg: EffectConfig) {
        if (bundle == null) return
        val enabled = !cfg.bypassOriginal
        try { bundle.dp?.enabled = enabled } catch (_: Exception) {}
        try { bundle.eq?.enabled = enabled } catch (_: Exception) {}
        try { bundle.bass?.enabled = enabled } catch (_: Exception) {}
        if (!enabled) return
        val subGain = if (cfg.bassEnabled || cfg.superBassXEnabled) {
            (cfg.bassAmount * 4.5f) + (if (cfg.superBassXEnabled) cfg.superBassXAmount * 2.8f else 0f)
        } else 0f
        val punchGain = if (cfg.bassEnabled) cfg.punchBassAmount * 3.8f else 0f
        val mudCut = if (cfg.carizerEnabled || cfg.autoMasteringEnabled) -2.0f else -0.4f
        val midBoost = if (cfg.vocalInstEnabled) cfg.midPresenceAmount * 3.2f else 0.5f
        val vocalBoost = if (cfg.vocalInstEnabled) cfg.vocalFocusAmount * 4.0f else 0.8f
        val instBoost = if (cfg.vocalInstEnabled) cfg.instClarityAmount * 3.6f else 0.8f
        val baseGains = floatArrayOf(
            subGain, subGain * 0.85f, punchGain, mudCut, 0.3f,
            midBoost, vocalBoost, instBoost, instBoost * 0.85f, instBoost * 0.80f
        )
        val finalGains = FloatArray(10) { idx ->
            val manualEq = if (cfg.graphicEqEnabled) cfg.eqBandsDb.getOrElse(idx) { 0f } else 0f
            (baseGains[idx] + manualEq).coerceIn(-9f, 9f)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                bundle.dp?.let { dp ->
                    for (bandIdx in bandFrequencies.indices) {
                        dp.setPreEqBandAllChannelsTo(
                            bandIdx, DynamicsProcessing.EqBand(true, bandFrequencies[bandIdx], finalGains[bandIdx])
                        )
                    }
                    dp.setLimiterAllChannelsTo(
                        DynamicsProcessing.Limiter(true, true, 0, 1.5f, 80.0f, 6.0f, -2.0f, 0.0f)
                    )
                }
            } catch (_: Exception) {}
        }
        try {
            bundle.eq?.let { eq ->
                val range = eq.bandLevelRange
                val minLvl = range[0].toInt()
                val maxLvl = range[1].toInt()
                val numBands = eq.numberOfBands.toInt()
                for (b in 0 until numBands) {
                    val hz = eq.getCenterFreq(b.toShort()) / 1000f
                    val gainDb = when {
                        hz < 50f -> finalGains[0]
                        hz < 100f -> finalGains[1]
                        hz < 200f -> finalGains[2]
                        hz < 400f -> finalGains[3]
                        hz < 800f -> finalGains[4]
                        hz < 1600f -> finalGains[5]
                        hz < 3200f -> finalGains[6]
                        hz < 6400f -> finalGains[7]
                        hz < 12000f -> finalGains[8]
                        else -> finalGains[9]
                    }
                    eq.setBandLevel(b.toShort(), (gainDb * 100f).toInt().coerceIn(minLvl, maxLvl).toShort())
                }
            }
        } catch (_: Exception) {}
        try {
            bundle.bass?.let { bass ->
                if (bass.strengthSupported) {
                    val str = if (cfg.bassEnabled || cfg.superBassXEnabled) {
                        ((cfg.bassAmount * 500f) + (if (cfg.superBassXEnabled) cfg.superBassXAmount * 280f else 0f))
                            .toInt().coerceIn(0, 780)
                    } else 0
                    bass.setStrength(str.toShort())
                }
            }
        } catch (_: Exception) {}
    }
}