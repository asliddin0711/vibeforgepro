package uz.devprof.vibeforgepro.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.devprof.vibeforgepro.model.AudioTrackItem
import uz.devprof.vibeforgepro.system.LiveDspPlayerEngine
import uz.devprof.vibeforgepro.viewmodel.StudioViewModel

@Composable
fun PulsarPlayerScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val allTracks by viewModel.libraryTracks.collectAsState()
    val coverArt by viewModel.currentCoverArt.collectAsState()
    val config by viewModel.effectConfig.collectAsState()
    val presets by viewModel.presets.collectAsState()

    val currentTrack by LiveDspPlayerEngine.currentTrack.collectAsState()
    val isPlaying by LiveDspPlayerEngine.isPlaying.collectAsState()
    val posMs by LiveDspPlayerEngine.positionMs.collectAsState()
    val durMs by LiveDspPlayerEngine.durationMs.collectAsState()
    val spectrumBars by LiveDspPlayerEngine.spectrumBars.collectAsState()

    var subTab by remember { mutableIntStateOf(0) } // 0 = Treklar, 1 = Papkalar, 2 = Barcha Jonli DSP
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val infiniteTransition = rememberInfiniteTransition(label = "vinyl")
    val vinylAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val foldersMap = remember(allTracks) {
        allTracks.groupBy { it.folderName }.toSortedMap()
    }

    val displayedTracks = remember(allTracks, selectedFolder, searchQuery) {
        allTracks.filter { tr ->
            val matchFolder = selectedFolder == null || tr.folderName == selectedFolder
            val matchSearch = searchQuery.isBlank() ||
                    tr.name.contains(searchQuery, ignoreCase = true) ||
                    tr.artist.contains(searchQuery, ignoreCase = true)
            matchFolder && matchSearch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Pulsar+ & Carrozzeria Now Playing Karta
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioCardDark,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .rotate(if (isPlaying) vinylAngle else 0f)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(NeonPurple.copy(alpha = 0.45f), StudioBgDark)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverArt != null) {
                                Image(
                                    bitmap = coverArt!!.asImageBitmap(),
                                    contentDescription = "Muqova",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack?.name ?: "Qo'shiq tanlang",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack?.artist ?: "Pulsar+ 64-Bit Real-Time DSP",
                                color = NeonCyan,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                spectrumBars.forEach { level ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height((level * 26f).dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(NeonCyan, NeonPurple)
                                                )
                                            )
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val safeDur = durMs.coerceAtLeast(1L)
                    Slider(
                        value = posMs.toFloat().coerceIn(0f, safeDur.toFloat()),
                        onValueChange = { LiveDspPlayerEngine.seekTo(it.toLong()) },
                        valueRange = 0f..safeDur.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = StudioCardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatTimeMs(posMs), color = TextSecondary, fontSize = 11.sp)
                        Text(formatTimeMs(durMs), color = TextSecondary, fontSize = 11.sp)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        IconButton(onClick = { LiveDspPlayerEngine.playPrevious() }) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Oldingi",
                                tint = TextPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = NeonCyan,
                            modifier = Modifier
                                .size(54.dp)
                                .clickable {
                                    if (currentTrack == null && allTracks.isNotEmpty()) {
                                        viewModel.playLibraryQueue(allTracks, 0)
                                    } else {
                                        LiveDspPlayerEngine.togglePlayPause()
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Ijro",
                                    tint = Color.Black,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        IconButton(onClick = { LiveDspPlayerEngine.playNext() }) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Keyingi",
                                tint = TextPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }
        }
// 2. Tezkor Presetlar Qatori (Jonli ta'sir qiladi)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = config.copy(bitrateKbps = preset.config.bitrateKbps) == preset.config,
                        onClick = { viewModel.applyPreset(preset) },
                        label = { Text(preset.title, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonPurple.copy(alpha = 0.35f),
                            selectedLabelColor = NeonCyan,
                            containerColor = StudioCardDark,
                            labelColor = TextPrimary
                        )
                    )
                }
            }
        }
// 3. Ichki Bo'limlar: Barcha Treklar | Papkalar | Barcha Jonli DSP Parametrlar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf("🎵 Treklar (${allTracks.size})", "📁 Papkalar (${foldersMap.size})", "🎛 Jonli DSP")
                tabs.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = subTab == idx,
                        onClick = {
                            subTab = idx
                            if (idx == 0) selectedFolder = null
                        },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.25f),
                            selectedLabelColor = NeonCyan,
                            containerColor = StudioCardDark,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        when (subTab) {
            0 -> {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Qo'shiq yoki ijrochi qidirish...", color = TextSecondary, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = StudioCardBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.reloadDeviceLibrary() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Yangilash", tint = NeonCyan)
                        }
                    }
                }
                items(displayedTracks.size, key = { displayedTracks[it].id }) { idx ->
                    val tr = displayedTracks[idx]
                    LibraryTrackRow(
                        track = tr,
                        isCurrent = currentTrack?.id == tr.id,
                        onClick = { viewModel.playLibraryQueue(displayedTracks, idx) }
                    )
                }
            }
            1 -> {
                if (selectedFolder == null) {
                    items(foldersMap.keys.toList()) { folder ->
                        val count = foldersMap[folder]?.size ?: 0
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFolder = folder },
                            shape = RoundedCornerShape(12.dp),
                            color = StudioCardDark,
                            border = BorderStroke(1.dp, StudioCardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text("$count ta qo'shiq", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                } else {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { selectedFolder = null },
                            label = { Text("← Barcha papkalarga qaytish ($selectedFolder)") }
                        )
                    }
                    val folderTracks = foldersMap[selectedFolder].orEmpty()
                    items(folderTracks.size, key = { folderTracks[it].id }) { idx ->
                        val tr = folderTracks[idx]
                        LibraryTrackRow(
                            track = tr,
                            isCurrent = currentTrack?.id == tr.id,
                            onClick = { viewModel.playLibraryQueue(folderTracks, idx) }
                        )
                    }
                }
            }
// TAB 2: Studio Konverterdagi BARCHA Parametrlar (Real-Vaqt Jonli DSP)
            2 -> {
                item {
                    EffectControlCard(
                        title = "AI Aqlli Musiqa Tahlili + Auto-Stereo",
                        subtitle = "Eski/xira/bassni avtomatik tanish + Mono→Stereo & 2 kanal balansi",
                        icon = Icons.Rounded.AutoGraph,
                        checked = config.autoMasteringEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(autoMasteringEnabled = v) } },
                        accentColor = NeonGreen
                    )
                }
                item {
                    EffectControlCard(
                        title = "Vokal Fokus (Xonanda Ovozi + Lampa)",
                        subtitle = "Vokalni oldinga chiqarish, De-Esser va Class-A Lampa iliqligi",
                        icon = Icons.Rounded.Mic,
                        checked = config.vocalInstEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(vocalInstEnabled = v) } },
                        sliderValue = config.vocalFocusAmount,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(vocalFocusAmount = v) } },
                        accentColor = NeonCyan
                    )
                }
                item {
                    EffectControlCard(
                        title = "Cholg'ular Aniqligi (Doira, Rubob, Gitara)",
                        subtitle = "Har bir cholg'u tor chertilishi va zarbasini ajratish",
                        icon = Icons.Rounded.Piano,
                        checked = config.vocalInstEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(vocalInstEnabled = v) } },
                        sliderValue = config.instClarityAmount,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(instClarityAmount = v) } },
                        accentColor = NeonGreen
                    )
                }
                item {
                    EffectControlCard(
                        title = "Hayotiy Akustika (Xona & Binaural Sahna)",
                        subtitle = "6-nuqtali tabiiy aks-sadolar + kalonka bosimini yo'qotish",
                        icon = Icons.Rounded.AutoAwesome,
                        checked = config.liveRealismEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(liveRealismEnabled = v) } },
                        sliderValue = config.liveRealismAmount,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(liveRealismAmount = v) } },
                        accentColor = NeonAmber
                    )
                }
                item {
                    EffectControlCard(
                        title = "Carrozzeria Time-Alignment (Mashina Markazi)",
                        subtitle = "Ovozni eshikdan old oyna markaziga olish (${"%.1f".format(config.carTimeAlignMs)} ms)",
                        icon = Icons.Rounded.DirectionsCar,
                        checked = config.carTimeAlignMs > 0.05f,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(carTimeAlignMs = if (v) 1.5f else 0f) } },
                        sliderValue = (config.carTimeAlignMs / 4.5f).coerceIn(0f, 1f),
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(carTimeAlignMs = v * 4.5f) } },
                        accentColor = NeonPurple
                    )
                }
                item {
                    EffectControlCard(
                        title = "3D Jonli Sahna (Live Stage)",
                        subtitle = "Mid/Side kengaytirish + Haas chuqurligi",
                        icon = Icons.Rounded.SpatialAudio,
                        checked = config.stage3dEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(stage3dEnabled = v) } },
                        sliderValue = config.stage3dAmount,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(stage3dAmount = v) } },
                        accentColor = NeonGreen
                    )
                }
                item {
                    EffectControlCard(
                        title = "Zarba va Analog Iliqlik",
                        subtitle = "Transient Shaper + Studiya Tape garmonikasi",
                        icon = Icons.Rounded.GraphicEq,
                        checked = config.transientAnalogEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(transientAnalogEnabled = v) } },
                        sliderValue = config.transientAnalogAmount,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(transientAnalogAmount = v) } },
                        accentColor = NeonAmber
                    )
                }
                item {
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
                }
                item {
                    EffectControlCard(
                        title = "Sub-Bass Boost (Linear Phase)",
                        subtitle = "Sub-Harmonic generator + Chuqur toza bass",
                        icon = Icons.Rounded.Equalizer,
                        checked = config.bassEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(bassEnabled = v) } },
                        sliderValue = config.bassAmount,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(bassAmount = v) } },
                        accentColor = NeonCyan
                    )
                }
                item {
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
                }
                item {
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
                }
                item {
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
                }
                item {
                    EffectControlCard(
                        title = "8D Havoda Suzuvchi 360°",
                        subtitle = "O'rtada uzilmaydigan organik Binaural 8D aylanish",
                        icon = Icons.Rounded.SurroundSound,
                        checked = config.audio8dEnabled,
                        onCheckedChange = { v -> viewModel.updateEffects { it.copy(audio8dEnabled = v) } },
                        sliderValue = config.audio8dSpeed,
                        onSliderChange = { v -> viewModel.updateEffects { it.copy(audio8dSpeed = v) } },
                        accentColor = NeonCyan
                    )
                }
                item {
                    EffectControlCard(
                        title = "4-Band Kompressor + LUFS Limiter",
                        subtitle = "Bass urganida vokal pasaymasligi va xirillashsiz balandlik",
                        icon = Icons.Rounded.Headphones,
                        checked = config.lufsNormEnabled,
                        onCheckedChange = { v ->
                            viewModel.updateEffects {
                                it.copy(lufsNormEnabled = v, multibandCompEnabled = v)
                            }
                        },
                        accentColor = NeonGreen
                    )
                }
            }
        }
    }
}
@Composable
private fun LibraryTrackRow(
    track: AudioTrackItem,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (isCurrent) NeonCyan.copy(alpha = 0.14f) else StudioCardDark,
        border = BorderStroke(1.dp, if (isCurrent) NeonCyan else StudioCardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = if (isCurrent) NeonCyan else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    color = if (isCurrent) NeonCyan else TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • 📁 ${track.folderName}",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatTimeMs(track.durationMs),
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}
private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}