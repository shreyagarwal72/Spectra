// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.HeaderActionIcon
import com.coolappstore.spectra.ui.m3e.SpectraScaffold

const val REVIEWS_URL = "https://github.com/shreyagarwal72/Spectra/discussions"

@Composable
fun ReviewsWebViewScreen(navController: NavController) {
    val context = LocalContext.current

    SpectraScaffold(
        title = "Community & Reviews",
        subtitle = "Spectra on GitHub",
        pageKey = "reviews_webview",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Open in browser",
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(REVIEWS_URL))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
            )
        },
    ) { padding ->
        AndroidView(
            factory = {
                WebView(it).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    loadUrl(REVIEWS_URL)
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
        )
    }
}
