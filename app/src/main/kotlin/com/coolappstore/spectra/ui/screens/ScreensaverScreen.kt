package com.coolappstore.spectra.ui.screens

import android.app.Activity
import android.app.TimePickerDialog
import android.app.WallpaperManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.features.autoreboot.AutoRebootScheduler
import com.coolappstore.spectra.features.cache.CacheCleanerHelper
import com.coolappstore.spectra.features.navbar.NavBarOverlayService
import com.coolappstore.spectra.ui.m3e.*
import com.coolappstore.spectra.ui.navigation.Screen
import com.coolappstore.spectra.utils.PermissionManager
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.lazy.items
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.animation.core.*
import kotlinx.coroutines.delay


private fun PetalSettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Text(
            text  = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
        )
        PetalGroupContainerCard(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SsSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(display, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(2.dp))
        PetalSlider(value = value, onValueChange = onValueChange, valueRange = range, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SsChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(options) { opt ->
                PetalFilterChip(
                    selected = selected == opt,
                    onClick  = { onSelect(opt) },
                    label    = { Text(opt, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
private fun SsTextField(
    label: String,
    value: String,
    placeholder: String = "",
    onSave: (String) -> Unit
) {
    var local by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value         = local,
        onValueChange = { local = it },
        label         = { Text(label) },
        placeholder   = { if (placeholder.isNotEmpty()) Text(placeholder) },
        modifier      = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        singleLine    = true,
        trailingIcon  = {
            if (local != value) {
                IconButton(onClick = { onSave(local) }) {
                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        },
        shape = MaterialTheme.shapes.large
    )
}

// Visual theme card
@Composable
private fun ThemeCard(
    name: String,
    badge: String,
    accentColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected)
        MaterialTheme.colorScheme.primaryContainer
    else
        MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        onClick    = onClick,
        modifier   = Modifier.width(130.dp),
        shape      = MaterialTheme.shapes.large,
        color      = containerColor,
        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border     = null,
    ) {
        Column(
            Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Color preview dot
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
                ))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text  = name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


// ─── IN-APP SCREENSAVER PREVIEW ──────────────────────────────────────────────
@Composable
fun ScreensaverPreviewDialog(
    selectedThemeKey: String,
    onDismiss: () -> Unit
) {
    // Animate pulse for Moto preview
    val infiniteTransition = rememberInfiniteTransition(label = "preview_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "phase"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { onDismiss() }
        ) {
            when (selectedThemeKey) {
                "Moto Screen Saver" -> MotoPreview(pulsePhase)
                "Windows Phone"     -> WPPreview()
                "Matrix Rain"       -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Text("Matrix Rain", color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.headlineMedium)
                }
                else -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Text(selectedThemeKey, color = Color.White, modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.headlineMedium)
                }
            }
            // Tap to dismiss hint
            Text(
                "Tap anywhere to close",
                color = Color.White.copy(alpha = 0.4f),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            )
        }
    }
}

@Composable
private fun MotoPreview(pulsePhase: Float) {
    val context = LocalContext.current

    // ── Prefs ────────────────────────────────────────────────────────────────
    val glowColorHex  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_COLOR,        "#AACC0077").collectAsState("#AACC0077")
    val textColorHex  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_TEXT_COLOR,        "#FFFFFF").collectAsState("#FFFFFF")
    val arcColorHex   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_COLOR,         "#FFCC0077").collectAsState("#FFCC0077")
    val bgColorHex    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BG_COLOR,          "#000000").collectAsState("#000000")
    val brandingText  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BRANDING_TEXT,     "TurboPower").collectAsState("TurboPower")
    val showBranding  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SHOW_BRANDING,     true).collectAsState(true)
    val showArc       by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SHOW_ARC,          true).collectAsState(true)
    val glowSize      by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_SIZE,         1.0f).collectAsState(1.0f)
    val fontSz        by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_FONT_SIZE,         1.0f).collectAsState(1.0f)
    val glowOffsetY   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_OFFSET_Y,     0.42f).collectAsState(0.42f)
    val glowOffsetX   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_OFFSET_X,     0.50f).collectAsState(0.50f)
    val numOffsetX    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_OFFSET_X,      0.50f).collectAsState(0.50f)
    val numOffsetY    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_OFFSET_Y,      0.42f).collectAsState(0.42f)
    val arcOffsetX    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_OFFSET_X,      0.50f).collectAsState(0.50f)
    val arcOffsetYAdj by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_OFFSET_Y_ADJ,  0.0f).collectAsState(0.0f)
    val brandOffsetX  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BRANDING_OFFSET_X, 0.50f).collectAsState(0.50f)
    val brandOffsetY  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BRANDING_OFFSET_Y, 0.950f).collectAsState(0.950f)
    val numFontWeight by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_FONT_WEIGHT,   "Thin").collectAsState("Thin")
    val numLetterSpc  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_LETTER_SPC,    -0.02f).collectAsState(-0.02f)
    val arcRadiusMult by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_RADIUS_MULT,   0.18f).collectAsState(0.18f)
    val arcGapMult    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_GAP_MULT,      0.12f).collectAsState(0.12f)
    val boltOffsetY   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BOLT_OFFSET_Y,     0.0f).collectAsState(0.0f)
    val arcAngleStart by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_ANGLE_START,   195f).collectAsState(195f)
    val arcAngleSweep by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_ANGLE_SWEEP,   150f).collectAsState(150f)
    val arcStroke     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_STROKE_WIDTH,  3.5f).collectAsState(3.5f)
    val bgVignette    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BG_VIGNETTE,       true).collectAsState(true)
    val boltStyle     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BOLT_STYLE,        "Filled").collectAsState("Filled")
    val arcProgress   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_PROGRESS,      true).collectAsState(true)
    val glowLayers    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_LAYERS,       3).collectAsState(3)
    val glowIntensity by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_INTENSITY,    1.0f).collectAsState(1.0f)
    val pctSuffix     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_PCT_SUFFIX_STYLE,  "%").collectAsState("%")
    val suffixMult    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SUFFIX_SIZE_MULT,  0.40f).collectAsState(0.40f)
    val numOpacity    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_COLOR_OPACITY, 1.0f).collectAsState(1.0f)
    val useRealPct    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_USE_REAL_PCT,      true).collectAsState(true)
    val customPct     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_CUSTOM_PCT,        77).collectAsState(77)

    // ── Resolved values ──────────────────────────────────────────────────────
    val glowColor = remember(glowColorHex) { try { android.graphics.Color.parseColor(glowColorHex.replace(" ","")) } catch (_: Exception) { android.graphics.Color.argb(170, 204, 0, 119) } }
    val textColor = remember(textColorHex) { try { android.graphics.Color.parseColor(textColorHex) } catch (_: Exception) { android.graphics.Color.WHITE } }
    val arcColor  = remember(arcColorHex)  { try { android.graphics.Color.parseColor(arcColorHex.replace(" ",""))  } catch (_: Exception) { glowColor } }
    val bgColor   = remember(bgColorHex)   { try { android.graphics.Color.parseColor(bgColorHex)   } catch (_: Exception) { android.graphics.Color.BLACK } }
    val displaySuffix = when (pctSuffix) { "Percent" -> " percent"; "None" -> ""; else -> "%" }
    val battMgr = remember { context.getSystemService(android.content.Context.BATTERY_SERVICE) as? android.os.BatteryManager }
    val realPct = remember { battMgr?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0,100) ?: 77 }
    val displayPct = if (useRealPct) realPct else customPct.coerceIn(0, 100)
    val numTypeface = remember(numFontWeight) {
        when (numFontWeight) {
            "Thin"  -> try { android.graphics.Typeface.create("sans-serif-thin",  android.graphics.Typeface.NORMAL) } catch (_: Exception) { android.graphics.Typeface.DEFAULT }
            "Light" -> try { android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL) } catch (_: Exception) { android.graphics.Typeface.DEFAULT }
            "Bold"  -> android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            else    -> android.graphics.Typeface.DEFAULT
        }
    }
    val density = context.resources.displayMetrics.density

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w  = size.width
        val h  = size.height

        val glowCX  = w * glowOffsetX.coerceIn(0f, 1f)
        val glowCY  = h * glowOffsetY.coerceIn(0.10f, 0.90f)
        val numCX   = w * numOffsetX.coerceIn(0f, 1f)
        val numCY   = h * numOffsetY.coerceIn(0.10f, 0.90f)
        val arcCX   = w * arcOffsetX.coerceIn(0f, 1f)
        val brandCX = w * brandOffsetX.coerceIn(0f, 1f)
        val brandY  = h * brandOffsetY.coerceIn(0.40f, 0.99f)

        val gr = android.graphics.Color.red(glowColor)
        val gg = android.graphics.Color.green(glowColor)
        val gb = android.graphics.Color.blue(glowColor)
        val tr = android.graphics.Color.red(textColor)
        val tg = android.graphics.Color.green(textColor)
        val tb = android.graphics.Color.blue(textColor)
        val ar = android.graphics.Color.red(arcColor)
        val ag2= android.graphics.Color.green(arcColor)
        val ab2= android.graphics.Color.blue(arcColor)

        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            c.drawColor(bgColor)

            // ── Layered radial glow ───────────────────────────────────────
            val pulse   = kotlin.math.sin(pulsePhase.toDouble()).toFloat() * 0.06f
            val baseR   = minOf(w, h) * 0.40f * glowSize.coerceIn(0.3f, 2.5f)
            val glowR   = baseR * (1f + pulse)
            val baseA   = (glowIntensity.coerceIn(0.2f, 2.0f) * 160f).toInt().coerceIn(15, 240)
            val gPaint  = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

            for (layer in 0 until glowLayers.coerceIn(1, 5)) {
                val la = (baseA - layer * 28).coerceAtLeast(8)
                val lr = glowR * (1f + layer * 0.28f)
                gPaint.shader = android.graphics.RadialGradient(glowCX, glowCY, lr,
                    intArrayOf(
                        android.graphics.Color.argb(la,           gr, gg, gb),
                        android.graphics.Color.argb(la * 6 / 10,  gr, gg, gb),
                        android.graphics.Color.argb(la * 2 / 10,  gr, gg, gb),
                        android.graphics.Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.30f, 0.65f, 1f),
                    android.graphics.Shader.TileMode.CLAMP)
                c.drawCircle(glowCX, glowCY, lr, gPaint)
            }

            // ── Edge vignette ─────────────────────────────────────────────
            if (bgVignette) {
                gPaint.shader = android.graphics.RadialGradient(w / 2f, h / 2f, maxOf(w, h) * 0.85f,
                    intArrayOf(android.graphics.Color.TRANSPARENT, android.graphics.Color.argb(170, 0, 0, 0)),
                    null, android.graphics.Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, gPaint)
                gPaint.shader = null
            }

            // ── Percentage number ─────────────────────────────────────────
            val pctFontSz = w * 0.26f * fontSz.coerceIn(0.3f, 2.5f)
            val sufFontSz = pctFontSz * suffixMult.coerceIn(0.15f, 1.0f)
            val numAlpha  = (numOpacity.coerceIn(0f, 1f) * 255f).toInt()
            val numCol    = android.graphics.Color.argb(numAlpha, tr, tg, tb)

            val numPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize      = pctFontSz
                color         = numCol
                textAlign     = android.graphics.Paint.Align.LEFT
                typeface      = numTypeface
                letterSpacing = numLetterSpc.coerceIn(-0.10f, 0.30f)
            }
            val sufPaint = android.graphics.Paint(numPaint).apply {
                textSize      = sufFontSz
                textAlign     = android.graphics.Paint.Align.LEFT
                letterSpacing = 0f
            }

            val numStr     = "$displayPct"
            val numW       = numPaint.measureText(numStr)
            val sufW       = if (displaySuffix.isNotEmpty()) sufPaint.measureText(displaySuffix) else 0f
            val totalTextW = numW + sufW
            val baseline   = numCY + pctFontSz * 0.35f
            val numLeft    = numCX - totalTextW / 2f

            c.drawText(numStr, numLeft, baseline, numPaint)
            if (displaySuffix.isNotEmpty()) {
                c.drawText(displaySuffix, numLeft + numW, baseline - pctFontSz * 0.32f, sufPaint)
            }

            // ── Thin arc + bolt ───────────────────────────────────────────
            if (showArc) {
                val arcR      = w * arcRadiusMult.coerceIn(0.06f, 0.50f) * fontSz.coerceIn(0.3f, 2.5f)
                val strokeW   = arcStroke.coerceIn(1f, 16f) * density
                val arcCenterY = baseline + pctFontSz * arcGapMult.coerceIn(0.02f, 1.5f) + arcR +
                                 h * arcOffsetYAdj.coerceIn(-0.30f, 0.30f)
                val arcRect = android.graphics.RectF(arcCX - arcR, arcCenterY - arcR, arcCX + arcR, arcCenterY + arcR)

                // Ghost track
                val tPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.style  = android.graphics.Paint.Style.STROKE
                    strokeWidth = strokeW
                    strokeCap   = android.graphics.Paint.Cap.ROUND
                    color       = android.graphics.Color.argb(35, ar, ag2, ab2)
                }
                c.drawArc(arcRect, arcAngleStart, arcAngleSweep, false, tPaint)

                // Glowing sweep
                val sweep   = if (arcProgress) (arcAngleSweep * displayPct / 100f).coerceAtLeast(3f) else arcAngleSweep
                val aPaint  = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.style  = android.graphics.Paint.Style.STROKE
                    strokeWidth = strokeW
                    strokeCap   = android.graphics.Paint.Cap.ROUND
                    shader      = android.graphics.SweepGradient(
                        arcCX, arcCenterY,
                        intArrayOf(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.argb(200, ar, ag2, ab2),
                            android.graphics.Color.argb(220, ar, ag2, ab2),
                            android.graphics.Color.argb(200, ar, ag2, ab2),
                            android.graphics.Color.TRANSPARENT
                        ),
                        floatArrayOf(0.25f, 0.40f, 0.50f, 0.60f, 0.75f)
                    )
                }
                c.drawArc(arcRect, arcAngleStart, sweep, false, aPaint)

                // Bolt at nadir
                if (boltStyle != "None") {
                    val bCX  = arcCX
                    val bCY  = arcCenterY + arcR + boltOffsetY.coerceIn(-1f, 1f) * arcR * 0.5f
                    val bs   = pctFontSz * 0.22f * fontSz.coerceIn(0.3f, 2.5f)
                    val bPath = android.graphics.Path().apply {
                        moveTo(bCX + bs * 0.35f, bCY - bs)
                        lineTo(bCX - bs * 0.10f, bCY - bs * 0.05f)
                        lineTo(bCX + bs * 0.12f, bCY - bs * 0.05f)
                        lineTo(bCX - bs * 0.35f, bCY + bs)
                        lineTo(bCX + bs * 0.10f, bCY + bs * 0.05f)
                        lineTo(bCX - bs * 0.12f, bCY + bs * 0.05f)
                        close()
                    }
                    val bPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        this.style  = if (boltStyle == "Outline") android.graphics.Paint.Style.STROKE else android.graphics.Paint.Style.FILL
                        strokeWidth = strokeW * 0.5f
                        color       = numCol
                    }
                    c.drawPath(bPath, bPaint)
                }
            }

            // ── Bottom large arc — only top sliver visible ────────────────
            if (showBranding) {
                val bArcR  = w * 0.58f
                val bArcCY = h + bArcR * 0.28f
                val bArcPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.style  = android.graphics.Paint.Style.STROKE
                    strokeWidth = arcStroke.coerceIn(1f, 16f) * density
                    strokeCap   = android.graphics.Paint.Cap.ROUND
                    shader      = android.graphics.SweepGradient(
                        brandCX, bArcCY,
                        intArrayOf(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.argb(120, ar, ag2, ab2),
                            android.graphics.Color.argb(190, ar, ag2, ab2),
                            android.graphics.Color.argb(120, ar, ag2, ab2),
                            android.graphics.Color.TRANSPARENT
                        ),
                        floatArrayOf(0.30f, 0.43f, 0.50f, 0.57f, 0.70f)
                    )
                }
                c.drawArc(
                    android.graphics.RectF(brandCX - bArcR, bArcCY - bArcR, brandCX + bArcR, bArcCY + bArcR),
                    205f, 130f, false, bArcPaint
                )
            }

            // ── TurboPower branding ───────────────────────────────────────
            if (showBranding) {
                val bFontSz = w * 0.040f * fontSz.coerceIn(0.3f, 2.5f)
                val bCapY   = brandY - bFontSz * 0.62f
                val bPaint  = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textSize      = bFontSz
                    textAlign     = android.graphics.Paint.Align.LEFT
                    typeface      = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    color         = android.graphics.Color.argb(210, tr, tg, tb)
                    letterSpacing = 0.04f
                }
                val bW      = bPaint.measureText(brandingText)
                val bIconSz = bFontSz * 0.38f
                val bIconX  = brandCX - bW / 2f - bIconSz * 1.6f

                val bIconPath = android.graphics.Path().apply {
                    moveTo(bIconX + bIconSz * 0.32f, bCapY - bIconSz)
                    lineTo(bIconX - bIconSz * 0.10f, bCapY - bIconSz * 0.05f)
                    lineTo(bIconX + bIconSz * 0.12f, bCapY - bIconSz * 0.05f)
                    lineTo(bIconX - bIconSz * 0.32f, bCapY + bIconSz)
                    lineTo(bIconX + bIconSz * 0.10f, bCapY + bIconSz * 0.05f)
                    lineTo(bIconX - bIconSz * 0.12f, bCapY + bIconSz * 0.05f)
                    close()
                }
                val bIconPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = android.graphics.Paint.Style.FILL
                    color      = android.graphics.Color.argb(210, tr, tg, tb)
                }
                c.drawPath(bIconPath, bIconPaint)
                c.drawText(brandingText, brandCX - bW / 2f + bIconSz * 0.40f, brandY, bPaint)
            }
        }
    }
}
@Composable
private fun WPPreview() {
    Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "Windows Phone\nScreensaver Preview\ncoming in full app preview",
            color = Color.White.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

// ─── SCREENSAVER ─────────────────────────────────────────────────────────────
@Composable
fun ScreensaverScreen(navController: NavController) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    // Theme list — renamed legacy + 2 new specialty
    data class ThemeEntry(val key: String, val label: String, val badge: String, val accent: Color)
    val themes = listOf(
        ThemeEntry("Matrix Rain",       "Matrix Rain",       "01", MaterialTheme.colorScheme.primary),
        ThemeEntry("Floating Orbs",     "Floating Orbs",     "OR", MaterialTheme.colorScheme.tertiary),
        ThemeEntry("Deep Space",        "Deep Space",        "DS", MaterialTheme.colorScheme.secondary),
        ThemeEntry("Ocean Wave",        "Ocean Wave",        "OW", MaterialTheme.colorScheme.primary),
        ThemeEntry("Moto Screen Saver", "Moto Screen Saver", "MS", MaterialTheme.colorScheme.tertiary),
        ThemeEntry("Windows Phone",     "Windows Phone",     "WP", MaterialTheme.colorScheme.secondary)
    )

    // ── Global prefs ─────────────────────────────────────────────────────────
    val savedTheme       by AppPreferences.get(AppPreferences.SCREENSAVER_THEME, "Moto Screen Saver").collectAsState("Moto Screen Saver")
    val savedColor       by AppPreferences.get(AppPreferences.SCREENSAVER_COLOR, "#FFFFFF").collectAsState("#FFFFFF")
    val savedSize        by AppPreferences.get(AppPreferences.SCREENSAVER_SIZE, 1.0f).collectAsState(1.0f)
    val savedClockStyle  by AppPreferences.get(AppPreferences.SCREENSAVER_CLOCK_STYLE, "Digital").collectAsState("Digital")
    val savedClockColor  by AppPreferences.get(AppPreferences.SCREENSAVER_CLOCK_COLOR, "#FFFFFF").collectAsState("#FFFFFF")
    val savedShowBattery by AppPreferences.get(AppPreferences.SCREENSAVER_SHOW_BATTERY, false).collectAsState(false)
    val savedShowDate    by AppPreferences.get(AppPreferences.SCREENSAVER_SHOW_DATE, true).collectAsState(true)
    val savedBurnIn      by AppPreferences.get(AppPreferences.SCREENSAVER_BURN_IN_ENABLED, true).collectAsState(true)
    val savedBurnInSec   by AppPreferences.get(AppPreferences.SCREENSAVER_BURN_IN_INTERVAL, 30).collectAsState(30)
    val savedMoveEnabled by AppPreferences.get(AppPreferences.SCREENSAVER_MOVE_ENABLED, true).collectAsState(true)
    val savedMoveSpeed   by AppPreferences.get(AppPreferences.SCREENSAVER_MOVE_SPEED, 3).collectAsState(3)
    val savedFadeDur     by AppPreferences.get(AppPreferences.SCREENSAVER_FADE_DURATION, 0).collectAsState(0)

    // ── Moto prefs ───────────────────────────────────────────────────────────
    val motoGlowColor    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_COLOR,         "#CC0077AA").collectAsState("#CC0077AA")
    val motoTextColor    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_TEXT_COLOR,         "#FFFFFF").collectAsState("#FFFFFF")
    val motoArcColor     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_COLOR,          "#CC0077AA").collectAsState("#CC0077AA")
    val motoBrandingText by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BRANDING_TEXT,      "TurboPower").collectAsState("TurboPower")
    val motoShowBranding by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SHOW_BRANDING,      true).collectAsState(true)
    val motoShowArc      by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SHOW_ARC,           true).collectAsState(true)
    val motoGlowSize     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_SIZE,          1.0f).collectAsState(1.0f)
    val motoPulseSpeed   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_PULSE_SPEED,        1.0f).collectAsState(1.0f)
    val motoBgColor      by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BG_COLOR,           "#000000").collectAsState("#000000")
    val motoFontSize     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_FONT_SIZE,          1.0f).collectAsState(1.0f)
    val motoUseRealPct   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_USE_REAL_PCT,       true).collectAsState(true)
    val motoCustomPct    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_CUSTOM_PCT,         75).collectAsState(75)
    val motoArcProgress  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_PROGRESS,       true).collectAsState(true)
    val motoGlowLayers   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_LAYERS,        3).collectAsState(3)
    // New granular Moto prefs
    val motoNumFontWeight  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_FONT_WEIGHT,  "Thin").collectAsState("Thin")
    val motoNumLetterSpc   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_LETTER_SPC,   -0.02f).collectAsState(-0.02f)
    val motoArcGapMult     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_GAP_MULT,     0.55f).collectAsState(0.55f)
    val motoArcRadiusMult  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_RADIUS_MULT,  0.36f).collectAsState(0.36f)
    val motoBoltSizeMult   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BOLT_SIZE_MULT,   0.46f).collectAsState(0.46f)
    val motoBoltOffsetY    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BOLT_OFFSET_Y,    0.30f).collectAsState(0.30f)
    val motoBrandingOffset by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BRANDING_OFFSET_Y,0.91f).collectAsState(0.91f)
    val motoNumOpacity     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_COLOR_OPACITY,1.0f).collectAsState(1.0f)
    val motoArcAngleStart  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_ANGLE_START,  25f).collectAsState(25f)
    val motoArcAngleSweep  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_ANGLE_SWEEP,  130f).collectAsState(130f)
    val motoSuffixSizeMult by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SUFFIX_SIZE_MULT, 0.55f).collectAsState(0.55f)
    val motoGlowIntensity by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_INTENSITY,    1.0f).collectAsState(1.0f)
    val motoGlowShape    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_SHAPE,         "Circle").collectAsState("Circle")
    val motoSecondaryGlow by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SECONDARY_GLOW,   false).collectAsState(false)
    val motoSecondaryColor by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SECONDARY_COLOR, "#CC AA0066").collectAsState("#CC AA0066")
    val motoBgVignette   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BG_VIGNETTE,        true).collectAsState(true)
    val motoBoltStyle    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BOLT_STYLE,         "Filled").collectAsState("Filled")
    val motoPctSuffix    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_PCT_SUFFIX_STYLE,   "%").collectAsState("%")
    val motoShowChargTxt by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_SHOW_CHARGING_TEXT, false).collectAsState(false)
    val motoChargingText by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_CHARGING_TEXT,      "Charging").collectAsState("Charging")
    val motoArcStroke    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_STROKE_WIDTH,   4.0f).collectAsState(4.0f)
    val motoAnimStyle    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ANIMATION_STYLE,    "Pulse").collectAsState("Pulse")
    val motoGlowOffsetY    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_OFFSET_Y,        0.44f).collectAsState(0.44f)
    val motoGlowOffsetX    by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_GLOW_OFFSET_X,        0.50f).collectAsState(0.50f)
    val motoNumOffsetX     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_OFFSET_X,         0.50f).collectAsState(0.50f)
    val motoNumOffsetY     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_NUM_OFFSET_Y,         0.40f).collectAsState(0.40f)
    val motoArcOffsetX     by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_OFFSET_X,         0.50f).collectAsState(0.50f)
    val motoArcOffsetYAdj  by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_ARC_OFFSET_Y_ADJ,     0.0f).collectAsState(0.0f)
    val motoBrandOffsetX   by AppPreferences.get(AppPreferences.SCREENSAVER_MOTO_BRANDING_OFFSET_X,    0.50f).collectAsState(0.50f)

    // ── WP prefs ─────────────────────────────────────────────────────────────
    val wpTextColor      by AppPreferences.get(AppPreferences.SCREENSAVER_WP_TEXT_COLOR,      "#FFFFFF").collectAsState("#FFFFFF")
    val wpIs24h          by AppPreferences.get(AppPreferences.SCREENSAVER_WP_IS_24H,          false).collectAsState(false)
    val wpShowDate       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_DATE,       true).collectAsState(true)
    val wpLayout         by AppPreferences.get(AppPreferences.SCREENSAVER_WP_LAYOUT,          "Minimal").collectAsState("Minimal")
    val wpShowWeather    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_WEATHER,    false).collectAsState(false)
    val wpCity           by AppPreferences.get(AppPreferences.SCREENSAVER_WP_CITY,            "My City").collectAsState("My City")
    val wpCondition      by AppPreferences.get(AppPreferences.SCREENSAVER_WP_CONDITION,       "Sunny").collectAsState("Sunny")
    val wpTemperature    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_TEMPERATURE,     "72°F").collectAsState("72°F")
    val wpTempHigh       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_TEMP_HIGH,       "78°").collectAsState("78°")
    val wpTempLow        by AppPreferences.get(AppPreferences.SCREENSAVER_WP_TEMP_LOW,        "61°").collectAsState("61°")
    val wpDay2Name       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DAY2_NAME,       "FRI").collectAsState("FRI")
    val wpDay2High       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DAY2_HIGH,       "75°").collectAsState("75°")
    val wpDay2Low        by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DAY2_LOW,        "60°").collectAsState("60°")
    val wpDay3Name       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DAY3_NAME,       "SAT").collectAsState("SAT")
    val wpDay3High       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DAY3_HIGH,       "73°").collectAsState("73°")
    val wpDay3Low        by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DAY3_LOW,        "59°").collectAsState("59°")
    val wpShowEvents     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_EVENTS,     false).collectAsState(false)
    val wpEventTitle     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_EVENT_TITLE,     "Design workshop").collectAsState("Design workshop")
    val wpEventLocation  by AppPreferences.get(AppPreferences.SCREENSAVER_WP_EVENT_LOCATION,  "Studio A").collectAsState("Studio A")
    val wpEventTime      by AppPreferences.get(AppPreferences.SCREENSAVER_WP_EVENT_TIME,      "All day").collectAsState("All day")
    val wpShowNotif      by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_NOTIF,      false).collectAsState(false)
    val wpShowBattery    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_BATTERY,    false).collectAsState(false)
    val wpPhoneCount     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_PHONE_COUNT,     0).collectAsState(0)
    val wpEmailCount     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_EMAIL_COUNT,     0).collectAsState(0)
    val wpFontSize       by AppPreferences.get(AppPreferences.SCREENSAVER_WP_FONT_SIZE,       1.0f).collectAsState(1.0f)
    val wpShowAlarmIcon  by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_ALARM_ICON, true).collectAsState(true)
    val wpBgColor        by AppPreferences.get(AppPreferences.SCREENSAVER_WP_BG_COLOR,        "#000000").collectAsState("#000000")
    val wpLetterSpacing  by AppPreferences.get(AppPreferences.SCREENSAVER_WP_LETTER_SPACING,  0.0f).collectAsState(0.0f)
    val wpShowSeconds    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_SECONDS,    false).collectAsState(false)
    val wpTimeColor      by AppPreferences.get(AppPreferences.SCREENSAVER_WP_TIME_COLOR,      "").collectAsState("")
    val wpDateOpacity    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DATE_OPACITY,    0.73f).collectAsState(0.73f)
    val wpClockPosition  by AppPreferences.get(AppPreferences.SCREENSAVER_WP_CLOCK_POSITION,  "Left").collectAsState("Left")
    val wpShowSeparator  by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_SEPARATOR,  true).collectAsState(true)
    val wpEvent2Title    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_EVENT2_TITLE,    "").collectAsState("")
    val wpEvent2Time     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_EVENT2_TIME,     "").collectAsState("")
    val wpCompactMode    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_COMPACT_MODE,    false).collectAsState(false)
    val wpAccentColor    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_ACCENT_COLOR,    "#4090FF").collectAsState("#4090FF")
    val wpShowWeekNum    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_SHOW_WEEK_NUMBER,false).collectAsState(false)
    val wpNotifStyle     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_NOTIF_STYLE,     "Numbers").collectAsState("Numbers")
    val wpClockSize      by AppPreferences.get(AppPreferences.SCREENSAVER_WP_CLOCK_SIZE,          1.0f).collectAsState(1.0f)
    val wpClockVertPos   by AppPreferences.get(AppPreferences.SCREENSAVER_WP_CLOCK_VERTICAL_POS,  0.65f).collectAsState(0.65f)
    val wpClockSizeSp    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_CLOCK_SIZE_SP,       0f).collectAsState(0f)
    val wpDateSizeSp     by AppPreferences.get(AppPreferences.SCREENSAVER_WP_DATE_SIZE_SP,        0f).collectAsState(0f)
    val wpWeatherSizeSp  by AppPreferences.get(AppPreferences.SCREENSAVER_WP_WEATHER_SIZE_SP,     0f).collectAsState(0f)
    val wpNotifSizeSp    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_NOTIF_SIZE_SP,       0f).collectAsState(0f)
    val wpPaddingLeft    by AppPreferences.get(AppPreferences.SCREENSAVER_WP_PADDING_LEFT,        0.072f).collectAsState(0.072f)

    var selectedThemeKey by remember { mutableStateOf("Moto Screen Saver") }
    var size      by remember { mutableFloatStateOf(1.0f) }
    var burnInSec by remember { mutableIntStateOf(30) }
    LaunchedEffect(savedTheme)     { selectedThemeKey = savedTheme }
    LaunchedEffect(savedSize)      { size             = savedSize }
    LaunchedEffect(savedBurnInSec) { burnInSec        = savedBurnInSec }

    val isMotoTheme  = selectedThemeKey == "Moto Screen Saver"
    val isWPTheme    = selectedThemeKey == "Windows Phone"
    val isClockTheme = false  // Clock themes removed

    val clockStyles     = listOf("Digital", "Bold", "Minimal", "Retro")
    val burnInIntervals = listOf(15 to "15 s", 30 to "30 s", 60 to "1 min", 120 to "2 min", 300 to "5 min")

    SpectraScaffold(title = "Screensaver", onBack = { navController.popBackStack() }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {

            Spacer(Modifier.height(4.dp))

            // ── Theme Picker ─────────────────────────────────────────────────
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    "Style",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 10.dp)
                )
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding        = PaddingValues(end = 4.dp)
                ) {
                    items(themes) { entry ->
                        ThemeCard(
                            name       = entry.label,
                            badge      = entry.badge,
                            accentColor = entry.accent,
                            isSelected = selectedThemeKey == entry.key,
                            onClick    = {
                                selectedThemeKey = entry.key
                                scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_THEME, entry.key) }
                            }
                        )
                    }
                }
            }

            // ── Fade-in (all themes) ─────────────────────────────────────────
            PetalSettingsSection("Fade In") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Fade Duration", style = MaterialTheme.typography.bodyMedium)
                        Text(if (savedFadeDur == 0) "Off" else "${savedFadeDur}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(2.dp))
                    PetalSlider(value = savedFadeDur.toFloat(), onValueChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_FADE_DURATION, it.toInt()) } },
                        valueRange = 0f..3000f, modifier = Modifier.fillMaxWidth())
                }
            }

            // ── Clock-based themes ───────────────────────────────────────────
            if (isClockTheme) {
                PetalSettingsSection("Clock Style") {
                    SsChipRow("Style", clockStyles, savedClockStyle) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_CLOCK_STYLE, it) } }
                    SpectraColorPickerRow("Clock Color", savedClockColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_CLOCK_COLOR, it) } }
                    PetalToggleRow("Show Date", "Display date line below time", savedShowDate,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_SHOW_DATE, it) } })
                    PetalToggleRow("Show Battery %", "Show device battery level", savedShowBattery,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_SHOW_BATTERY, it) } })
                }
            }

            // ── Non-specialty themes: color + size + protection ──────────────
            if (!isMotoTheme && !isWPTheme) {
                PetalSettingsSection("Color & Size") {
                    SpectraColorPickerRow("Accent Color", savedColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_COLOR, it) } }
                    SsSliderRow("Content Scale", size, 0.5f..3.0f, "${String.format("%.1f", size)}×") {
                        size = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_SIZE, it) }
                    }
                }
                PetalSettingsSection("Movement & Burn-in") {
                    PetalToggleRow("Burn-in Protection", "Periodically shift content to protect OLED panels", savedBurnIn,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_BURN_IN_ENABLED, it) } })
                    if (savedBurnIn) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("Shift Interval", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(burnInIntervals) { (secs, label) ->
                                    PetalFilterChip(
                                        selected = burnInSec == secs,
                                        onClick  = { burnInSec = secs; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_BURN_IN_INTERVAL, secs) } },
                                        label    = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                    PetalToggleRow("Floating Animation", "Content drifts slowly across the screen", savedMoveEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOVE_ENABLED, it) } })
                    if (savedMoveEnabled) {
                        SsSliderRow("Drift Speed", savedMoveSpeed.toFloat(), 1f..10f, "$savedMoveSpeed") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOVE_SPEED, it.toInt()) }
                        }
                    }
                }
            }

            // ════════════════════════════════════════════════════════════════
            // ── MOTO SCREEN SAVER SETTINGS ───────────────────────────────────
            // ════════════════════════════════════════════════════════════════
            if (isMotoTheme) {

                PetalSettingsSection("Animation") {
                    SsChipRow("Style", listOf("Pulse", "Breathe", "Ripple", "Static"), motoAnimStyle) {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ANIMATION_STYLE, it) }
                    }
                    SsSliderRow("Pulse Speed", motoPulseSpeed, 0f..3f, "${String.format("%.1f", motoPulseSpeed)}×") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_PULSE_SPEED, it) }
                    }
                }

                PetalSettingsSection("Glow") {
                    SpectraColorPickerRow("Glow Color", motoGlowColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_COLOR, it) } }
                    SsChipRow("Glow Shape", listOf("Circle", "Oval", "Wide Oval"), motoGlowShape) {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_SHAPE, it) }
                    }
                    SsSliderRow("Glow Size", motoGlowSize, 0.4f..2.0f, "${String.format("%.2f", motoGlowSize)}×") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_SIZE, it) }
                    }
                    SsSliderRow("Glow Intensity", motoGlowIntensity, 0.2f..2.0f, "${String.format("%.2f", motoGlowIntensity)}×") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_INTENSITY, it) }
                    }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text("Glow Layers", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..5).forEach { n ->
                                PetalFilterChip(selected = motoGlowLayers == n,
                                    onClick = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_LAYERS, n) } },
                                    label   = { Text("$n", style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                    }
                    SsSliderRow("Glow X Position", motoGlowOffsetX, 0.0f..1.0f, "${(motoGlowOffsetX * 100).toInt()}% from left") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_OFFSET_X, it) }
                    }
                    SsSliderRow("Glow Y Position", motoGlowOffsetY, 0.10f..0.90f, "${(motoGlowOffsetY * 100).toInt()}% from top") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_GLOW_OFFSET_Y, it) }
                    }
                    PetalToggleRow("Secondary Glow", "Add a second offset glow bloom for depth", motoSecondaryGlow,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_SECONDARY_GLOW, it) } })
                    if (motoSecondaryGlow) {
                        SpectraColorPickerRow("Secondary Glow Color", motoSecondaryColor.replace(" ","")) {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_SECONDARY_COLOR, it) }
                        }
                    }
                }

                PetalSettingsSection("Background") {
                    SpectraColorPickerRow("Background Color", motoBgColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BG_COLOR, it) } }
                    PetalToggleRow("Edge Vignette", "Dark radial vignette around the glow for cinematic look", motoBgVignette,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BG_VIGNETTE, it) } })
                }

                PetalSettingsSection("Number & Battery") {
                    PetalToggleRow("Use Real Battery Level", "Read actual device battery %", motoUseRealPct,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_USE_REAL_PCT, it) } })
                    if (!motoUseRealPct) {
                        SsSliderRow("Preview Percentage", motoCustomPct.toFloat(), 1f..100f, "$motoCustomPct%") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_CUSTOM_PCT, it.toInt()) }
                        }
                    }
                    SsChipRow("Number Font Weight", listOf("Thin", "Light", "Regular", "Bold"), motoNumFontWeight) {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_NUM_FONT_WEIGHT, it) }
                    }
                    SpectraColorPickerRow("Number Color", motoTextColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_TEXT_COLOR, it) } }
                    SsSliderRow("Number Size", motoFontSize, 0.4f..2.5f, "${String.format("%.2f", motoFontSize)}x") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_FONT_SIZE, it) }
                    }
                    SsSliderRow("Number Opacity", motoNumOpacity, 0.1f..1.0f, "${(motoNumOpacity * 100).toInt()}%") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_NUM_COLOR_OPACITY, it) }
                    }
                    SsSliderRow("Number X Position", motoNumOffsetX, 0.0f..1.0f, "${(motoNumOffsetX * 100).toInt()}% from left") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_NUM_OFFSET_X, it) }
                    }
                    SsSliderRow("Number Y Position", motoNumOffsetY, 0.10f..0.90f, "${(motoNumOffsetY * 100).toInt()}% from top") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_NUM_OFFSET_Y, it) }
                    }
                    SsSliderRow("Letter Spacing", motoNumLetterSpc, -0.08f..0.20f, String.format("%.2f", motoNumLetterSpc)) {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_NUM_LETTER_SPC, it) }
                    }
                    SsChipRow("Percentage Suffix", listOf("%", "Percent", "None"), motoPctSuffix) {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_PCT_SUFFIX_STYLE, it) }
                    }
                    SsSliderRow("Suffix Size", motoSuffixSizeMult, 0.2f..1.0f, "${(motoSuffixSizeMult * 100).toInt()}% of number") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_SUFFIX_SIZE_MULT, it) }
                    }
                    PetalToggleRow("Show Charging Label", "Display a custom text above the percentage", motoShowChargTxt,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_SHOW_CHARGING_TEXT, it) } })
                    if (motoShowChargTxt) {
                        SsTextField("Label Text", motoChargingText, "Charging") { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_CHARGING_TEXT, it) } }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                PetalSettingsSection("Arc & Bolt") {
                    PetalToggleRow("Show Arc & Bolt", "Curved progress arc below the percentage with a lightning bolt", motoShowArc,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_SHOW_ARC, it) } })
                    if (motoShowArc) {
                        SpectraColorPickerRow("Arc Color", motoArcColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_COLOR, it) } }
                        PetalToggleRow("Arc Reflects Charge Level", "Arc length equals the battery percentage", motoArcProgress,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_PROGRESS, it) } })
                        SsSliderRow("Arc Stroke Width", motoArcStroke, 1f..16f, "${String.format("%.1f", motoArcStroke)} dp") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_STROKE_WIDTH, it) }
                        }
                        SsSliderRow("Arc Radius", motoArcRadiusMult, 0.12f..0.56f, "${(motoArcRadiusMult * 100).toInt()}% of width") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_RADIUS_MULT, it) }
                        }
                        SsSliderRow("Gap: Number to Arc", motoArcGapMult, 0.0f..1.2f, String.format("%.2f", motoArcGapMult)) {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_GAP_MULT, it) }
                        }
                        SsSliderRow("Arc Start Angle", motoArcAngleStart, 150f..250f, "${motoArcAngleStart.toInt()}°") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_ANGLE_START, it) }
                        }
                        SsSliderRow("Arc Sweep Angle", motoArcAngleSweep, 30f..280f, "${motoArcAngleSweep.toInt()}°") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_ANGLE_SWEEP, it) }
                        }
                        SsChipRow("Bolt Style", listOf("Filled", "Outline", "None"), motoBoltStyle) {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BOLT_STYLE, it) }
                        }
                        SsSliderRow("Bolt Size", motoBoltSizeMult, 0.15f..0.80f, "${(motoBoltSizeMult * 100).toInt()}% of number") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BOLT_SIZE_MULT, it) }
                        }
                        SsSliderRow("Bolt Vertical Offset", motoBoltOffsetY, -1.0f..1.0f, String.format("%.2f", motoBoltOffsetY)) {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BOLT_OFFSET_Y, it) }
                        }
                        SsSliderRow("Arc X Position", motoArcOffsetX, 0.0f..1.0f, "${(motoArcOffsetX * 100).toInt()}% from left") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_OFFSET_X, it) }
                        }
                        SsSliderRow("Arc Y Adjustment", motoArcOffsetYAdj, -0.30f..0.30f, String.format("%+.2f", motoArcOffsetYAdj)) {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_ARC_OFFSET_Y_ADJ, it) }
                        }
                    }
                }

                PetalSettingsSection("Branding") {
                    PetalToggleRow("Show Branding Text", "Brand name shown at the bottom of the screen", motoShowBranding,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_SHOW_BRANDING, it) } })
                    if (motoShowBranding) {
                        SsTextField("Branding Text", motoBrandingText, "TurboPower") { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BRANDING_TEXT, it) } }
                        Spacer(Modifier.height(4.dp))
                        SsSliderRow("Branding X Position", motoBrandOffsetX, 0.0f..1.0f, "${(motoBrandOffsetX * 100).toInt()}% from left") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BRANDING_OFFSET_X, it) }
                        }
                        SsSliderRow("Branding Y Position", motoBrandingOffset, 0.40f..0.99f, "${(motoBrandingOffset * 100).toInt()}% from top") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_MOTO_BRANDING_OFFSET_Y, it) }
                        }
                    }
                }
            }

            // ════════════════════════════════════════════════════════════════
            // ── WINDOWS PHONE SETTINGS ────────────────────────────────────────
            // ════════════════════════════════════════════════════════════════
            if (isWPTheme) {

                PetalSettingsSection("Layout & Style") {
                    SsChipRow("Layout", listOf("Minimal", "Full"), wpLayout) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_LAYOUT, it) } }
                    SsChipRow("Clock Alignment", listOf("Left", "Center"), wpClockPosition) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_CLOCK_POSITION, it) } }
                    SsSliderRow("Clock Vertical Position", wpClockVertPos, 0.35f..0.90f, "${(wpClockVertPos * 100).toInt()}% down screen") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_CLOCK_VERTICAL_POS, it) }
                    }
                    SsSliderRow("Left Margin", wpPaddingLeft, 0.0f..0.20f, "${(wpPaddingLeft * 100).toInt()}% of screen width") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_PADDING_LEFT, it) }
                    }
                    PetalToggleRow("Compact Spacing", "Tighter line spacing between elements", wpCompactMode,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_COMPACT_MODE, it) } })
                }

                PetalSettingsSection("Colors & Font") {
                    SpectraColorPickerRow("Global Text Color", wpTextColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_TEXT_COLOR, it) } }
                    SpectraColorPickerRow("Clock Digits Color", wpTimeColor.ifEmpty { "#FFFFFF" }) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_TIME_COLOR, it) } }
                    SpectraColorPickerRow("Background Color", wpBgColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_BG_COLOR, it) } }
                    SpectraColorPickerRow("Accent Color", wpAccentColor) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_ACCENT_COLOR, it) } }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text("Font: Segoe WP (Authentic Windows Phone)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    SsSliderRow("Global Font Scale", wpFontSize, 0.4f..3.0f, "${String.format("%.2f", wpFontSize)}x") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_FONT_SIZE, it) }
                    }
                    SsSliderRow("Letter Spacing", wpLetterSpacing, -0.05f..0.20f, "${String.format("%.2f", wpLetterSpacing)}") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_LETTER_SPACING, it) }
                    }
                }

                PetalSettingsSection("Text Sizes — 0 = auto") {
                    SsSliderRow(
                        "Clock Size (sp)",
                        wpClockSizeSp, 0f..200f,
                        if (wpClockSizeSp <= 0f) "Auto" else "${wpClockSizeSp.toInt()} sp"
                    ) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_CLOCK_SIZE_SP, it) } }
                    SsSliderRow("Clock Multiplier", wpClockSize, 0.4f..3.0f, "${String.format("%.1f", wpClockSize)}x") {
                        scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_CLOCK_SIZE, it) }
                    }
                    SsSliderRow(
                        "Date Size (sp)",
                        wpDateSizeSp, 0f..60f,
                        if (wpDateSizeSp <= 0f) "Auto" else "${wpDateSizeSp.toInt()} sp"
                    ) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DATE_SIZE_SP, it) } }
                    SsSliderRow(
                        "Weather Text Size (sp)",
                        wpWeatherSizeSp, 0f..50f,
                        if (wpWeatherSizeSp <= 0f) "Auto" else "${wpWeatherSizeSp.toInt()} sp"
                    ) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_WEATHER_SIZE_SP, it) } }
                    SsSliderRow(
                        "Notification Size (sp)",
                        wpNotifSizeSp, 0f..40f,
                        if (wpNotifSizeSp <= 0f) "Auto" else "${wpNotifSizeSp.toInt()} sp"
                    ) { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_NOTIF_SIZE_SP, it) } }
                }

                PetalSettingsSection("Clock") {
                    PetalToggleRow("24-Hour Time", "Use 24-hour format instead of 12-hour AM/PM", wpIs24h,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_IS_24H, it) } })
                    PetalToggleRow("Show Seconds", "Display HH:MM:SS", wpShowSeconds,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_SECONDS, it) } })
                    PetalToggleRow("Show Alarm Icon", "Superscript alarm indicator next to the time", wpShowAlarmIcon,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_ALARM_ICON, it) } })
                }

                PetalSettingsSection("Date") {
                    PetalToggleRow("Show Date", "Display day of week and calendar date", wpShowDate,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_DATE, it) } })
                    if (wpShowDate) {
                        SsSliderRow("Date Opacity", wpDateOpacity, 0.2f..1.0f, "${(wpDateOpacity * 100).toInt()}%") {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DATE_OPACITY, it) }
                        }
                        PetalToggleRow("Show Week Number", "Append 'W42' week number to the date line", wpShowWeekNum,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_WEEK_NUMBER, it) } })
                    }
                }

                PetalSettingsSection("Weather") {
                    PetalToggleRow("Show Weather Block", "Requires Full layout — appears above the clock", wpShowWeather,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_WEATHER, it) } })
                    if (wpShowWeather) {
                        PetalToggleRow("Show Divider Line", "Horizontal separator between weather and clock", wpShowSeparator,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_SEPARATOR, it) } })
                        Column(Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                            SsTextField("City Name",          wpCity,        "Bellevue")    { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_CITY, it) } }
                            SsTextField("Condition",          wpCondition,   "Light rain")  { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_CONDITION, it) } }
                            SsTextField("Current Temperature",wpTemperature, "56°F")        { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_TEMPERATURE, it) } }
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                var h by remember(wpTempHigh) { mutableStateOf(wpTempHigh) }
                                OutlinedTextField(value = h, onValueChange = { h = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_TEMP_HIGH, it) } },
                                    label = { Text("High") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                                var l by remember(wpTempLow) { mutableStateOf(wpTempLow) }
                                OutlinedTextField(value = l, onValueChange = { l = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_TEMP_LOW, it) } },
                                    label = { Text("Low") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                            }
                            Text("Forecast Day 2", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                var n by remember(wpDay2Name) { mutableStateOf(wpDay2Name) }
                                OutlinedTextField(value = n, onValueChange = { n = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DAY2_NAME, it) } }, label = { Text("Label") }, placeholder = { Text("FRI") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                                var h by remember(wpDay2High) { mutableStateOf(wpDay2High) }
                                OutlinedTextField(value = h, onValueChange = { h = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DAY2_HIGH, it) } }, label = { Text("High") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                                var l by remember(wpDay2Low) { mutableStateOf(wpDay2Low) }
                                OutlinedTextField(value = l, onValueChange = { l = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DAY2_LOW, it) } }, label = { Text("Low") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                            }
                            Text("Forecast Day 3", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp))
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                var n by remember(wpDay3Name) { mutableStateOf(wpDay3Name) }
                                OutlinedTextField(value = n, onValueChange = { n = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DAY3_NAME, it) } }, label = { Text("Label") }, placeholder = { Text("SAT") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                                var h by remember(wpDay3High) { mutableStateOf(wpDay3High) }
                                OutlinedTextField(value = h, onValueChange = { h = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DAY3_HIGH, it) } }, label = { Text("High") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                                var l by remember(wpDay3Low) { mutableStateOf(wpDay3Low) }
                                OutlinedTextField(value = l, onValueChange = { l = it; scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_DAY3_LOW, it) } }, label = { Text("Low") }, modifier = Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large)
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                PetalSettingsSection("Calendar Events") {
                    PetalToggleRow("Show Events", "Display upcoming calendar entries below the clock", wpShowEvents,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_EVENTS, it) } })
                    if (wpShowEvents) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text("Event 1", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
                            SsTextField("Title",         wpEventTitle,    "Design workshop") { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_EVENT_TITLE, it) } }
                            SsTextField("Location",      wpEventLocation, "Studio A")        { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_EVENT_LOCATION, it) } }
                            SsTextField("Time / Duration", wpEventTime,  "All day")          { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_EVENT_TIME, it) } }
                            Text("Event 2", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 10.dp))
                            SsTextField("Title",           wpEvent2Title, "Team standup")     { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_EVENT2_TITLE, it) } }
                            SsTextField("Time / Duration", wpEvent2Time, "10:00 AM")          { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_EVENT2_TIME, it) } }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                PetalSettingsSection("Notifications & Battery") {
                    PetalToggleRow("Show Battery", "Drawn battery icon with charge level and percentage", wpShowBattery,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_BATTERY, it) } })
                    PetalToggleRow("Show Notification Counts", "Phone and email counts at the bottom", wpShowNotif,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_SHOW_NOTIF, it) } })
                    if (wpShowNotif) {
                        SsChipRow("Display Style", listOf("Numbers", "Icons", "Both"), wpNotifStyle) {
                            scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_NOTIF_STYLE, it) }
                        }
                        SsSliderRow("Missed Calls",  wpPhoneCount.toFloat(), 0f..99f, "$wpPhoneCount") { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_PHONE_COUNT, it.toInt()) } }
                        SsSliderRow("Unread Emails", wpEmailCount.toFloat(), 0f..99f, "$wpEmailCount") { scope.launch { AppPreferences.set(AppPreferences.SCREENSAVER_WP_EMAIL_COUNT, it.toInt()) } }
                    }
                }
            }

            // ── Preview & Settings buttons ────────────────────────────────────
            var showPreview by remember { mutableStateOf(false) }
            if (showPreview) {
                ScreensaverPreviewDialog(
                    selectedThemeKey = selectedThemeKey,
                    onDismiss = { showPreview = false }
                )
            }
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 6.dp)) {
                PetalButton(
                    onClick  = { showPreview = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape    = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview Screensaver", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(8.dp))
                PetalOutlinedButton(
                    onClick  = { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape    = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("System Screensaver Settings")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ─── AUTO REBOOT ─────────────────────────────────────────────────────────────
@Composable
