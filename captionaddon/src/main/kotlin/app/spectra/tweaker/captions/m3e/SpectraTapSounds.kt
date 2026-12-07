// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions.m3e

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import app.spectra.tweaker.captions.m3e.Sfx
import app.spectra.tweaker.captions.m3e.SpectraSounds

/**
 * Plays the generic click for any tap that a child actually handled (the touch-up was consumed), without
 * stealing or consuming anything. Runs in the Final pass, so every child's own click handler (and any more
 * specific sound it plays, e.g. a switch) has already run; the engine then swallows this click.
 *
 * Put it once at the root, and once inside every separate window (Dialog, ModalBottomSheet), because
 * windows do not share a pointer tree with the activity.
 */
fun Modifier.spectraTapSounds(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        var isTap = true
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            if (event.changes.size > 1) isTap = false
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) isTap = false
            if (!change.pressed) {
                if (isTap && change.isConsumed && change.uptimeMillis - down.uptimeMillis < 400L) {
                    SpectraSounds.play(Sfx.CLICK)
                }
                return@awaitEachGesture
            }
        }
    }
}
