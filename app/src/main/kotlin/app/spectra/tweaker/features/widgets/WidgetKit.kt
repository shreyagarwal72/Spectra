// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import app.spectra.tweaker.i18n.trText
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.flow.first

const val EXTRA_WIDGET_ROUTE = "spectra.widget.route"

data class WidgetColors(
    val surface: ColorProvider,
    val onSurface: ColorProvider,
    val muted: ColorProvider,
    val off: ColorProvider,
    val onOff: ColorProvider,
    val on: ColorProvider,
    val onOn: ColorProvider,
)

/** Resolves the light and dark schemes for a config. Also used by the settings preview. */
suspend fun widgetSchemes(context: Context, config: WidgetConfig): Pair<ColorScheme, ColorScheme> {
    var light = dynamicLightColorScheme(context)
    var dark = dynamicDarkColorScheme(context)
    val seed = when (config.colorSource) {
        WidgetColorSource.SYSTEM -> ""
        WidgetColorSource.CUSTOM -> config.customHex
        WidgetColorSource.APP ->
            if (AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true).first()) ""
            else AppPreferences.get(AppPreferences.CUSTOM_PRIMARY_COLOR, "").first()
    }
    val parsed = runCatching { Color(android.graphics.Color.parseColor(seed)) }.getOrNull()
    if (parsed != null) {
        light = light.copy(
            primary = parsed,
            onPrimary = Color.White,
            secondaryContainer = lerp(parsed, Color.White, 0.80f),
            onSecondaryContainer = lerp(parsed, Color.Black, 0.72f),
            surfaceContainer = lerp(parsed, Color.White, 0.93f),
        )
        dark = dark.copy(
            primary = lerp(parsed, Color.White, 0.45f),
            onPrimary = lerp(parsed, Color.Black, 0.70f),
            secondaryContainer = lerp(parsed, Color.Black, 0.60f),
            onSecondaryContainer = lerp(parsed, Color.White, 0.85f),
            surfaceContainer = lerp(parsed, Color.Black, 0.86f),
        )
    }
    if (config.amoled) dark = dark.copy(surfaceContainer = Color.Black)
    return when (config.darkMode) {
        WidgetDarkMode.SYSTEM -> light to dark
        WidgetDarkMode.LIGHT -> light to light
        WidgetDarkMode.DARK -> dark to dark
    }
}

private fun colors(schemes: Pair<ColorScheme, ColorScheme>, opacity: Float): WidgetColors {
    val (l, d) = schemes
    fun pair(pick: (ColorScheme) -> Color) = ColorProvider(day = pick(l), night = pick(d))
    return WidgetColors(
        surface = pair { it.surfaceContainer.copy(alpha = opacity) },
        onSurface = pair { it.onSurface },
        muted = pair { it.onSurfaceVariant },
        off = pair { it.secondaryContainer },
        onOff = pair { it.onSecondaryContainer },
        on = pair { it.primary },
        onOn = pair { it.onPrimary },
    )
}

data class WidgetScope(val context: Context, val config: WidgetConfig, val state: WidgetState, val colors: WidgetColors)

private data class Loaded(val config: WidgetConfig, val state: WidgetState, val colors: WidgetColors)

private suspend fun load(context: Context, widgetId: Int): Loaded {
    val config = WidgetConfigStore.load(context, widgetId)
    return Loaded(config, readWidgetState(context), colors(widgetSchemes(context, config), config.opacity))
}

abstract class SpectraGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    @Composable
    protected abstract fun WidgetScope.Content()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initial = load(context, widgetId)
        provideContent {
            val tick by WidgetRefresher.tick.collectAsState()
            val loaded by produceState(initial, tick) { value = load(context, widgetId) }
            val scope = WidgetScope(context, loaded.config, loaded.state, loaded.colors)
            var modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(scope.colors.surface)
                .cornerRadius(scope.config.cornerRadius.dp)
                .padding(if (scope.config.compact) 6.dp else 12.dp)
            if (scope.config.openAppOnTap) modifier = modifier.clickable(openSpectra(context, "home"))
            Column(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                with(scope) { Content() }
            }
        }
    }
}

fun openSpectra(context: Context, route: String) = actionStartActivity(
    Intent(context, MainActivity::class.java)
        // Distinct data keeps the PendingIntents for different routes from replacing each other.
        .setData(Uri.parse("spectra://widget/$route"))
        .putExtra(EXTRA_WIDGET_ROUTE, route)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
)

@Composable
fun WidgetScope.Label(
    text: String,
    size: Int = 12,
    color: ColorProvider = colors.onSurface,
    bold: Boolean = false,
    modifier: GlanceModifier = GlanceModifier,
) {
    Text(
        text = trText(text),
        modifier = modifier,
        maxLines = 1,
        style = TextStyle(
            color = color,
            fontSize = (size * config.textScale).sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
        ),
    )
}

@DrawableRes
fun shapeDrawable(shape: WidgetShape): Int = when (shape) {
    WidgetShape.PILL -> R.drawable.widget_shape_pill
    WidgetShape.SQUIRCLE -> R.drawable.widget_shape_squircle
    WidgetShape.COOKIE -> R.drawable.widget_shape_cookie
    WidgetShape.FLOWER -> R.drawable.widget_shape_flower
    WidgetShape.CLOVER -> R.drawable.widget_shape_clover
    WidgetShape.GEM -> R.drawable.widget_shape_gem
}

/** Expressive icon button: off is always a pill, on morphs into the chosen shape. */
@Composable
fun WidgetScope.ShapeButton(
    @DrawableRes icon: Int,
    label: String,
    active: Boolean,
    action: androidx.glance.action.Action,
    size: Dp = if (config.compact) 40.dp else 52.dp,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = GlanceModifier.size(size).clickable(action), contentAlignment = Alignment.Center) {
            Image(
                provider = ImageProvider(shapeDrawable(if (active) config.shape else WidgetShape.PILL)),
                contentDescription = null,
                modifier = GlanceModifier.size(size),
                colorFilter = ColorFilter.tint(if (active) colors.on else colors.off),
            )
            Image(
                provider = ImageProvider(icon),
                contentDescription = trText(label),
                modifier = GlanceModifier.size(size / 2),
                colorFilter = ColorFilter.tint(if (active) colors.onOn else colors.onOff),
            )
        }
        if (config.showLabels) Label(label, size = 11, color = colors.muted)
    }
}
