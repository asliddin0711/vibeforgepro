package uz.devprof.vibeforgepro.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.devprof.vibeforgepro.model.AudioTrackItem
import uz.devprof.vibeforgepro.system.LiveDspPlayerEngine
import uz.devprof.vibeforgepro.system.RepeatMode as PlayerRepeatMode
import uz.devprof.vibeforgepro.viewmodel.StudioViewModel

@Composable
fun PulsarPlayerScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val allTracks by viewModel.libraryTracks.collectAsState()
    val favoriteUris by viewModel.favoriteUris.collectAsState()
    val config by viewModel.effectConfig.collectAsState()
    val presets by viewModel.presets.collectAsState()

    val currentTrack by LiveDspPlayerEngine.currentTrack.collectAsState()
    val isPlaying by LiveDspPlayerEngine.isPlaying.collectAsState()
    val posMs by LiveDspPlayerEngine.positionMs.collectAsState()
    val durMs by LiveDspPlayerEngine.durationMs.collectAsState()
    val isShuffle by LiveDspPlayerEngine.isShuffleEnabled.collectAsState()
    val repeatMode by LiveDspPlayerEngine.repeatMode.collectAsState()
    val spectrumBars by LiveDspPlayerEngine.spectrumBars.collectAsState()

    // 0 = Treklar, 1 = Papkalar, 2 = ❤️ Saralanganlar, 3 = 🎛 Jonli DSP + 10-Band EQ
    var subTab by remember { mutableIntStateOf(0) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    // Barmoq bilan surib o'tkazish (Scrubbing) holati
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "vinyl")
    val vinylAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(14000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "rot"
    )

    val foldersMap = remember(allTracks) { allTracks.groupBy { it.folderName }.toSortedMap() }
    val likedTracks = remember(allTracks, favoriteUris) {
        allTracks.filter { it.uri.toString() in favoriteUris }
    }
    val displayedTracks = remember(allTracks, selectedFolder, searchQuery) {
        allTracks.filter { tr ->
            (selectedFolder == null || tr.folderName == selectedFolder) &&
                    (searchQuery.isBlank() || tr.name.contains(searchQuery, true) || tr.artist.contains(searchQuery, true))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Now Playing + Surib o'tkazuvchi Seekbar + -10s/+10s + Shuffle All + Like
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioCardDark,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.size(68.dp).rotate(if (isPlaying) vinylAngle else 0f).clip(CircleShape)
                                .background(Brush.radialGradient(listOf(NeonPurple.copy(alpha = 0.45f), StudioBgDark))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Album, null, tint = NeonCyan, modifier = Modifier.size(36.dp))
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack?.name ?: "Qo'shiq tanlang",
                                color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack?.artist ?: "Pulsar+ 64-Bit Real-Time DSP",
                                color = NeonCyan, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth().height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                                spectrumBars.forEach { lvl ->
                                    Box(
                                        modifier = Modifier.weight(1f).height((lvl * 22f).dp).clip(RoundedCornerShape(2.dp))
                                            .background(Brush.verticalGradient(listOf(NeonCyan, NeonPurple)))
                                    )
                                }
                            }
                        }

                        // Joriy qo'shiq uchun ❤️ Like tugmasi
                        val curLiked = currentTrack?.uri?.toString() in favoriteUris
                        IconButton(
                            onClick = { currentTrack?.let { viewModel.toggleFavoriteTrack(it) } },
                            enabled = currentTrack != null
                        ) {
                            Icon(
                                imageVector = if (curLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (curLiked) Color(0xFFFF4081) else TextSecondary
                            )
                        }
                    }

                    // Surib o'tkazuvchi Seekbar (Scrubbing)
                    val safeDur = durMs.coerceAtLeast(1L).toFloat()
                    val activeSliderPos = if (isScrubbing) scrubPositionMs else posMs.toFloat().coerceIn(0f, safeDur)
                    Slider(
                        value = activeSliderPos,
                        onValueChange = {
                            isScrubbing = true
                            scrubPositionMs = it
                        },
                        onValueChangeFinished = {
                            LiveDspPlayerEngine.seekTo(scrubPositionMs.toLong())
                            isScrubbing = false
                        },
                        valueRange = 0f..safeDur,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan, inactiveTrackColor = StudioCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTimeMs(activeSliderPos.toLong()), color = if (isScrubbing) NeonAmber else TextSecondary, fontSize = 11.sp)
                        Text(formatTimeMs(durMs), color = TextSecondary, fontSize = 11.sp)
                    }
// Tugmalar: Shuffle | -10s | Prev | Play/Pause | Next | +10s | Repeat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { LiveDspPlayerEngine.toggleShuffle() }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (isShuffle) NeonGreen else TextSecondary)
                        }
                        IconButton(onClick = { LiveDspPlayerEngine.skipBy(-10_000L) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Replay10, "-10s", tint = TextPrimary)
                        }
                        IconButton(onClick = { LiveDspPlayerEngine.playPrevious() }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.SkipPrevious, "Oldingi", tint = TextPrimary, modifier = Modifier.size(28.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = NeonCyan,
                            modifier = Modifier.size(50.dp).clickable {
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
                                    contentDescription = "Ijro", tint = Color.Black, modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        IconButton(onClick = { LiveDspPlayerEngine.playNext() }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.SkipNext, "Keyingi", tint = TextPrimary, modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = { LiveDspPlayerEngine.skipBy(10_000L) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Forward10, "+10s", tint = TextPrimary)
                        }
                        IconButton(onClick = { LiveDspPlayerEngine.cycleRepeatMode() }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (repeatMode == PlayerRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatMode != PlayerRepeatMode.OFF) NeonCyan else TextSecondary
                            )
                        }
                    }
                }
            }
        }
// 2. Tezkor Presetlar
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = config.copy(bitrateKbps = preset.config.bitrateKbps) == preset.config,
                        onClick = { viewModel.applyPreset(preset) },
                        label = { Text(preset.title, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonPurple.copy(alpha = 0.35f),
                            selectedLabelColor = NeonCyan, containerColor = StudioCardDark, labelColor = TextPrimary
                        )
                    )
                }
            }
        }
// 3. 4 ta Tab: Treklar | Papkalar | ❤️ Saralanganlar | 🎛 Jonli DSP + EQ
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val tabs = listOf(
                    "🎵 Treklar (${allTracks.size})",
                    "📁 Papkalar (${foldersMap.size})",
                    "❤️ Saralangan (${likedTracks.size})",
                    "🎛 Jonli DSP & EQ"
                )
                items(tabs.size) { idx ->
                    FilterChip(
                        selected = subTab == idx,
                        onClick = {
                            subTab = idx
                            if (idx == 0) selectedFolder = null
                        },
                        label = { Text(tabs[idx], fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.25f),
                            selectedLabelColor = NeonCyan, containerColor = StudioCardDark, labelColor = TextSecondary
                        )
                    )
                }
            }
        }
        when (subTab) {
            0 -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Qidirish...", color = TextSecondary, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = StudioCardBorder, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { if (displayedTracks.isNotEmpty()) viewModel.playLibraryQueue(displayedTracks, 0, forceShuffle = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Shuffle All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { viewModel.reloadDeviceLibrary() }) {
                            Icon(Icons.Rounded.Refresh, "Yangilash", tint = NeonCyan)
                        }
                    }
                }
                items(displayedTracks.size, key = { displayedTracks[it].id }) { idx ->
                    val tr = displayedTracks[idx]
                    LibraryTrackRow(
                        track = tr,
                        isCurrent = currentTrack?.id == tr.id,
                        isLiked = tr.uri.toString() in favoriteUris,
                        onToggleLike = { viewModel.toggleFavoriteTrack(tr) },
                        onClick = { viewModel.playLibraryQueue(displayedTracks, idx) }
                    )
                }
            }
            1 -> {
                if (selectedFolder == null) {
                    items(foldersMap.keys.toList()) { folder ->
                        val count = foldersMap[folder]?.size ?: 0
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { selectedFolder = folder },
                            shape = RoundedCornerShape(12.dp), color = StudioCardDark, border = BorderStroke(1.dp, StudioCardBorder)
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = NeonAmber, modifier = Modifier.size(26.dp))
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = true, onClick = { selectedFolder = null }, label = { Text("← Papkalar ($selectedFolder)") })
                            Button(
                                onClick = {
                                    val ft = foldersMap[selectedFolder].orEmpty()
                                    if (ft.isNotEmpty()) viewModel.playLibraryQueue(ft, 0, forceShuffle = true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White)
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Shuffle All", fontSize = 11.sp)
                            }
                        }
                    }
                    val folderTracks = foldersMap[selectedFolder].orEmpty()
                    items(folderTracks.size, key = { folderTracks[it].id }) { idx ->
                        val tr = folderTracks[idx]
                        LibraryTrackRow(
                            track = tr,
                            isCurrent = currentTrack?.id == tr.id,
                            isLiked = tr.uri.toString() in favoriteUris,
                            onToggleLike = { viewModel.toggleFavoriteTrack(tr) },
                            onClick = { viewModel.playLibraryQueue(folderTracks, idx) }
                        )
                    }
                }
            }
// ❤️ Saralanganlar Tabi
            2 -> {
                if (likedTracks.isEmpty()) {
                    item {
                        Text(
                            text = "Hali saralangan qo'shiqlar yo'q. Qo'shiq yonidagi ❤️ belgisini bosing!",
                            color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    item {
                        Button(
                            onClick = { viewModel.playLibraryQueue(likedTracks, 0, forceShuffle = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4081), contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Shuffle, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saralanganlarni Aralashtirib Chalish (${likedTracks.size})", fontWeight = FontWeight.Bold)
                        }
                    }
                    items(likedTracks.size, key = { likedTracks[it].id }) { idx ->
                        val tr = likedTracks[idx]
                        LibraryTrackRow(
                            track = tr,
                            isCurrent = currentTrack?.id == tr.id,
                            isLiked = true,
                            onToggleLike = { viewModel.toggleFavoriteTrack(tr) },
                            onClick = { viewModel.playLibraryQueue(likedTracks, idx) }
                        )
                    }
                }
            }
// 🎛 Jonli DSP + 10-Band Grafik Ekvalayzer
            3 -> {
                item {
                    GraphicEq10Card(
                        enabled = config.graphicEqEnabled,
                        bandsDb = config.eqBandsDb,
                        onToggleEnabled = { v -> viewModel.updateEffects { it.copy(graphicEqEnabled = v) } },
                        onBandChange = { idx, db -> viewModel.updateEqBand(idx, db) },
                        onReset = { viewModel.resetEqBands() }
                    )
                }
                item {
                    AllDspEffectCardsList(viewModel = viewModel)
                }
            }
        }
    }
}
@Composable
private fun LibraryTrackRow(
    track: AudioTrackItem,
    isCurrent: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (isCurrent) NeonCyan.copy(alpha = 0.14f) else StudioCardDark,
        border = BorderStroke(1.dp, if (isCurrent) NeonCyan else StudioCardBorder)
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                contentDescription = null, tint = if (isCurrent) NeonCyan else TextSecondary, modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.name, color = if (isCurrent) NeonCyan else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.artist} • 📁 ${track.folderName}", color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(formatTimeMs(track.durationMs), color = TextSecondary, fontSize = 10.sp)
            IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) Color(0xFFFF4081) else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}