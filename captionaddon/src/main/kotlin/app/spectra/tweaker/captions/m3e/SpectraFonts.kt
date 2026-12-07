// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalTextApi::class)

package app.spectra.tweaker.captions.m3e

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.spectra.tweaker.captions.R
import java.util.Locale

enum class AppFont(val label: String) {
    SPECTRA("Google Sans Flex"),
    NUNITO("Nunito"),
    SYSTEM("System");

    companion object {
        fun fromName(name: String?): AppFont = when (name?.trim()?.uppercase()) {
            "NUNITO" -> NUNITO
            "SYSTEM", "DEFAULT" -> SYSTEM
            else -> SPECTRA
        }
    }
}

enum class GSFlexPreset(val label: String) {
    SIGNATURE("Expressive"),
    NEO("Neo"),
    COMPACT("Impact"),
    AIRY("Airy");

    companion object {
        fun fromName(name: String?): GSFlexPreset = when (name?.trim()?.uppercase()) {
            "NEO" -> NEO
            "COMPACT", "IMPACT" -> COMPACT
            "AIRY" -> AIRY
            else -> SIGNATURE
        }
    }
}

@OptIn(ExperimentalTextApi::class)
data class FontAxes(
    val weight: Float = 450f,
    val width: Float = 100f,
    val opsz: Float = 16f,
    val grade: Float = 0f,
    val slant: Float = 0f,
    val roundness: Float = 0f,
) {
    fun clamped(): FontAxes = FontAxes(
        weight = weight.coerceIn(100f, 1000f),
        width = width.coerceIn(25f, 150f),
        opsz = opsz.coerceIn(6f, 72f),
        grade = grade.coerceIn(-200f, 200f),
        slant = slant.coerceIn(-10f, 0f),
        roundness = roundness.coerceIn(0f, 100f),
    )

    fun toVariationSettings(overrideWeight: Int? = null, overrideOpsz: Float? = null): FontVariation.Settings {
        val c = clamped()
        val w = (overrideWeight ?: c.weight.toInt()).coerceIn(100, 1000)
        val op = (overrideOpsz ?: c.opsz).coerceIn(6f, 72f)
        return FontVariation.Settings(
            FontVariation.weight(w),
            FontVariation.width(c.width),
            FontVariation.Setting("opsz", op),
            FontVariation.grade(c.grade.toInt()),
            FontVariation.slant(c.slant),
            FontVariation.Setting("ROND", c.roundness),
        )
    }

    fun formatLabel(): String = String.format(Locale.US, "w%.0f · wd%.0f · r%.0f%%", weight, width, roundness)
}

object VariableFontFactory {
    const val FLEX_FEATURES = "kern, liga, calt, ccmp"

    private val SIGNATURE_DEFAULT = Triple(
        FontAxes(950f, 85f, 30f, 0f, 0f, 100f),
        FontAxes(700f, 115f, 32f, 0f, 0f, 60f),
        FontAxes(450f, 100f, 16f, 20f, 0f, 0f),
    )

    fun getPresetFontAxes(preset: GSFlexPreset): Triple<FontAxes, FontAxes, FontAxes> = when (preset) {
        GSFlexPreset.SIGNATURE -> SIGNATURE_DEFAULT
        GSFlexPreset.NEO -> Triple(
            FontAxes(800f, 125f, 72f, 0f, 0f, 0f),
            FontAxes(600f, 100f, 32f, 0f, 0f, 0f),
            FontAxes(400f, 95f, 16f, 10f, 0f, 0f),
        )
        GSFlexPreset.COMPACT -> Triple(
            FontAxes(900f, 75f, 30f, 0f, 0f, 30f),
            FontAxes(800f, 85f, 32f, 50f, 0f, 20f),
            FontAxes(500f, 90f, 16f, 30f, 0f, 10f),
        )
        GSFlexPreset.AIRY -> Triple(
            FontAxes(350f, 125f, 72f, 0f, 0f, 100f),
            FontAxes(500f, 118f, 32f, 0f, 0f, 100f),
            FontAxes(400f, 108f, 16f, 0f, 0f, 50f),
        )
    }

    fun flexFamily(axes: FontAxes, opsz: Float): FontFamily = try {
        FontFamily((100..1000 step 50).map { w ->
            Font(
                resId = R.font.google_sans_flex_variable,
                weight = FontWeight(w),
                style = FontStyle.Normal,
                variationSettings = axes.toVariationSettings(overrideWeight = w, overrideOpsz = opsz),
            )
        })
    } catch (_: Throwable) {
        FontFamily.Default
    }

    val NunitoFontFamily: FontFamily = try {
        FontFamily((100..1000 step 50).map { w ->
            Font(
                resId = R.font.nunito_variable,
                weight = FontWeight(w),
                style = FontStyle.Normal,
                variationSettings = FontVariation.Settings(FontVariation.weight(w)),
            )
        })
    } catch (_: Throwable) {
        FontFamily.Default
    }

    fun createTypography(appFont: AppFont, preset: GSFlexPreset): Typography = when (appFont) {
        AppFont.SPECTRA -> createGsFlexTypography(preset)
        AppFont.NUNITO -> createNunitoTypography()
        AppFont.SYSTEM -> createBasicTypography(FontFamily.Default)
    }

    fun createGsFlexTypography(preset: GSFlexPreset): Typography {
        val (d, h, b) = getPresetFontAxes(preset)
        fun style(a: FontAxes, weight: Float, size: Int, line: Int, spacing: Float): TextStyle {
            val w = weight.coerceIn(100f, 1000f).toInt()
            return TextStyle(
                fontFamily = flexFamily(a, size.toFloat()),
                fontWeight = FontWeight(w),
                fontSynthesis = FontSynthesis.None,
                fontFeatureSettings = FLEX_FEATURES,
                fontSize = size.sp,
                lineHeight = line.sp,
                letterSpacing = spacing.sp,
            )
        }
        val label = b.weight + 150f
        return Typography(
            displayLarge = style(d, d.weight, 57, 64, -0.25f),
            displayMedium = style(d, d.weight, 45, 52, 0f),
            displaySmall = style(d, d.weight, 36, 44, 0f),
            headlineLarge = style(h, h.weight, 32, 40, 0f),
            headlineMedium = style(h, h.weight, 28, 36, 0f),
            headlineSmall = style(h, h.weight, 24, 32, 0f),
            titleLarge = style(h, h.weight, 22, 28, 0f),
            titleMedium = style(h, h.weight, 16, 24, 0.15f),
            titleSmall = style(h, h.weight, 14, 20, 0.1f),
            bodyLarge = style(b, b.weight, 16, 24, 0.5f),
            bodyMedium = style(b, b.weight, 14, 20, 0.25f),
            bodySmall = style(b, b.weight, 12, 16, 0.4f),
            labelLarge = style(b, label, 14, 20, 0.1f),
            labelMedium = style(b, label, 12, 16, 0.5f),
            labelSmall = style(b, label, 11, 16, 0.5f),
        )
    }

    fun createNunitoTypography(baseWeight: Int = 400): Typography {
        val base = baseWeight.coerceIn(100, 1000)
        val headlineW = (base + 200).coerceIn(100, 1000)
        val titleW = (base + 300).coerceIn(100, 1000)
        val bodyW = (base + 50).coerceIn(100, 1000)
        val labelW = (base + 300).coerceIn(100, 1000)
        fun s(w: Int, sz: Int, lh: Int, sp: Float) = TextStyle(
            fontFamily = NunitoFontFamily,
            fontWeight = FontWeight(w),
            fontSynthesis = FontSynthesis.None,
            fontFeatureSettings = FLEX_FEATURES,
            fontSize = sz.sp,
            lineHeight = lh.sp,
            letterSpacing = sp.sp,
        )
        return Typography(
            displayLarge = s(base, 57, 64, -0.25f),
            displayMedium = s(base, 45, 52, 0f),
            displaySmall = s(base, 36, 44, 0f),
            headlineLarge = s(headlineW, 32, 40, 0f),
            headlineMedium = s(headlineW, 28, 36, 0f),
            headlineSmall = s(headlineW, 24, 32, 0f),
            titleLarge = s(titleW, 22, 28, 0f),
            titleMedium = s(titleW, 16, 24, 0.15f),
            titleSmall = s(titleW, 14, 20, 0.1f),
            bodyLarge = s(bodyW, 16, 24, 0.5f),
            bodyMedium = s(bodyW, 14, 20, 0.25f),
            bodySmall = s(bodyW, 12, 16, 0.4f),
            labelLarge = s(labelW, 14, 20, 0.1f),
            labelMedium = s(labelW, 12, 16, 0.5f),
            labelSmall = s(labelW, 11, 16, 0.5f),
        )
    }

    fun createBasicTypography(fontFamily: FontFamily): Typography = Typography(
        displayLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = (-0.25).sp),
        displayMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = 45.sp, lineHeight = 52.sp),
        displaySmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = 36.sp, lineHeight = 44.sp),
        headlineLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
        headlineSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
        titleSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
        bodyLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
        bodyMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
        bodySmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
        labelLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
        labelSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    )
}
