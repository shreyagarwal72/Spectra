// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush as ComposeBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.*
import com.coolappstore.spectra.ui.navigation.Screen
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

// In-app preview composable — draws the selected animation style on a Compose Canvas
@Composable
private fun ChargingAnimationPreview(
    style: String,
    colorHex: String,
    showPct: Boolean
) {
    val fallbackColor = MaterialTheme.colorScheme.tertiary
    val color = remember(colorHex, fallbackColor) {
        try { Color(android.graphics.Color.parseColor(colorHex)) }
        catch (_: Exception) { fallbackColor }
    }
    val fireDanger = MaterialTheme.colorScheme.statusColors.danger
    val fireWarn = MaterialTheme.colorScheme.statusColors.warning
    val firePrimary = MaterialTheme.colorScheme.primary

    // Animate a pulsing progress value
    val infiniteTransition = rememberInfiniteTransition(label = "preview_anim")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = androidx.compose.animation.core.EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ), label = "pulse"
    )
    val ripple by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "ripple"
    )

    // Demo battery level for preview
    val previewPct = 14

    Box(
        Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(MaterialTheme.shapes.large)
            .background(androidx.compose.ui.graphics.Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w  = size.width
            val h  = size.height
            val cx = w / 2f

            when (style) {
                "m3e_bloom" -> {
                    val baseR = minOf(w, h) * 0.28f
                    val path = Path()
                    for (i in 0..72) {
                        val a = (i / 72.0) * 2.0 * Math.PI + ripple * Math.PI * 2.0
                        val r = baseR * (1f + 0.1f * sin(9 * a).toFloat())
                        val px = cx + r * cos(a).toFloat()
                        val py = h * 0.5f + r * sin(a).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, color.copy(alpha = 0.2f))
                    drawPath(path, color, style = Stroke(width = 6f))
                    if (showPct) {
                        drawContext.canvas.nativeCanvas.drawText(
                            "$previewPct%", cx, h * 0.54f,
                            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                this.color = android.graphics.Color.WHITE
                                textSize = 52f; textAlign = android.graphics.Paint.Align.CENTER
                                typeface = android.graphics.Typeface.DEFAULT_BOLD
                            }
                        )
                    }
                }
                "m3e_pill" -> {
                    drawRoundRect(
                        color = color.copy(alpha = 0.25f),
                        topLeft = Offset(cx - w * 0.28f, h * 0.12f),
                        size = androidx.compose.ui.geometry.Size(w * 0.56f, 52f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f, 26f),
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(cx - w * 0.28f, h * 0.12f),
                        size = androidx.compose.ui.geometry.Size(w * 0.56f, 52f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f, 26f),
                        style = Stroke(width = 3f),
                    )
                }
                "ripple" -> {
                    val cy    = h / 2f
                    val maxR  = minOf(w, h) * 0.42f
                    val offsets = listOf(0f, 0.33f, 0.66f)
                    offsets.forEach { offset ->
                        val p     = (ripple + offset) % 1f
                        val r     = maxR * p
                        val alpha = ((1f - p) * 0.85f).coerceIn(0f, 1f)
                        drawCircle(
                            color = color.copy(alpha = alpha),
                            radius = r, center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
                        )
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        "CHARGING", cx, cy + maxR * 0.22f,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textAlign  = android.graphics.Paint.Align.CENTER
                            textSize   = maxR * 0.7f
                            this.color = android.graphics.Color.WHITE
                        }
                    )
                    if (showPct) {
                        drawContext.canvas.nativeCanvas.drawText(
                            "$previewPct% • Charging", cx, cy + maxR * 0.78f,
                            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                textAlign  = android.graphics.Paint.Align.CENTER
                                textSize   = 28f
                                this.color = android.graphics.Color.WHITE
                            }
                        )
                    }
                }

                "pulse" -> {
                    val cy   = h / 2f
                    val sc   = 0.7f + pulse * 0.3f
                    val r    = minOf(w, h) * 0.33f * sc
                    val cr   = color
                    drawCircle(
                        brush = ComposeBrush.radialGradient(
                            colors = listOf(cr, cr.copy(alpha = 0.3f), androidx.compose.ui.graphics.Color.Transparent),
                            center = Offset(cx, cy), radius = r
                        ),
                        radius = r, center = Offset(cx, cy)
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        "PWR", cx, cy + r * 0.22f,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textAlign  = android.graphics.Paint.Align.CENTER
                            textSize   = r * 0.85f
                            this.color = android.graphics.Color.WHITE
                        }
                    )
                    if (showPct) {
                        drawContext.canvas.nativeCanvas.drawText(
                            "$previewPct%", cx, cy + r * 1.35f,
                            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                textAlign  = android.graphics.Paint.Align.CENTER
                                textSize   = 36f
                                this.color = android.graphics.Color.WHITE
                            }
                        )
                    }
                }

                "fire" -> {
                    // Warm gradient background
                    drawRect(
                        brush = ComposeBrush.verticalGradient(
                            colors = listOf(
                                fireDanger.copy(alpha = 0.86f),
                                fireWarn.copy(alpha = 0.86f),
                                firePrimary.copy(alpha = 0.78f),
                            )
                        )
                    )
                    val cy = h / 2f
                    drawContext.canvas.nativeCanvas.drawText(
                        "TURBO", cx, cy + minOf(w, h) * 0.14f,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textAlign  = android.graphics.Paint.Align.CENTER
                            textSize   = minOf(w, h) * 0.28f
                            this.color = android.graphics.Color.WHITE
                        }
                    )
                    if (showPct) {
                        drawContext.canvas.nativeCanvas.drawText(
                            "$previewPct%", cx, cy + minOf(w, h) * 0.36f,
                            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                textAlign  = android.graphics.Paint.Align.CENTER
                                textSize   = 44f
                                typeface   = android.graphics.Typeface.DEFAULT_BOLD
                                this.color = android.graphics.Color.WHITE
                            }
                        )
                    }
                }

                else -> {
                    // Lightning / TurboPower style — matches ChargingAnimationManager exactly
                    val cy = h * 0.42f

                    // Pulsing radial glow
                    val glowR    = minOf(w, h) * (0.38f + pulse * 0.05f)
                    val baseAlph = (0.55f + pulse * 0.20f).coerceIn(0f, 0.88f)
                    drawCircle(
                        brush = ComposeBrush.radialGradient(
                            colors = listOf(
                                color.copy(alpha = baseAlph),
                                color.copy(alpha = baseAlph * 0.45f),
                                androidx.compose.ui.graphics.Color.Transparent
                            ),
                            center = Offset(cx, cy), radius = glowR * 1.25f
                        ),
                        radius = glowR * 1.25f, center = Offset(cx, cy)
                    )

                    if (showPct) {
                        val numFontSz  = minOf(w, h) * 0.26f
                        val sufFontSz  = numFontSz * 0.40f

                        val numPaintN = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            this.color   = android.graphics.Color.WHITE
                            textAlign    = android.graphics.Paint.Align.LEFT
                            textSize     = numFontSz
                            typeface     = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
                        }
                        val sufPaintN = android.graphics.Paint(numPaintN).apply {
                            textSize = sufFontSz; letterSpacing = 0f
                        }

                        val numStr     = "$previewPct"
                        val numW       = numPaintN.measureText(numStr)
                        val sufW       = sufPaintN.measureText("%")
                        val totalTextW = numW + sufW
                        val baseline   = cy + numFontSz * 0.35f
                        val numLeft    = cx - totalTextW / 2f

                        drawContext.canvas.nativeCanvas.drawText(numStr, numLeft, baseline, numPaintN)
                        drawContext.canvas.nativeCanvas.drawText("%", numLeft + numW, baseline - numFontSz * 0.32f, sufPaintN)

                        // Thin arc
                        val arcR      = minOf(w, h) * 0.14f
                        val arcCenterY = baseline + numFontSz * 0.12f + arcR
                        val arcRect   = android.graphics.RectF(cx - arcR, arcCenterY - arcR, cx + arcR, arcCenterY + arcR)
                        val sweep     = (150f * previewPct / 100f).coerceAtLeast(3f)
                        val cr = (color.red * 255).toInt(); val cg = (color.green * 255).toInt(); val cb2 = (color.blue * 255).toInt()

                        // Ghost
                        val tPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            this.style  = android.graphics.Paint.Style.STROKE
                            strokeWidth = 3.5f; strokeCap = android.graphics.Paint.Cap.ROUND
                            this.color  = android.graphics.Color.argb(35, cr, cg, cb2)
                        }
                        drawContext.canvas.nativeCanvas.drawArc(arcRect, 195f, 150f, false, tPaint)

                        // Sweep
                        val aPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            this.style  = android.graphics.Paint.Style.STROKE
                            strokeWidth = 3.5f; strokeCap = android.graphics.Paint.Cap.ROUND
                            shader      = android.graphics.SweepGradient(cx, arcCenterY,
                                intArrayOf(android.graphics.Color.TRANSPARENT,
                                    android.graphics.Color.argb(200, cr, cg, cb2),
                                    android.graphics.Color.argb(220, cr, cg, cb2),
                                    android.graphics.Color.argb(200, cr, cg, cb2),
                                    android.graphics.Color.TRANSPARENT),
                                floatArrayOf(0.25f, 0.40f, 0.50f, 0.60f, 0.75f))
                        }
                        drawContext.canvas.nativeCanvas.drawArc(arcRect, 195f, sweep, false, aPaint)

                        // Bolt
                        val bCX = cx; val bCY = arcCenterY + arcR
                        val bs  = numFontSz * 0.22f
                        val bPath = android.graphics.Path().apply {
                            moveTo(bCX + bs * 0.35f, bCY - bs); lineTo(bCX - bs * 0.10f, bCY - bs * 0.05f)
                            lineTo(bCX + bs * 0.12f, bCY - bs * 0.05f); lineTo(bCX - bs * 0.35f, bCY + bs)
                            lineTo(bCX + bs * 0.10f, bCY + bs * 0.05f); lineTo(bCX - bs * 0.12f, bCY + bs * 0.05f)
                            close()
                        }
                        drawContext.canvas.nativeCanvas.drawPath(bPath,
                            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                this.style = android.graphics.Paint.Style.FILL
                                this.color = android.graphics.Color.WHITE
                            })
                    }

                    // Bottom arc
                    val bArcR  = w * 0.58f
                    val bArcCY = h + bArcR * 0.28f
                    val cr2 = (color.red * 255).toInt(); val cg2 = (color.green * 255).toInt(); val cb3 = (color.blue * 255).toInt()
                    val bArcPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        this.style  = android.graphics.Paint.Style.STROKE
                        strokeWidth = 3f; strokeCap = android.graphics.Paint.Cap.ROUND
                        shader      = android.graphics.SweepGradient(cx, bArcCY,
                            intArrayOf(android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.argb(120, cr2, cg2, cb3),
                                android.graphics.Color.argb(190, cr2, cg2, cb3),
                                android.graphics.Color.argb(120, cr2, cg2, cb3),
                                android.graphics.Color.TRANSPARENT),
                            floatArrayOf(0.30f, 0.43f, 0.50f, 0.57f, 0.70f))
                    }
                    drawContext.canvas.nativeCanvas.drawArc(
                        android.graphics.RectF(cx - bArcR, bArcCY - bArcR, cx + bArcR, bArcCY + bArcR),
                        205f, 130f, false, bArcPaint)

                    // TurboPower label
                    val bFontSz = w * 0.038f
                    val bY      = h * 0.955f
                    val bCapY   = bY - bFontSz * 0.62f
                    val bPaint  = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textSize      = bFontSz; textAlign = android.graphics.Paint.Align.LEFT
                        typeface      = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                        this.color    = android.graphics.Color.argb(210, 255, 255, 255)
                        letterSpacing = 0.04f
                    }
                    val tpStr  = "TurboPower"
                    val tpW    = bPaint.measureText(tpStr)
                    val bIcSz  = bFontSz * 0.38f
                    val bIcX   = cx - tpW / 2f - bIcSz * 1.6f
                    val bIcPath = android.graphics.Path().apply {
                        moveTo(bIcX + bIcSz * 0.32f, bCapY - bIcSz); lineTo(bIcX - bIcSz * 0.10f, bCapY - bIcSz * 0.05f)
                        lineTo(bIcX + bIcSz * 0.12f, bCapY - bIcSz * 0.05f); lineTo(bIcX - bIcSz * 0.32f, bCapY + bIcSz)
                        lineTo(bIcX + bIcSz * 0.10f, bCapY + bIcSz * 0.05f); lineTo(bIcX - bIcSz * 0.12f, bCapY + bIcSz * 0.05f)
                        close()
                    }
                    drawContext.canvas.nativeCanvas.drawPath(bIcPath,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            this.style = android.graphics.Paint.Style.FILL
                            this.color = android.graphics.Color.argb(210, 255, 255, 255)
                        })
                    drawContext.canvas.nativeCanvas.drawText(tpStr, cx - tpW / 2f + bIcSz * 0.40f, bY, bPaint)
                }
            }
        }

        // "PREVIEW" watermark label
        Text(
            "PREVIEW",
            style = MaterialTheme.typography.labelSmall,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.35f),
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
        )
    }
}


@Composable
fun ChargingAnimationScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ENABLED, false).collectAsState(false)
    val style by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_STYLE, "lightning").collectAsState("lightning")
    val colorHex by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_COLOR, "#FFD600").collectAsState("#FFD600")
    val duration by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_DURATION, 4).collectAsState(4)
    val showPct by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_SHOW_PCT, true).collectAsState(true)

    var sliderVal by remember { mutableFloatStateOf(4f) }
    LaunchedEffect(duration) { sliderVal = duration.toFloat() }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasOverlay = Settings.canDrawOverlays(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val styles = listOf(
        "m3e_bloom" to "M3E Bloom",
        "m3e_pill" to "M3E Pill",
        "lightning" to "Lightning",
        "ripple" to "Ripple",
        "pulse" to "Pulse",
        "fire" to "Fire",
    )

    SpectraScaffold(
        title = "Charging Animation",
        subtitle = "Expressive plug-in overlay",
        pageKey = "charging_animation",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Settings,
                contentDescription = "Settings",
                onClick = { navController.navigate(Screen.Settings.route) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Charging Animation",
                    subtitle = "Shows expressive animation when charger connects",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.BatteryChargingFull,
                    statusActive = enabled,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Overlay Permission Required",
                        subtitle = "Display Over Other Apps must be granted for the animation to appear.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }

            item(key = "preview") {
                PetalSettingsSection(title = "Live Preview") {
                    ChargingAnimationPreview(style = style, colorHex = colorHex, showPct = showPct)
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Animation Controls") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Enable Charging Animation",
                            subtitle = "Show animation overlay when charger is connected",
                            checked = enabled,
                            onCheckedChange = {
                                if (!hasOverlay) {
                                    PermissionManager.openOverlaySettings(context)
                                } else {
                                    scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_ENABLED, it) }
                                }
                            },
                        )
                        slider(
                            icon = Icons.Rounded.Timer,
                            title = "Display Duration",
                            subtitle = "0s = Until unplugged",
                            valueLabel = if (sliderVal == 0f) "Until unplugged" else "${sliderVal.toInt()}s",
                            value = sliderVal,
                            onValueChange = {
                                sliderVal = it
                                scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_DURATION, it.toInt()) }
                            },
                            valueRange = 0f..15f,
                        )
                        toggle(
                            icon = Icons.Rounded.Percent,
                            title = "Show Battery Percentage",
                            subtitle = "Display current % inside the animation",
                            checked = showPct,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_SHOW_PCT, it) } },
                        )
                    }
                }
            }

            item(key = "style") {
                PetalSettingsSection(title = "Animation Style") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Expressive Styles", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("m3e_bloom", "Bloom"),
                                    ExpressiveSegmentItem("m3e_pill", "Pill"),
                                    ExpressiveSegmentItem("lightning", "Bolt"),
                                    ExpressiveSegmentItem("ripple", "Ripple"),
                                    ExpressiveSegmentItem("pulse", "Pulse"),
                                ),
                                selectedId = style,
                                onItemSelected = { key ->
                                    scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_STYLE, key) }
                                },
                            )
                        }
                    }
                    PetalRowGroup {
                        styles.forEach { (key, label) ->
                            radio(
                                icon = Icons.Rounded.AutoAwesome,
                                title = label,
                                selected = style == key,
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_STYLE, key) } },
                            )
                        }
                    }
                }
            }

            item(key = "color") {
                PetalSettingsSection(title = "Animation Color") {
                    PetalRowGroup {
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                SpectraColorPickerRow("Animation Color", colorHex) { hex ->
                                    scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_COLOR, hex) }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "tap_dismiss") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Tap to Dismiss",
                    subtitle = "The animation overlay appears as soon as the charger is connected. Tap anywhere on the animation to dismiss it early.",
                    isError = false,
                )
            }

            item(key = "battery_impact") {
                PetalInfoCard(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Battery Impact",
                    subtitle = "The animation runs briefly (default 4 seconds) then disappears automatically, using minimal battery.",
                    isError = false,
                )
            }
        }
    }
}
