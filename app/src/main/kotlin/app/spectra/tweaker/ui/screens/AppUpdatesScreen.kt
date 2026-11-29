// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.spectra.tweaker.features.appupdater.AppUpdaterHelper
import app.spectra.tweaker.features.appupdater.AppUpdatesViewModel
import app.spectra.tweaker.features.appupdater.UpdateResult
import app.spectra.tweaker.features.appupdater.domain.ApkInstallerHelper
import app.spectra.tweaker.features.appupdater.domain.InstallMode
import app.spectra.tweaker.features.appupdater.domain.InstallResult
import app.spectra.tweaker.ui.m3e.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun AppUpdatesScreen(
    navController: NavController,
    viewModel: AppUpdatesViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isChecking by remember { mutableStateOf(false) }
    var selfUpdate by remember { mutableStateOf<UpdateResult?>(null) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var isDownloading by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var stableOnly by remember { mutableStateOf(true) }
    var ignoredApps by remember { mutableStateOf(setOf<String>()) }

    fun checkUpdates() {
        isChecking = true
        statusText = "Checking latest releases..."
        scope.launch {
            val res = AppUpdaterHelper.checkSelfUpdate(context, stableOnly = stableOnly)
            selfUpdate = res
            isChecking = false
            statusText = if (res?.hasUpdate == true) "New update ready!" else "All apps up to date"
        }
    }

    LaunchedEffect(Unit) {
        checkUpdates()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "App Updates",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { checkUpdates() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Overview Card
            item {
                PetalGroupContainerCard(position = PetalGroupPosition.STANDALONE) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdateAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "Spectra Update Center",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = statusText ?: "Ready",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isDownloading) {
                            Spacer(Modifier.height(16.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // Stable Releases Toggle
            item {
                PetalRowGroup {
                    toggle(
                        title = "Stable Releases Only",
                        subtitle = "Hide alpha, beta, and nightly pre-releases",
                        icon = Icons.Rounded.Verified,
                        checked = stableOnly,
                        onCheckedChange = {
                            stableOnly = it
                            checkUpdates()
                        }
                    )
                }
            }

            // Update Available Card
            item {
                val update = selfUpdate
                if (update != null && update.hasUpdate && !ignoredApps.contains(update.packageName)) {
                    PetalGroupContainerCard(position = PetalGroupPosition.STANDALONE) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${update.appName} v${update.latestVersion}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Installed: v${update.installedVersion}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "UPDATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!update.releaseBody.isNullOrBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = update.releaseBody.take(280) + if (update.releaseBody.length > 280) "..." else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PetalButton(
                                    onClick = {
                                        if (isDownloading) return@PetalButton
                                        isDownloading = true
                                        statusText = "Downloading update..."
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val cacheDir = context.externalCacheDir ?: context.cacheDir
                                                val file = File(cacheDir, "Spectra-update.apk")
                                                val conn = (URL(update.downloadUrl).openConnection() as HttpURLConnection).apply {
                                                    connectTimeout = 15_000
                                                    readTimeout = 20_000
                                                    setRequestProperty("User-Agent", "Spectra-App/1.0")
                                                }
                                                val total = conn.contentLength
                                                conn.inputStream.use { input ->
                                                    FileOutputStream(file).use { output ->
                                                        val buf = ByteArray(4096)
                                                        var count: Int
                                                        var downloaded = 0L
                                                        while (input.read(buf).also { count = it } != -1) {
                                                            downloaded += count
                                                            if (total > 0) downloadProgress = downloaded.toFloat() / total
                                                            output.write(buf, 0, count)
                                                        }
                                                    }
                                                }

                                                // Verify checksum if present
                                                if (!update.sha256Digest.isNullOrBlank()) {
                                                    val valid = AppUpdaterHelper.verifySha256(file, update.sha256Digest)
                                                    if (!valid) {
                                                        file.delete()
                                                        withContext(Dispatchers.Main) {
                                                            Toast.makeText(context, "SHA-256 Checksum Mismatch!", Toast.LENGTH_LONG).show()
                                                            isDownloading = false
                                                        }
                                                        return@launch
                                                    }
                                                }

                                                withContext(Dispatchers.Main) {
                                                    statusText = "Installing..."
                                                }

                                                val res = ApkInstallerHelper.install(context, file)
                                                withContext(Dispatchers.Main) {
                                                    isDownloading = false
                                                    statusText = when (res) {
                                                        is InstallResult.Success -> "Installation successful!"
                                                        is InstallResult.Failed -> "Install failed: ${res.reason}"
                                                        is InstallResult.PendingUserConfirmation -> "Confirm installation in system prompt"
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) {
                                                    isDownloading = false
                                                    statusText = "Error: ${e.message}"
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Download & Install")
                                }

                                PetalTonalButton(
                                    onClick = {
                                        ignoredApps = ignoredApps + update.packageName
                                    }
                                ) {
                                    Text("Ignore")
                                }
                            }
                        }
                    }
                } else if (!isChecking) {
                    PetalGroupContainerCard(position = PetalGroupPosition.STANDALONE) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Everything is up to date",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Spectra v${selfUpdate?.installedVersion ?: "1.0"} is running the latest release",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
