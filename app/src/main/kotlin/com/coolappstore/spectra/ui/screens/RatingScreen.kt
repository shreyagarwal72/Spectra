// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController

private const val FEEDBACK_URL = "https://github.com/shreyagarwal72/Spectra/issues"

@Composable
fun RatingScreen(navController: NavController) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(FEEDBACK_URL))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        navController.popBackStack()
    }
}
