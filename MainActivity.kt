package com.example.krakenhub

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    KrakenAppScreen(
                        onPermissionsGranted = {
                            val serviceIntent = Intent(this, KrakenCompanionService::class.java)
                            startForegroundService(serviceIntent)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun KrakenAppScreen(onPermissionsGranted: () -> Unit) {
    val permissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            onPermissionsGranted()
        }
    }

    LaunchedEffect(Unit) {
        launcher.launch(permissions)
    }

    val isConnected by KrakenCompanionService.isConnected.collectAsState()
    val battery by KrakenCompanionService.batteryLevel.collectAsState()
    val name by KrakenCompanionService.deviceName.collectAsState()

    val audioMgr = remember {
        if (::KrakenCompanionService.isInitialized) KrakenCompanionService.audioManager else null
    }
    val selectedPreset by (audioMgr?.currentPreset ?: MutableStateFlow(EqPreset.FLAT)).collectAsState()
    val bassLevel by (audioMgr?.bassStrength ?: MutableStateFlow(0)).collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = name,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        // 1. Status & Battery Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E24))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isConnected) "Connected" else "Disconnected",
                        color = if (isConnected) Color(0xFF4ADE80) else Color(0xFFF87171),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (battery >= 0) "Battery: $battery%" else "Battery: --%",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = { KrakenCompanionService.audioManager.ringEarbuds() },
                    enabled = isConnected,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                ) {
                    Text("Ring Buds")
                }
            }
        }

        // 2. Equalizer Presets
        Text("Sound Profiles", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EqPreset.entries.forEach { preset ->
                val isSelected = preset == selectedPreset
                OutlinedButton(
                    onClick = { KrakenCompanionService.audioManager.applyPreset(preset) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelected) Color(0xFF312E81) else Color.Transparent
                    )
                ) {
                    Text(
                        text = preset.label,
                        color = if (isSelected) Color.White else Color.LightGray,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }

        // 3. Bass Boost Slider
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E24))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bass Boost", fontWeight = FontWeight.SemiBold)
                    Text("${bassLevel / 10}%")
                }
                Slider(
                    value = bassLevel.toFloat(),
                    onValueChange = { KrakenCompanionService.audioManager.setBassStrength(it.toInt()) },
                    valueRange = 0f..1000f
                )
            }
        }
    }
}
