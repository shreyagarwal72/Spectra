// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.debug

import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.glass.components.GlassRadialMenu
import app.spectra.tweaker.ui.glass.components.GlassRadialMenuItem
import app.spectra.tweaker.ui.glass.components.GlassRadialMenuState
import app.spectra.tweaker.ui.glass.engine.GlassScope
import app.spectra.tweaker.ui.glass.engine.rememberGlassPowerSave
import app.spectra.tweaker.ui.glass.shell.PrismDock
import app.spectra.tweaker.ui.glass.shell.PrismDockMode
import app.spectra.tweaker.ui.glass.shell.PrismTab
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme

/** Phase 1 spike for Spectra Glass. Debug builds only; actions only show a toast. */
class GlassSpikeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpectraExpressiveTheme {
                if (Build.VERSION.SDK_INT >= 34) {
                    Spike()
                } else {
                    Text("Glass needs Android 14 or later.", Modifier.statusBarsPadding().padding(24.dp))
                }
            }
        }
    }
}

@RequiresApi(34)
@Composable
private fun Spike() {
    val context = LocalContext.current
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    var tab by remember { mutableStateOf(PrismTab.Home) }
    var detail by remember { mutableStateOf(false) }
    var pinned by remember { mutableStateOf(false) }
    var reduceMotionToggle by remember { mutableStateOf(false) }
    var reduceTransparency by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var scrolledDown by remember { mutableStateOf(false) }

    val powerSave = rememberGlassPowerSave()
    val reducedMotion = reduceMotionToggle || powerSave || !ValueAnimator.areAnimatorsEnabled()
    val solid = reduceTransparency || powerSave

    val list = rememberLazyListState()
    val atTop by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 } }
    val scrollWatch = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -2f) scrolledDown = true else if (consumed.y > 2f) scrolledDown = false
                return Offset.Zero
            }
        }
    }

    val icons = listOf(Icons.Rounded.AutoAwesome, Icons.Rounded.FlashlightOn, Icons.Rounded.AcUnit, Icons.Rounded.CleaningServices)
    val labels = listOf("Ask AI", "Torch", "Freeze", "Clean cache")
    val painters = icons.map { rememberVectorPainter(it) }
    val actions = labels.mapIndexed { i, label -> GlassRadialMenuItem(painters[i], label) { say(label) } }
    val radial = remember { GlassRadialMenuState() }

    BackHandler(enabled = detail) { detail = false }

    val scheme = MaterialTheme.colorScheme
    GlassScope(Modifier.fillMaxSize()) {
        // Painted inside the scope, so the glass has something to refract.
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().background(scheme.background).nestedScroll(scrollWatch),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 48.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(detail, { detail = !detail }, { Text("Detail") })
                        FilterChip(reduceMotionToggle, { reduceMotionToggle = !reduceMotionToggle }, { Text("Less motion") })
                        FilterChip(reduceTransparency, { reduceTransparency = !reduceTransparency }, { Text("Solid") })
                    }
                    Box {
                        TextButton(onClick = { menuOpen = true }) { Text("Actions menu") }
                        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                            actions.forEach { item ->
                                DropdownMenuItem(text = { Text(item.label) }, onClick = { menuOpen = false; item.onClick() })
                            }
                        }
                    }
                }
            }
            items(40) { i ->
                val color = listOf(scheme.primary, scheme.tertiary, scheme.secondaryContainer, scheme.error)[i % 4]
                Box(
                    Modifier.fillMaxWidth().height(72.dp).background(color, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text("Row ${i + 1}", Modifier.padding(start = 20.dp), color = if (i % 4 == 2) scheme.onSecondaryContainer else Color.White)
                }
            }
        }
        // GlassScope is not a BoxScope, so a Box does the alignment.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            PrismDock(
                mode = when {
                    detail -> PrismDockMode.Detail("Volume Booster", pinned)
                    scrolledDown && !atTop -> PrismDockMode.Compact
                    else -> PrismDockMode.Tabs
                },
                selected = tab,
                onSelect = { tab = it; scrolledDown = false },
                onSearch = { say("Search") },
                onBack = { detail = false },
                onPin = { pinned = !pinned },
                radialState = radial,
                actions = actions,
                modifier = Modifier.navigationBarsPadding().padding(bottom = 16.dp),
                reducedMotion = reducedMotion,
                reducedTransparency = solid,
            )
        }
        GlassRadialMenu(
            state = radial,
            items = actions,
            tintAlpha = if (solid) 1f else 0.75f,
            reducedMotion = reducedMotion,
        ) {}
    }
}
