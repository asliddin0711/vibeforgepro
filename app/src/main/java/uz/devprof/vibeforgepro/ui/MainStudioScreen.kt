package uz.devprof.vibeforgepro.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.devprof.vibeforgepro.model.AudioTrackItem
import uz.devprof.vibeforgepro.model.TrackStatus
import uz.devprof.vibeforgepro.viewmodel.StudioViewModel

@Composable
fun AllDspEffectCardsList(viewModel: StudioViewModel) {
    val config by viewModel.effectConfig.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EffectControlCard(
            title = "AI Grafik Tahlili + Auto-Stereo (2/8 Kanal)",
            subtitle = "Qo'shiq spektrini tahlil qilish + Mono/8-ch ni toza Stereo ga o'tkazish",
            icon = Icons.Rounded.AutoGraph,
            checked = config.autoMasteringEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(autoMasteringEnabled = v) } },
            accentColor = NeonGreen
        )

        EffectControlCard(
            title = "Vokal Fokus (Toza & Yutilishsiz)",
            subtitle = "Xonanda ovozini oldinga chiqarish + Class-A Lampa iliqligi",
            icon = Icons.Rounded.Mic,
            checked = config.vocalInstEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(vocalInstEnabled = v) } },
            sliderValue = config.vocalFocusAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(vocalFocusAmount = v) } },
            accentColor = NeonCyan
        )

        EffectControlCard(
            title = "Vokal De-Esser ('S/Sh' Chiyillashini Yumshatish)",
            subtitle = "Pichirlash va keskin 'S/Sh' tovushlarini mayinlashtirish",
            icon = Icons.Rounded.RecordVoiceOver,
            checked = config.vocalInstEnabled && config.deEsserAmount > 0.05f,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(deEsserAmount = if (v) 0.65f else 0f) } },
            sliderValue = config.deEsserAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(deEsserAmount = v) } },
            accentColor = NeonAmber
        )

        EffectControlCard(
            title = "Mid Aniqligi (1.2 kHz Vokal & Cholg'u Tanasi)",
            subtitle = "O'rta chastotalar tiniqligini alohida boshqarish",
            icon = Icons.Rounded.SettingsInputComponent,
            checked = config.vocalInstEnabled && config.midPresenceAmount > 0.05f,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(midPresenceAmount = if (v) 0.60f else 0f) } },
            sliderValue = config.midPresenceAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(midPresenceAmount = v) } },
            accentColor = NeonCyan
        )

        EffectControlCard(
            title = "Cholg'ular Aniqligi (Doira, Rubob, Gitara)",
            subtitle = "Har bir cholg'u tor chertilishi va zarbasini ajratish",
            icon = Icons.Rounded.Piano,
            checked = config.vocalInstEnabled && config.instClarityAmount > 0.05f,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(instClarityAmount = if (v) 0.72f else 0f) } },
            sliderValue = config.instClarityAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(instClarityAmount = v) } },
            accentColor = NeonGreen
        )

        EffectControlCard(
            title = "Stereo Kenglik (True Stereo Width)",
            subtitle = "Chap va o'ng kanal kengligini alohida boshqarish",
            icon = Icons.Rounded.SpatialAudio,
            checked = config.vocalInstEnabled && config.stereoWidthAmount > 0.05f,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(stereoWidthAmount = if (v) 0.68f else 0.35f) } },
            sliderValue = config.stereoWidthAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(stereoWidthAmount = v) } },
            accentColor = NeonPurple
        )

        EffectControlCard(
            title = "Zarba va Analog Lampa Iliqligi",
            subtitle = "1-versiya oltin tranzient zarba + studiya tape iliqligi",
            icon = Icons.Rounded.Bolt,
            checked = config.transientAnalogEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(transientAnalogEnabled = v) } },
            sliderValue = config.transientAnalogAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(transientAnalogAmount = v) } },
            accentColor = NeonAmber
        )

        EffectControlCard(
            title = "Smart Sub-Bass X (Sabvufer)",
            subtitle = "34Hz himoya + MaxxBass chuqur g'irillashsiz bass",
            icon = Icons.Rounded.Speaker,
            checked = config.superBassXEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(superBassXEnabled = v) } },
            sliderValue = config.superBassXAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(superBassXAmount = v) } },
            accentColor = NeonPurple
        )

        EffectControlCard(
            title = "Sub-Bass Boost (55 Hz Chuqur Bass)",
            subtitle = "Chuqur pastki chastota kuchi",
            icon = Icons.Rounded.Equalizer,
            checked = config.bassEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(bassEnabled = v) } },
            sliderValue = config.bassAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(bassAmount = v) } },
            accentColor = NeonCyan
        )

        EffectControlCard(
            title = "Punch Bass (95 Hz Ko'krakka Uruvchi Zarba)",
            subtitle = "Baraban va bass zarbasini alohida kuchaytirish",
            icon = Icons.Rounded.GraphicEq,
            checked = config.bassEnabled && config.punchBassAmount > 0.05f,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(punchBassAmount = if (v) 0.55f else 0f) } },
            sliderValue = config.punchBassAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(punchBassAmount = v) } },
            accentColor = NeonGreen
        )
        EffectControlCard(
            title = "Carizer (Carrozzeria DSP)",
            subtitle = "Mashina saloni uchun tiniq Mid + keng Stereo",
            icon = Icons.Rounded.DirectionsCar,
            checked = config.carizerEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(carizerEnabled = v) } },
            sliderValue = config.carizerAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(carizerAmount = v) } },
            accentColor = NeonPurple
        )
        EffectControlCard(
            title = "3D Jonli Sahna (Live Stage)",
            subtitle = "Keng Haas + Mid/Side sahna chuqurligi",
            icon = Icons.Rounded.SpatialAudio,
            checked = config.stage3dEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(stage3dEnabled = v) } },
            sliderValue = config.stage3dAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(stage3dAmount = v) } },
            accentColor = NeonGreen
        )
        EffectControlCard(
            title = "Konsert Zali (Concert Hall)",
            subtitle = "Katta zal jonli akustik aks-sadosi",
            icon = Icons.Rounded.Stadium,
            checked = config.concertEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(concertEnabled = v) } },
            sliderValue = config.concertAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(concertAmount = v) } },
            accentColor = NeonAmber
        )
        EffectControlCard(
            title = "Studiya Exo (Ping-Pong Aks-sado)",
            subtitle = "Vokalga xalaqit bermaydigan mayin stereo aks-sado",
            icon = Icons.Rounded.Repeat,
            checked = config.echoEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(echoEnabled = v) } },
            sliderValue = config.echoAmount,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(echoAmount = v) } },
            accentColor = NeonGreen
        )
        EffectControlCard(
            title = "8D Audio — Aylanish Chuqurligi (360° Radius)",
            subtitle = "Bosh atrofida havoda uzilmay suzish aniqligi",
            icon = Icons.Rounded.SurroundSound,
            checked = config.audio8dEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(audio8dEnabled = v) } },
            sliderValue = config.audio8dDepth,
            onSliderChange = { v -> viewModel.updateEffects { it.copy(audio8dDepth = v) } },
            accentColor = NeonCyan
        )
        if (config.audio8dEnabled) {
            EffectControlCard(
                title = "8D Audio — Aylanish Tezligi",
                subtitle = "Sekin suzishdan tez aylanishgacha",
                icon = Icons.Rounded.Speed,
                checked = true,
                onCheckedChange = { },
                sliderValue = config.audio8dSpeed,
                onSliderChange = { v -> viewModel.updateEffects { it.copy(audio8dSpeed = v) } },
                accentColor = NeonPurple
            )
        }
        EffectControlCard(
            title = "True-Peak Limiter + LUFS Balans",
            subtitle = "Xirillashsiz va bo'g'ilishsiz studiya balandligi",
            icon = Icons.Rounded.Headphones,
            checked = config.lufsNormEnabled,
            onCheckedChange = { v -> viewModel.updateEffects { it.copy(lufsNormEnabled = v) } },
            accentColor = NeonGreen
        )
    }
}
@Composable
fun MainStudioScreen(viewModel: StudioViewModel) {
    val tracks by viewModel.tracks.collectAsState()
    val config by viewModel.effectConfig.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val outputDevice by viewModel.outputDevice.collectAsState()
    val previewId by viewModel.previewTrackId.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isConverting by viewModel.isConverting.collectAsState()
    val fallbackTree by viewModel.fallbackTreeUri.collectAsState()
    val isExternalAppsOn by viewModel.isExternalAppsEnabled.collectAsState()
    val externalAppsStatus by viewModel.externalAppsStatus.collectAsState()
    val installedApps by viewModel.installedAudioApps.collectAsState()
    var activeMainTab by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showAppsDialog by remember { mutableStateOf(false) }
    if (showSaveDialog) {
        SavePresetDialog(
            onDismiss = { showSaveDialog = false },
            onConfirmSave = { customName ->
                viewModel.saveNamedPreset(customName)
                showSaveDialog = false
            }
        )
    }
    if (showAppsDialog) {
        SelectAppsDialog(
            apps = installedApps,
            onToggleApp = { pkg, checked -> viewModel.toggleTargetApp(pkg, checked) },
            onDismiss = { showAppsDialog = false }
        )
    }
    val multiFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.addMultipleFiles(uris)
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        treeUri?.let { viewModel.addDirectoryTree(it) }
    }
    val outputFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        treeUri?.let {
            viewModel.setFallbackOutputFolder(it)
            viewModel.startBatchConversion()
        }
    }
    Scaffold(
        containerColor = StudioBgDark,
        topBar = {
            Column(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("VibeForge Pro", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = if (activeMainTab == 0) "64-Bit Golden Acoustic Studio" else "Pulsar+ Real-Time DSP Player",
                            color = NeonCyan, fontSize = 11.sp
                        )
                    }
                    FilterChip(
                        selected = !config.bypassOriginal,
                        onClick = { viewModel.updateEffects { it.copy(bypassOriginal = !it.bypassOriginal) } },
                        label = { Text(if (config.bypassOriginal) "ASL OVOZ" else "STUDIO AI", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                            selectedLabelColor = NeonCyan, labelColor = TextSecondary
                        )
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.toggleExternalAppsMode(!isExternalAppsOn) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isExternalAppsOn) NeonCyan.copy(alpha = 0.16f) else StudioCardDark,
                    border = BorderStroke(1.dp, if (isExternalAppsOn) NeonCyan else StudioCardBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(
                                if (isExternalAppsOn) Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.18f), NeonPurple.copy(alpha = 0.18f)))
                                else Brush.horizontalGradient(listOf(StudioCardDark, StudioCardDark))
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Public, null, tint = if (isExternalAppsOn) NeonCyan else TextSecondary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Tashqi Ilovalarga Ulash", color = if (isExternalAppsOn) TextPrimary else TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(externalAppsStatus, color = if (isExternalAppsOn) NeonGreen else TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        IconButton(onClick = { viewModel.refreshInstalledAudioApps(); showAppsDialog = true }) {
                            Icon(Icons.Rounded.Apps, "Ilovalarni belgilash", tint = NeonAmber)
                        }
                        Switch(
                            checked = isExternalAppsOn,
                            onCheckedChange = { viewModel.toggleExternalAppsMode(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = NeonCyan, uncheckedThumbColor = TextSecondary, uncheckedTrackColor = StudioCardBorder)
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column {
                if (activeMainTab == 0) {
                    Surface(color = StudioCardDark, border = BorderStroke(1.dp, StudioCardBorder)) {
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Button(
                                onClick = {
                                    val needsOut = tracks.any { it.parentTreeUri == null } && fallbackTree == null
                                    if (needsOut) outputFolderPicker.launch(null) else viewModel.startBatchConversion()
                                },
                                enabled = tracks.isNotEmpty() && !isConverting,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                if (isConverting) {
                                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("64-BIT KONVERTATSIYA...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Rounded.Bolt, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("SIFATLI MP3 (${config.bitrateKbps}K) QILISH (${tracks.size})", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                NavigationBar(containerColor = StudioCardDark, contentColor = TextPrimary) {
                    NavigationBarItem(
                        selected = activeMainTab == 0,
                        onClick = { activeMainTab = 0 },
                        icon = { Icon(Icons.Rounded.Tune, "Studio") },
                        label = { Text("Studio Konverter", fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = NeonCyan, selectedTextColor = NeonCyan, indicatorColor = NeonCyan.copy(alpha = 0.16f), unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary)
                    )
                    NavigationBarItem(
                        selected = activeMainTab == 1,
                        onClick = { activeMainTab = 1 },
                        icon = { Icon(Icons.Rounded.Headphones, "Pleyer") },
                        label = { Text("Jonli Pleyer (Pulsar+)", fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = NeonPurple, selectedTextColor = NeonPurple, indicatorColor = NeonPurple.copy(alpha = 0.16f), unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary)
                    )
                }
            }
        }
    ) { innerPadding ->
        if (activeMainTab == 1) {
            PulsarPlayerScreen(viewModel = viewModel, modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { HardwareStatusBanner(telemetry, outputDevice.label) }
                item {
                    val bitrates = listOf(128, 192, 256, 320)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("MP3 BITRATE:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        bitrates.forEach { br ->
                            val selected = config.bitrateKbps == br
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateEffects { it.copy(bitrateKbps = br) } },
                                label = { Text("${br}k", fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonCyan.copy(alpha = 0.25f), selectedLabelColor = NeonCyan, containerColor = StudioCardDark, labelColor = TextSecondary),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TAYYOR REJIMLAR (${presets.size} TA)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showSaveDialog = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Icon(Icons.Rounded.BookmarkAdd, null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("NOM BERIB SAQLASH", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(presets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = config.copy(bitrateKbps = preset.config.bitrateKbps) == preset.config,
                                    onClick = { viewModel.applyPreset(preset) },
                                    label = { Text(preset.title, fontSize = 12.sp) },
                                    trailingIcon = if (preset.isUserCustom) {
                                        { Icon(Icons.Rounded.Close, "O'chirish", modifier = Modifier.size(15.dp).clickable { viewModel.deleteUserPreset(preset.id) }) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonPurple.copy(alpha = 0.35f), selectedLabelColor = NeonCyan, containerColor = StudioCardDark, labelColor = TextPrimary)
                                )
                            }
                        }
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { multiFilePicker.launch(arrayOf("audio/*")) }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, NeonCyan), modifier = Modifier.weight(1f).height(46.dp)) {
                            Icon(Icons.Rounded.LibraryMusic, null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Qo'shiqlar (+)", color = TextPrimary, fontSize = 13.sp)
                        }
                        OutlinedButton(onClick = { folderPicker.launch(null) }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, NeonPurple), modifier = Modifier.weight(1f).height(46.dp)) {
                            Icon(Icons.Rounded.CreateNewFolder, null, tint = NeonPurple)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Papka (_sifat)", color = TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
                item {
                    GraphicEq10Card(
                        enabled = config.graphicEqEnabled,
                        bandsDb = config.eqBandsDb,
                        onToggleEnabled = { v -> viewModel.updateEffects { it.copy(graphicEqEnabled = v) } },
                        onBandChange = { idx, db -> viewModel.updateEqBand(idx, db) },
                        onReset = { viewModel.resetEqBands() }
                    )
                }
                item { AllDspEffectCardsList(viewModel = viewModel) }
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("TANLANGAN QO'SHIQLAR (${tracks.size})", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        if (tracks.isNotEmpty() && !isConverting) {
                            Text("Tozalash", color = Color(0xFFFF5252), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { viewModel.clearAllTracks() }.padding(4.dp))
                        }
                    }
                }
                if (isScanning) {
                    item { LinearProgressIndicator(color = NeonCyan, modifier = Modifier.fillMaxWidth()) }
                }
                items(items = tracks, key = { it.id }) { track ->
                    TrackListRow(
                        track = track,
                        bitrateKbps = config.bitrateKbps,
                        isPlaying = previewId == track.id,
                        onTogglePlay = { viewModel.togglePreview(track) },
                        onRemove = { viewModel.removeTrack(track.id) },
                        canRemove = !isConverting
                    )
                }
            }
        }
    }
}
@Composable
private fun TrackListRow(
    track: AudioTrackItem,
    bitrateKbps: Int,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onRemove: () -> Unit,
    canRemove: Boolean
) {
    val sizeMb = track.sizeBytes / (1024f * 1024f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = StudioCardDark,
        border = BorderStroke(1.dp, if (isPlaying) NeonCyan else StudioCardBorder)
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(38.dp)) {
                Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, "Tinglash", tint = if (isPlaying) NeonAmber else NeonCyan)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(track.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.extension} → MP3 (${bitrateKbps}kbps) • ${"%.1f".format(sizeMb)} MB • 📁 ${track.folderName}_sifat", color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            when (track.status) {
                TrackStatus.PROCESSING -> CircularProgressIndicator(color = NeonCyan, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                TrackStatus.COMPLETED -> Icon(Icons.Rounded.CheckCircle, "Tayyor", tint = NeonGreen, modifier = Modifier.size(22.dp))
                else -> if (canRemove) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "O'chirish", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}