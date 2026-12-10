package uz.devprof.vibeforgepro.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.service.quicksettings.TileService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.devprof.vibeforgepro.bridge.NativeAudioBridge
import uz.devprof.vibeforgepro.model.AudioTrackItem
import uz.devprof.vibeforgepro.model.EffectConfig
import uz.devprof.vibeforgepro.model.HardwareTelemetry
import uz.devprof.vibeforgepro.service.AudioConvertService
import uz.devprof.vibeforgepro.service.GlobalDolbyAtmosEngine
import uz.devprof.vibeforgepro.service.GlobalDolbyForegroundService
import uz.devprof.vibeforgepro.service.TargetAudioApp
import uz.devprof.vibeforgepro.service.VibeForgeQuickTileService
import uz.devprof.vibeforgepro.system.AudioPreset
import uz.devprof.vibeforgepro.system.BluetoothAudioRouter
import uz.devprof.vibeforgepro.system.FavoritesStorageManager
import uz.devprof.vibeforgepro.system.HardwareMonitor
import uz.devprof.vibeforgepro.system.LiveDspPlayerEngine
import uz.devprof.vibeforgepro.system.MediaStoreScanner
import uz.devprof.vibeforgepro.system.PresetStorageManager
import uz.devprof.vibeforgepro.system.SafStorageManager

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val safManager = SafStorageManager(appContext)
    private val hwMonitor = HardwareMonitor(appContext)
    private val presetStorage = PresetStorageManager(appContext)
    private val favStorage = FavoritesStorageManager(appContext)

    private val _tracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val tracks = _tracks.asStateFlow()

    private val _effectConfig = MutableStateFlow(presetStorage.loadLastConfig())
    val effectConfig = _effectConfig.asStateFlow()

    private val _presets = MutableStateFlow<List<AudioPreset>>(emptyList())
    val presets = _presets.asStateFlow()

    private val _telemetry = MutableStateFlow(HardwareTelemetry())
    val telemetry = _telemetry.asStateFlow()

    private val _fallbackTreeUri = MutableStateFlow<Uri?>(null)
    val fallbackTreeUri = _fallbackTreeUri.asStateFlow()

    private val _previewTrackId = MutableStateFlow<String?>(null)
    val previewTrackId = _previewTrackId.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning = _isScanning.asStateFlow()

    val isConverting = AudioConvertService.isRunning
    val isExternalAppsEnabled = GlobalDolbyAtmosEngine.isGlobalDolbyEnabled
    val externalAppsStatus = GlobalDolbyAtmosEngine.statusMessage
    val outputDevice = BluetoothAudioRouter.currentDevice

    private val _installedAudioApps = MutableStateFlow<List<TargetAudioApp>>(emptyList())
    val installedAudioApps = _installedAudioApps.asStateFlow()

    private val _libraryTracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val libraryTracks = _libraryTracks.asStateFlow()

    private val _favoriteUris = MutableStateFlow(favStorage.loadFavoriteUris())
    val favoriteUris = _favoriteUris.asStateFlow()

    private val _currentCoverArt = MutableStateFlow<Bitmap?>(null)
    val currentCoverArt = _currentCoverArt.asStateFlow()

    init {
        NativeAudioBridge.nativeInit()
        NativeAudioBridge.syncLiveConfig(_effectConfig.value)
        BluetoothAudioRouter.startMonitoring(appContext)
        refreshPresets()
        refreshInstalledAudioApps()

        viewModelScope.launch {
            while (true) {
                _telemetry.value = hwMonitor.readAndSyncTelemetry()
                delay(2000L)
            }
        }

        viewModelScope.launch {
            AudioConvertService.progressFlow.collect { statusMap ->
                if (statusMap.isNotEmpty()) {
                    _tracks.update { list ->
                        list.map { item ->
                            val state = statusMap[item.id]
                            if (state != null) item.copy(status = state.first, progress = state.second) else item
                        }
                    }
                }
            }
        }
    }

    fun toggleFavoriteTrack(track: AudioTrackItem) {
        _favoriteUris.value = favStorage.toggleFavorite(track.uri.toString())
    }

    fun refreshInstalledAudioApps() {
        viewModelScope.launch {
            _installedAudioApps.value = GlobalDolbyAtmosEngine.loadInstalledAudioApps(appContext)
        }
    }

    fun toggleTargetApp(packageName: String, selected: Boolean) {
        GlobalDolbyAtmosEngine.toggleAppSelection(appContext, packageName, selected)
        _installedAudioApps.update { list ->
            list.map { if (it.packageName == packageName) it.copy(isSelected = selected) else it }
        }
    }

    fun toggleExternalAppsMode(enable: Boolean) {
        if (enable) {
            GlobalDolbyAtmosEngine.enableGlobalDolby(appContext, _effectConfig.value)
            GlobalDolbyForegroundService.startService(appContext)
        } else {
            GlobalDolbyAtmosEngine.disableGlobalDolby(appContext)
            GlobalDolbyForegroundService.stopService(appContext)
        }
        try {
            TileService.requestListeningState(
                appContext, ComponentName(appContext, VibeForgeQuickTileService::class.java)
            )
        } catch (_: Exception) {}
    }

    fun reloadDeviceLibrary() {
        viewModelScope.launch {
            _libraryTracks.value = MediaStoreScanner(appContext).scanDeviceMusic()
        }
    }

    fun playLibraryQueue(tracks: List<AudioTrackItem>, index: Int, forceShuffle: Boolean? = null) {
        _previewTrackId.value = null
        NativeAudioBridge.syncLiveConfig(_effectConfig.value)
        LiveDspPlayerEngine.playQueue(appContext, tracks, index, forceShuffle)
    }

    private fun refreshPresets() {
        _presets.value = presetStorage.getUserCustomPresets() + presetStorage.getBuiltInPresets()
    }

    fun applyPreset(preset: AudioPreset) {
        val updated = preset.config.copy(bitrateKbps = _effectConfig.value.bitrateKbps)
        _effectConfig.value = updated
        presetStorage.saveLastConfig(updated)
        NativeAudioBridge.syncLiveConfig(updated)
        GlobalDolbyAtmosEngine.updateFromConfig(updated)
    }

    fun saveNamedPreset(name: String) {
        presetStorage.addUserCustomPreset(name, _effectConfig.value)
        presetStorage.saveLastConfig(_effectConfig.value)
        refreshPresets()
    }

    fun deleteUserPreset(id: String) {
        presetStorage.deleteUserCustomPreset(id)
        refreshPresets()
    }

    fun updateEqBand(bandIndex: Int, gainDb: Float) {
        updateEffects { cfg ->
            val updatedBands = cfg.eqBandsDb.toMutableList()
            if (bandIndex in updatedBands.indices) updatedBands[bandIndex] = gainDb
            cfg.copy(graphicEqEnabled = true, eqBandsDb = updatedBands)
        }
    }

    fun resetEqBands() {
        updateEffects { cfg -> cfg.copy(eqBandsDb = List(10) { 0f }) }
    }

    fun addMultipleFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanning.value = true
            _tracks.update { it + safManager.scanSingleUris(uris) }
            _isScanning.value = false
        }
    }

    fun addDirectoryTree(treeUri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            if (_fallbackTreeUri.value == null) _fallbackTreeUri.value = treeUri
            _tracks.update { it + safManager.scanDirectoryTree(treeUri) }
            _isScanning.value = false
        }
    }

    fun setFallbackOutputFolder(treeUri: Uri) {
        _fallbackTreeUri.value = treeUri
    }

    fun removeTrack(id: String) {
        if (_previewTrackId.value == id) stopPreview()
        _tracks.update { it.filterNot { item -> item.id == id } }
    }

    fun clearAllTracks() {
        stopPreview()
        _tracks.value = emptyList()
    }

    fun updateEffects(transform: (EffectConfig) -> EffectConfig) {
        val updated = transform(_effectConfig.value)
        _effectConfig.value = updated
        presetStorage.saveLastConfig(updated)
        NativeAudioBridge.syncLiveConfig(updated)
        GlobalDolbyAtmosEngine.updateFromConfig(updated)
    }

    fun togglePreview(track: AudioTrackItem) {
        if (_previewTrackId.value == track.id) {
            stopPreview()
            return
        }
        val currentQueue = _tracks.value
        val idx = currentQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        NativeAudioBridge.syncLiveConfig(_effectConfig.value)
        LiveDspPlayerEngine.playQueue(appContext, currentQueue, idx, forceShuffle = false)
        _previewTrackId.value = track.id
    }

    fun stopPreview() {
        LiveDspPlayerEngine.stop()
        _previewTrackId.value = null
    }

    fun startBatchConversion() {
        val currentList = _tracks.value
        if (currentList.isEmpty() || isConverting.value) return
        stopPreview()
        AudioConvertService.pendingQueue = currentList
        AudioConvertService.activeConfig = _effectConfig.value
        AudioConvertService.fallbackOutputTree = _fallbackTreeUri.value

        val intent = Intent(appContext, AudioConvertService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent)
        } else {
            appContext.startService(intent)
        }
    }

    override fun onCleared() {
        stopPreview()
        super.onCleared()
    }}