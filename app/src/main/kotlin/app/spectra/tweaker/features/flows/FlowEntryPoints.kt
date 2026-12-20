// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import java.security.MessageDigest

/** Parsed request from a `spectra://flow/run`, `RUN_FLOW` intent, or local webhook. */
data class FlowTriggerRequest(
    val flowId: String,
    val token: String,
    val source: String,
    val params: Map<String, String> = emptyMap(),
)

/** Local webhook server configuration (disabled by default; token always required). */
data class FlowWebhookConfig(
    val enabled: Boolean = false,
    val port: Int = 8765,
    val token: String = "",
) {
    fun isReady(): Boolean = enabled && port in 1024..65535 && token.length >= 12
}

/**
 * Pure Kotlin entry-point parser and token validator for shortcuts, widgets, 8-tile QS pool,
 * Control Center / power menu entries, `spectra://` links, `RUN_FLOW` broadcasts, and local webhook.
 */
object FlowEntryPoints {
    const val QS_POOL_SIZE = 8
    const val ACTION_RUN_FLOW = "app.spectra.tweaker.action.RUN_FLOW"

    fun parseDeepLink(uri: String): FlowTriggerRequest? {
        val trimmed = uri.trim()
        if (!trimmed.startsWith("spectra://flow/run", ignoreCase = true)) return null
        val qIdx = trimmed.indexOf('?')
        if (qIdx == -1 || qIdx == trimmed.lastIndex) return null
        val query = trimmed.substring(qIdx + 1)
        val params = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = pair.substring(0, eq).trim()
            val v = pair.substring(eq + 1).trim()
            if (k.isNotEmpty()) params[k] = v
        }
        val id = params.remove("id").orEmpty()
        val token = params.remove("token").orEmpty()
        if (id.isEmpty() || token.isEmpty()) return null
        return FlowTriggerRequest(flowId = id, token = token, source = "deep_link", params = params)
    }

    /** Constant-time token comparison to prevent timing leaks. */
    fun verifyToken(expected: String, provided: String): Boolean {
        if (expected.isBlank() || provided.isBlank()) return false
        return MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), provided.toByteArray(Charsets.UTF_8))
    }

    fun authorize(request: FlowTriggerRequest, expectedToken: String): Boolean =
        request.flowId.isNotBlank() && verifyToken(expectedToken, request.token)
}
