// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private const val MAX_PANEL_BOOST_MB = 3000f

private fun sendMediaKey(context: Context, code: Int) {
    val audio = context.getSystemService(AudioManager::class.java)
    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}

/** Pauses media when the sleep timer ends. */
class SleepTimerWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        sendMediaKey(applicationContext, KeyEvent.KEYCODE_MEDIA_PAUSE)
        SleepTimer.store(applicationContext).edit().clear().apply()
        return Result.success()
    }
}

object SleepTimer {
    private const val WORK = "spectra_volume_sleep_timer"
    private val STEPS = listOf(0, 15, 30, 60)

    fun store(context: Context) = context.getSharedPreferences("sleep_timer", Context.MODE_PRIVATE)

    /** The chosen duration in minutes, or 0 once it has run out. */
    fun minutes(context: Context): Int {
        val prefs = store(context)
        return if (prefs.getLong("end", 0L) > System.currentTimeMillis()) prefs.getInt("minutes", 0) else 0
    }

    /** Off, 15, 30, 60, then off again. */
    fun cycle(context: Context): Int {
        val next = STEPS[(STEPS.indexOf(minutes(context)) + 1) % STEPS.size]
        val work = WorkManager.getInstance(context)
        if (next == 0) {
            work.cancelUniqueWork(WORK)
            store(context).edit().clear().apply()
        } else {
            work.enqueueUniqueWork(
                WORK,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SleepTimerWorker>().setInitialDelay(next.toLong(), TimeUnit.MINUTES).build(),
            )
            store(context).edit()
                .putInt("minutes", next)
                .putLong("end", System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(next.toLong()))
                .apply()
        }
        return next
    }
}

/**
 * Media controls, volume boost and shortcuts shown in the expanded panel.
 * [onLeave] closes the panel before another screen opens.
 */
@Composable
fun VolumePanelExtras(style: String, hapticsEnabled: Boolean, onLeave: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notifications = remember(context) { context.getSystemService(NotificationManager::class.java) }
    var dndOn by remember {
        mutableStateOf(notifications.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
    }
    var sleepMinutes by remember { mutableStateOf(SleepTimer.minutes(context)) }
    val boostEnabled by AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED, false).collectAsState(false)
    val boostLevel by AppPreferences.get(AppPreferences.VOLUME_BOOST_LEVEL, 300).collectAsState(300)
    var pendingBoost by remember { mutableStateOf<Float?>(null) }

    fun open(intent: Intent, fallback: Intent? = null) {
        onLeave()
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK
        runCatching { context.startActivity(intent.addFlags(flags)) }
            .onFailure { fallback?.let { runCatching { context.startActivity(it.addFlags(flags)) } } }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = { sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                Icon(SpectraIcons.SkipPrevious, contentDescription = trText("Previous track"))
            }
            FilledIconButton(
                onClick = { sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(SpectraIcons.PlayArrow, contentDescription = trText("Play or pause"))
            }
            FilledTonalIconButton(onClick = { sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                Icon(SpectraIcons.SkipNext, contentDescription = trText("Next track"))
            }
        }

        // Left end is off. Boosting also raises media volume to maximum.
        M3EStreamRow(
            label = "Volume boost (sets media to max)",
            icon = SpectraIcons.VolumeUp,
            fraction = pendingBoost ?: if (boostEnabled) (boostLevel / MAX_PANEL_BOOST_MB).coerceIn(0f, 1f) else 0f,
            hapticsEnabled = hapticsEnabled,
            style = style,
            onChange = { pendingBoost = it },
            onChangeFinished = {
                val chosen = pendingBoost ?: return@M3EStreamRow
                scope.launch {
                    val level = (chosen * MAX_PANEL_BOOST_MB).toInt()
                    if (level > 0) AppPreferences.set(AppPreferences.VOLUME_BOOST_LEVEL, level)
                    AppPreferences.set(AppPreferences.VOLUME_BOOST_ENABLED, level > 0)
                    pendingBoost = null
                }
            },
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraButton(if (dndOn) "DND on" else "DND off", SpectraIcons.DoNotDisturbOn, Modifier.weight(1f)) {
                if (notifications.isNotificationPolicyAccessGranted) {
                    notifications.setInterruptionFilter(
                        if (dndOn) NotificationManager.INTERRUPTION_FILTER_ALL
                        else NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                    )
                    dndOn = !dndOn
                } else {
                    open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            }
            ExtraButton("Output", SpectraIcons.SpeakerGroup, Modifier.weight(1f)) {
                open(Intent("com.android.settings.panel.action.MEDIA_OUTPUT"), Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraButton("Per-app", SpectraIcons.Equalizer, Modifier.weight(1f)) {
                open(
                    Intent(context, MainActivity::class.java)
                        .putExtra("route", "soundmaster")
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
            }
            ExtraButton(
                if (sleepMinutes == 0) "Sleep off" else "Sleep ${sleepMinutes}m",
                SpectraIcons.Bedtime,
                Modifier.weight(1f),
            ) {
                sleepMinutes = SleepTimer.cycle(context)
                val message = if (sleepMinutes == 0) "Sleep timer off" else "Media pauses in about $sleepMinutes minutes"
                SpectraSounds.toastText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
private fun ExtraButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
