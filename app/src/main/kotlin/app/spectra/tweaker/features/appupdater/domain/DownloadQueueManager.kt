// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater.domain

import android.content.Context
import androidx.annotation.Keep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class DownloadStatus {
    IDLE,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Keep
data class DownloadTask(
    val id: String, // package name or repo full name
    val title: String,
    val url: String,
    val targetFile: File,
    val expectedSha256: String? = null,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null
)

object DownloadQueueManager {
    private val _tasks = MutableStateFlow<Map<String, DownloadTask>>(emptyMap())
    val tasks: StateFlow<Map<String, DownloadTask>> = _tasks.asStateFlow()

    fun enqueue(task: DownloadTask) {
        val current = _tasks.value.toMutableMap()
        current[task.id] = task
        _tasks.value = current
    }

    fun updateStatus(id: String, status: DownloadStatus, progress: Float = 0f, error: String? = null) {
        val current = _tasks.value.toMutableMap()
        val task = current[id] ?: return
        current[id] = task.copy(status = status, progress = progress, errorMessage = error)
        _tasks.value = current
    }

    fun updateProgress(id: String, downloaded: Long, total: Long) {
        val current = _tasks.value.toMutableMap()
        val task = current[id] ?: return
        val frac = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
        current[id] = task.copy(
            status = DownloadStatus.DOWNLOADING,
            bytesDownloaded = downloaded,
            totalBytes = total,
            progress = frac
        )
        _tasks.value = current
    }

    fun cancel(id: String) {
        val current = _tasks.value.toMutableMap()
        val task = current[id] ?: return
        runCatching { task.targetFile.delete() }
        current[id] = task.copy(status = DownloadStatus.CANCELLED)
        _tasks.value = current
    }

    fun pause(id: String) {
        updateStatus(id, DownloadStatus.PAUSED)
    }

    fun remove(id: String) {
        val current = _tasks.value.toMutableMap()
        current.remove(id)
        _tasks.value = current
    }
}
