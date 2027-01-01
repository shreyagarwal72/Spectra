// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.runtime.compositionLocalOf

/** Opens the "about this tool" sheet for the current page; null on pages that are not tools. */
val LocalToolInfo = compositionLocalOf<(() -> Unit)?> { null }
