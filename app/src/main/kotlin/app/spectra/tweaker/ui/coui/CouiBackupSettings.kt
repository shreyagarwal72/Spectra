// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.ui.screens.restoreSettings
import app.spectra.tweaker.ui.shared.buildSettingsBackup
import app.spectra.tweaker.utils.PermissionManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CouiBackupSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val text = buildSettingsBackup().toString(2)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                        ?: error("Could not open the file")
                }
            }.onSuccess { toast("Spectra backup saved") }
                .onFailure { toast("Backup failed: ${it.message}") }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                restoreSettings(text)
            }.onSuccess { toast("Settings restored") }
                .onFailure { toast("Restore failed: ${it.message}") }
        }
    }

    CouiSection("Backup and setup") {
        CouiNavRow("Back up settings", CouiIcons.Settings, "Save to a file") {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            backup.launch("spectra_backup_$stamp.json")
        }
        CouiNavRow("Restore settings", CouiIcons.Settings, "Load from a file") {
            restore.launch(arrayOf("application/json", "*/*"))
        }
        CouiNavRow("Copy ADB grant command", CouiIcons.Lock, "Run it from a computer to grant permissions") {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val command = PermissionManager.buildGrantAllAdbCommand(context.packageName)
            clipboard.setPrimaryClip(ClipData.newPlainText("ADB command", command))
            toast("Command copied")
        }
    }
}
