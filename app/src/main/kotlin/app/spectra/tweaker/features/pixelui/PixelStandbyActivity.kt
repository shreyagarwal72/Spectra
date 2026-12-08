// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pixel Low-Light / Hub StandBy Clock (lowlightclock / communal):
 * oversized expressive clock, battery pill, and subtle burn-in pixel shift.
 */
class PixelStandbyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        setContent {
            SpectraExpressiveTheme(darkTheme = true) {
                val context = LocalContext.current
                val scheme = MaterialTheme.colorScheme
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                var shiftIndex by remember { mutableIntStateOf(0) }

                LaunchedEffect(Unit) {
                    while (true) {
                        now = System.currentTimeMillis()
                        shiftIndex = (shiftIndex + 1) % 4
                        delay(60_000L - now % 60_000L + 50L)
                    }
                }

                val batteryIntent = remember(now) {
                    context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                }
                val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
                val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

                val timeStr = remember(now) { DateFormat.getTimeFormat(context).format(Date(now)) }
                val dateStr = remember(now) { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(now)) }
                val shiftX = if (shiftIndex % 2 == 0) 4 else -4
                val shiftY = if (shiftIndex < 2) 4 else -4

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.surface)
                        .pointerInput(Unit) { detectTapGestures { finish() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.offset { IntOffset(shiftX, shiftY) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = timeStr,
                            fontSize = 76.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary,
                        )
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface.copy(alpha = 0.78f),
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (charging) {
                                Icon(Icons.Rounded.Bolt, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                            }
                            Text("$level%", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
                        }
                        Text(
                            text = "Tap anywhere to exit StandBy",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }
            }
        }
    }
}
