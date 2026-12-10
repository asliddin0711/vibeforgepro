package uz.devprof.vibeforgepro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.devprof.vibeforgepro.model.HardwareTelemetry
import uz.devprof.vibeforgepro.service.TargetAudioApp
import kotlin.math.roundToInt

@Composable
fun GraphicEq10Card(
    enabled: Boolean,
    bandsDb: List<Float>,
    onToggleEnabled: (Boolean) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onReset: () -> Unit
) {
    val labels = listOf("32Hz", "64Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = StudioCardDark,
        border = BorderStroke(1.dp, if (enabled) NeonCyan.copy(alpha = 0.6f) else StudioCardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = CheckboxDefaults.colors(
                            checkedColor = NeonCyan,
                            uncheckedColor = TextSecondary,
                            checkmarkColor = Color.Black
                        )
                    )
                    Text(
                        text = "10-Band Grafik Ekvalayzer (-9..+9 dB)",
                        color = if (enabled) TextPrimary else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onReset) {
                    Text("0 dB (Reset)", color = NeonAmber, fontSize = 11.sp)
                }
            }

            if (enabled) {
                labels.forEachIndexed { idx, freq ->
                    val valDb = bandsDb.getOrElse(idx) { 0f }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = freq,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.width(44.dp)
                        )
                        Slider(
                            value = valDb,
                            onValueChange = { onBandChange(idx, it) },
                            valueRange = -9f..9f,
                            colors = SliderDefaults.colors(
                                thumbColor = NeonCyan,
                                activeTrackColor = NeonCyan,
                                inactiveTrackColor = StudioCardBorder
                            ),
                            modifier = Modifier.weight(1f).height(28.dp)
                        )
                        Text(
                            text = "${if (valDb > 0f) "+" else ""}${"%.1f".format(valDb)}",
                            color = if (valDb > 0.1f) NeonGreen else if (valDb < -0.1f) NeonAmber else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(38.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SelectAppsDialog(
    apps: List<TargetAudioApp>,
    onToggleApp: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(apps, search) {
        if (search.isBlank()) apps
        else apps.filter {
            it.appName.contains(search, ignoreCase = true) ||
                    it.packageName.contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioCardDark,
        title = { Text("Ilovalarni belgilash", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Faqat belgilangan ilovalar shu parametrda ishlaydi:",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Ilova qidirish...", color = TextSecondary, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = StudioCardBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleApp(app.packageName, !app.isSelected) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = app.isSelected,
                                onCheckedChange = { onToggleApp(app.packageName, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = NeonCyan,
                                    uncheckedColor = TextSecondary,
                                    checkmarkColor = Color.Black
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    color = if (app.isSelected) TextPrimary else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
            ) { Text("Tayyor", fontWeight = FontWeight.Bold) }
        }
    )
}
@Composable
fun SavePresetDialog(onDismiss: () -> Unit, onConfirmSave: (String) -> Unit) {
    var presetName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioCardDark,
        title = { Text("Sozlamani saqlash", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                placeholder = { Text("Masalan: Gentra Bass + 8D", color = TextSecondary) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = StudioCardBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(presetName) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color.Black)
            ) { Text("Saqlash", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Bekor qilish", color = TextSecondary) }
        }
    )
}
@Composable
fun HardwareStatusBanner(telemetry: HardwareTelemetry, deviceLabel: String) {
    val thermalColor = when {
        telemetry.thermalStatus >= 4 -> Color(0xFFFF5252)
        telemetry.thermalStatus == 3 -> NeonAmber
        else -> NeonGreen
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = StudioCardDark,
        border = BorderStroke(1.dp, StudioCardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("64-BIT NEON • $deviceLabel", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    "RAM: ${telemetry.availableRamMb} MB / ${"%.1f".format(telemetry.totalRamGb)} GB",
                    color = TextSecondary, fontSize = 11.sp
                )
            }
            Text(
                "${telemetry.activeThreads}x Oqim",
                color = thermalColor, fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}
@Composable
fun EffectControlCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    sliderValue: Float? = null,
    onSliderChange: ((Float) -> Unit)? = null,
    accentColor: Color = NeonCyan
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = if (checked) StudioCardDark else StudioCardDark.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (checked) accentColor.copy(alpha = 0.65f) else StudioCardBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (checked) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = if (checked) accentColor else TextSecondary, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = if (checked) TextPrimary else TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, color = TextSecondary, fontSize = 10.sp)
                }
                if (checked && sliderValue != null) {
                    Text("${(sliderValue * 100).roundToInt()}%", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(checkedColor = accentColor, uncheckedColor = TextSecondary, checkmarkColor = Color.Black)
                )
            }
            AnimatedVisibility(visible = checked && sliderValue != null && onSliderChange != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                if (sliderValue != null && onSliderChange != null) {
                    Slider(
                        value = sliderValue,
                        onValueChange = onSliderChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor, inactiveTrackColor = StudioCardBorder),
                        modifier = Modifier.fillMaxWidth().height(32.dp)
                    )
                }
            }
        }
    }
}