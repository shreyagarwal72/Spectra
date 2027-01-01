// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController

/** Root theme for COUI screens. COUI's dark page background is already pure black (AMOLED). */
@Composable
fun CouiSpectraTheme(darkTheme: Boolean, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val controller = remember(darkTheme, dynamicColor) {
        ThemeController(
            colorSchemeMode = if (dynamicColor) ColorSchemeMode.MonetSystem else ColorSchemeMode.System,
            isDark = darkTheme,
        )
    }
    COUITheme(controller = controller, content = content)
}
