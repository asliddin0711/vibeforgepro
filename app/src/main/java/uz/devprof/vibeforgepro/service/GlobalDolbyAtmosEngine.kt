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
        32f, 64f, 125f, 250f, 500f, 1000f, 2200f, 4500f, 8500f, 14500f
    )

    // Telefondagi BARCHA foydalanuvchi ko'radigan ilovalarni (YouTube, Telegram, Chrome, Pleyerlar) o'qish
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

            result.add(
                TargetAudioApp(
                    packageName = pkg,
                    appName = label,
                    isSelected = checked
                )
            )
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
            .edit()
            .putStringSet("selected_target_apps", updated)
            .apply()

        if (!selected) {
            val toRemove = activeSessions.filterValues { it.packageName == packageName }.keys
            toRemove.forEach { detachFromSession(it) }
        }
        updateStatusText(lastConfig.bypassOriginal)
    }

    fun enableGlobalDolby(context: Context, cfg: EffectConfig? = null): Boolean {
        val appCtx = context.applicationContext
        val activeCfg = cfg ?: PresetStorageManager(appCtx).loadLastConfig()
        lastConfig = activeCfg

        if (_selectedPackages.value.isEmpty()) {
            loadInstalledAudioApps(appCtx)
        }

        // 1. YouTube / Chrome kabi Global Mix (Session 0) ilovalariga ulanish
        attachToSession(0, "global_mix")

        // 2. Telegram / Spotify / Pleyerlar uchun alohida sessiya tutuvchi
        registerSessionInterceptor(appCtx)

        applyConfigToAllSessions(activeCfg)

        _isGlobalDolbyEnabled.value = true
        updateStatusText(activeCfg.bypassOriginal)

        appCtx.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("global_dolby_active", true)
            .apply()

        return true
    }

    fun disableGlobalDolby(context: Context) {
        val appCtx = context.applicationContext
        unregisterSessionInterceptor(appCtx)
        releaseAllSessions()

        _isGlobalDolbyEnabled.value = false
        _statusMessage.value = "O'chiq • Ilovalarni belgilab yoqing"

        appCtx.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("global_dolby_active", false)
            .apply()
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
        sessionReceiver?.let {
            try { appCtx.unregisterReceiver(it) } catch (_: Exception) {}
        }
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
                dp = DynamicsProcessing(Int.MAX_VALUE, sessionId, builder.build()).apply {
                    enabled = true
                }
            } catch (_: Exception) {
                dp = null
            }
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
        val hasGlobal0 = activeSessions.containsKey(0)
        val selectedCount = _selectedPackages.value.size
        _statusMessage.value = when {
            activeExternal > 0 -> "FAOL • $activeExternal ta ilova sessiyasi ulangan"
            hasGlobal0 -> "FAOL • $selectedCount ta belgilangan ilova + Tizim"
            else -> "TAYYOR ($selectedCount ta ilova) • Ilovani oching"
        }
    }
    private fun applyConfigToAllSessions(cfg: EffectConfig) {
        activeSessions.values.forEach { bundle ->
            applyConfigToSession(bundle, cfg)
        }
    }
    private fun applyConfigToSession(bundle: SessionEffectsBundle?, cfg: EffectConfig) {
        if (bundle == null) return
        val enabled = !cfg.bypassOriginal
        try { bundle.dp?.enabled = enabled } catch (_: Exception) {}
        try { bundle.eq?.enabled = enabled } catch (_: Exception) {}
        try { bundle.bass?.enabled = enabled } catch (_: Exception) {}
        if (!enabled) return
        val subGain = if (cfg.bassEnabled || cfg.superBassXEnabled) {
            (cfg.bassAmount * 5.0f) + (if (cfg.superBassXEnabled) cfg.superBassXAmount * 3.0f else 0f)
        } else 0f
        val punchGain = if (cfg.bassEnabled) cfg.punchBassAmount * 4.0f else 0f
        val mudCut = if (cfg.carizerEnabled || cfg.autoMasteringEnabled) -2.2f else -0.5f
        val midBoost = if (cfg.vocalInstEnabled) cfg.midPresenceAmount * 3.4f else 0.5f
        val vocalBoost = if (cfg.vocalInstEnabled) cfg.vocalFocusAmount * 4.2f else 0.8f
        val instBoost = if (cfg.vocalInstEnabled) cfg.instClarityAmount * 3.8f else 0.8f
        val airBoost = if (cfg.aiRestoreEnabled) cfg.aiRestoreAmount * 4.0f else 0.8f
        val bandGainsDb = floatArrayOf(
            subGain,
            subGain * 0.85f,
            punchGain,
            mudCut,
            0.3f,
            midBoost,
            vocalBoost,
            instBoost,
            airBoost * 0.85f,
            airBoost
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                bundle.dp?.let { dp ->
                    for (bandIdx in bandFrequencies.indices) {
                        val eqBand = DynamicsProcessing.EqBand(
                            true,
                            bandFrequencies[bandIdx],
                            bandGainsDb[bandIdx].coerceIn(-8f, 9f)
                        )
                        dp.setPreEqBandAllChannelsTo(bandIdx, eqBand)
                    }
                    val limiter = DynamicsProcessing.Limiter(
                        true, true, 0, 1.5f, 80.0f, 6.0f, -2.0f, 0.0f
                    )
                    dp.setLimiterAllChannelsTo(limiter)
                }
            } catch (_: Exception) {
            }
        }
        try {
            bundle.eq?.let { eq ->
                val numBands = eq.numberOfBands.toInt()
                val minLvl = eq.bandLevelRange[0].toInt()
                val maxLvl = eq.bandLevelRange[1].toInt()
                for (b in 0 until numBands) {
                    val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                    val gainDb = when {
                        centerHz < 90f -> subGain
                        centerHz < 180f -> punchGain
                        centerHz < 450f -> mudCut
                        centerHz < 1500f -> midBoost
                        centerHz < 4500f -> vocalBoost
                        else -> airBoost
                    }
                    val milliBel = (gainDb * 100f).toInt().coerceIn(minLvl, maxLvl)
                    eq.setBandLevel(b.toShort(), milliBel.toShort())
                }
            }
        } catch (_: Exception) {
        }
        try {
            bundle.bass?.let { bass ->
                if (bass.strengthSupported) {
                    val bassStrength = if (cfg.bassEnabled || cfg.superBassXEnabled) {
                        ((cfg.bassAmount * 520f) + (if (cfg.superBassXEnabled) cfg.superBassXAmount * 300f else 0f))
                            .toInt().coerceIn(0, 820)
                    } else 0
                    bass.setStrength(bassStrength.toShort())
                }
            }
        } catch (_: Exception) {
        }
    }
}