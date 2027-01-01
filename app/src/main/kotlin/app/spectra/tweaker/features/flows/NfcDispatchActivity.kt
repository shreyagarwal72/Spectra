// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import app.spectra.tweaker.i18n.trText
import android.app.Activity
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.widget.Toast

/**
 * Zero-UI trampoline activity invoked when an NFC tag is scanned.
 * Extracts the tag UID (hex) and optional NDEF text/URI payload, dispatches matching
 * [FlowTrigger.NFC_TAG_SCANNED] rules, and finishes immediately.
 */
class NfcDispatchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        finish()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        // Real NFC dispatches carry the tag, so bare intents from other apps are ignored.
        if (tag == null) return
        val uid = tag.id?.joinToString("") { "%02X".format(it) }.orEmpty()
        val payload = extractPayload(intent)
        if (uid.isNotBlank() || payload.isNotBlank()) {
            val engine = FlowEngine.getInstance()
            if (engine != null) {
                engine.dispatchNfcTag(uid, payload)
            } else {
                FlowEngine.pendingNfc = Triple(uid, payload, System.currentTimeMillis())
                app.spectra.tweaker.services.SpectraForegroundService.start(applicationContext)
            }
            Toast.makeText(this, trText("NFC tag read: ${payload.ifBlank { uid }}"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun extractPayload(intent: Intent): String {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
                ?.mapNotNull { it as? NdefMessage }
                ?.toTypedArray()
        } ?: return ""
        return raw.flatMap { it.records.toList() }
            .mapNotNull { rec ->
                val bytes = rec.payload ?: return@mapNotNull null
                if (bytes.isEmpty()) null else String(bytes, Charsets.UTF_8).trim()
            }
            .joinToString(" ")
    }
}
