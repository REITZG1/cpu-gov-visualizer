package com.reitzg1.cpugovviz

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun MainScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current

    var cpuInfo by remember { mutableStateOf<CpuInfo?>(null) }
    var history by remember { mutableStateOf<List<List<Float>>>(emptyList()) }
    var hasOverlayPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                Settings.canDrawOverlays(context) else true
        )
    }
    var overlayActive by remember { mutableStateOf(false) }
    var rootGranted by remember { mutableStateOf(true) }

    val overlayPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasOverlayPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            Settings.canDrawOverlays(context) else true
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            val info = CpuReader.readCpuInfo()
            cpuInfo = info
            val freqs = info.cores.map { it.freqMhz }
            history = (history + listOf(freqs)).takeLast(120)
            delay(500)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                "CPU Governor Visualizer",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Real-time per-core frequency monitoring",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val info = cpuInfo
        if (info != null) {
            item {
                GpuFpsBar(gpuFreq = info.gpuFreq, gpuLoad = info.gpuLoad, fps = info.fps)
            }

            item {
                FreqChart(
                    history = history,
                    coreCount = info.coreCount,
                    maxFreq = info.cores.maxOfOrNull { it.maxFreq } ?: 2_400_000
                )
            }

            item {
                Text(
                    "Cores (${info.cores.count { it.online }}/${info.coreCount} online)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(info.cores) { core ->
                CoreCard(core, onGovernorChange = { gov ->
                    CpuReader.setGovernor(core.index, gov)
                })
            }

            item {
                ControlPanel(
                    hasOverlayPermission = hasOverlayPermission,
                    overlayActive = overlayActive,
                    rootGranted = rootGranted,
                    onRequestOverlay = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        overlayPermLauncher.launch(intent)
                    },
                    onToggleOverlay = {
                        if (overlayActive) {
                            context.stopService(Intent(context, OverlayService::class.java))
                        } else {
                            context.startForegroundService(
                                Intent(context, OverlayService::class.java)
                            )
                        }
                        overlayActive = !overlayActive
                    }
                )
            }
        } else {
            item {
                Box(
                    Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun CoreCard(core: CoreState, onGovernorChange: (String) -> Unit) {
    val bgColor by animateColorAsState(
        targetValue = if (core.online)
            MaterialTheme.colorScheme.surface
        else
            MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
        label = "bg"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "CPU${core.index}",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (core.online) {
                    Text(
                        "${core.freqMhz.round()} MHz  |  ${core.usagePercent.round()}%",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        "OFFLINE",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }

            if (core.online) {
                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Governor: ",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GovDropdown(core.governor, core.availableGovernors, onGovernorChange)
                }

                Spacer(Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    InfoChip("Min", "${core.minFreq / 1000} MHz")
                    InfoChip("Max", "${core.maxFreq / 1000} MHz")
                    if (core.temp > 0) InfoChip("Temp", "${core.temp}\u00B0C")
                }
            }
        }
    }
}

@Composable
private fun GovDropdown(
    current: String,
    available: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { if (available.size > 1) expanded = true }) {
            Text(
                current,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = if (available.size > 1)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            available.forEach { gov ->
                DropdownMenuItem(
                    text = {
                        Text(
                            gov,
                            fontWeight = if (gov == current) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = FontFamily.Monospace
                        )
                    },
                    onClick = {
                        onSelect(gov)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(4.dp))
        Text(
            value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ControlPanel(
    hasOverlayPermission: Boolean,
    overlayActive: Boolean,
    rootGranted: Boolean,
    onRequestOverlay: () -> Unit,
    onToggleOverlay: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Game Mode Overlay",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))

            if (!hasOverlayPermission) {
                Button(
                    onClick = onRequestOverlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Text("Izinkan Overlay")
                }
            } else {
                Button(
                    onClick = onToggleOverlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (overlayActive)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(if (overlayActive) "Stop Overlay" else "Start Overlay")
                }
            }
        }
    }
}

@Composable
private fun GpuFpsBar(gpuFreq: Int, gpuLoad: Int, fps: Float) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatItem("GPU", if (gpuFreq > 0) "${gpuFreq / 1000} MHz" else "N/A")
            StatItem("GPU Load", "$gpuLoad%")
            StatItem("FPS", if (fps > 0) "${fps.roundToInt()}" else "---")
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun Float.round() = kotlin.math.roundToInt().toString()
private fun Int.round() = (this / 1000).toString()
