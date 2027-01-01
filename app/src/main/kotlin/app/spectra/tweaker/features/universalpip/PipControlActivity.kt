// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.universalpip
import app.spectra.tweaker.i18n.trText
import kotlinx.coroutines.launch
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme

class PipControlActivity : ComponentActivity() {

    companion object {
        const val EXTRA_DISPLAY_ID = "display_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra("package")
        val targetDisplayId = intent.getIntExtra(EXTRA_DISPLAY_ID, 0)
        if (!pkg.isNullOrBlank()) {
            packageManager.getLaunchIntentForPackage(pkg)?.let { launch ->
                startActivity(launch)
            }
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                kotlinx.coroutines.delay(1500)
                val resolvedId = if (targetDisplayId != 0) targetDisplayId else PipHelper.getOverlayDisplayId(applicationContext)
                PipHelper.sendDisplayKeyEvent(resolvedId, KeyEvent.KEYCODE_MEDIA_PLAY)
            }
            finish()
            return
        }

        setContent {
            SpectraExpressiveTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { finish() },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.clickable(enabled = false) {},
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Universal PiP Remote", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = { dispatchKeys(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                                    Icon(SpectraIcons.SkipPrevious, trText("Previous"))
                                }
                                IconButton(onClick = {
                                    dispatchKeys(KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_DPAD_LEFT)
                                }) {
                                    Icon(SpectraIcons.FastRewind, trText("Rewind"))
                                }
                                FilledTonalIconButton(onClick = { dispatchKeys(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }) {
                                    Icon(SpectraIcons.PlayArrow, trText("Play/Pause"))
                                }
                                IconButton(onClick = {
                                    dispatchKeys(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_DPAD_RIGHT)
                                }) {
                                    Icon(SpectraIcons.FastForward, trText("Forward"))
                                }
                                IconButton(onClick = { dispatchKeys(KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                                    Icon(SpectraIcons.SkipNext, trText("Next"))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TextButton(onClick = {
                                    Thread {
                                        val displayId = PipHelper.getOverlayDisplayId(applicationContext)
                                        val metrics = resources.displayMetrics
                                        val shortEdge = minOf(metrics.widthPixels, metrics.heightPixels)
                                        val h = (shortEdge * 9f / 16f).toInt().coerceAtLeast(220)
                                        PipHelper.sendDisplayTap(
                                            displayId,
                                            (shortEdge * 0.95).toInt(),
                                            (h * 0.86).toInt(),
                                        )
                                    }.start()
                                }) {
                                    Icon(SpectraIcons.TouchApp, null)
                                    Text(" Skip Ad", modifier = Modifier.padding(start = 4.dp))
                                }
                                TextButton(onClick = {
                                    Thread { PipHelper.disablePip() }.start()
                                    finish()
                                }) {
                                    Icon(SpectraIcons.Fullscreen, null)
                                    Text(" Exit PiP", modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun dispatchKeys(vararg keyCodes: Int) {
        Thread {
            val displayId = PipHelper.getOverlayDisplayId()
            keyCodes.forEach { PipHelper.sendDisplayKeyEvent(displayId, it) }
        }.start()
    }
}
