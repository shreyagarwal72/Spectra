// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import java.io.IOException

enum class AiErrorKind { MISSING_KEY, AUTH, CREDITS, RATE_LIMIT, SERVER, NETWORK, EMPTY, BAD_ENDPOINT, BLOCKED, NO_TOOLS, MODEL_NOT_FOUND, OTHER }

/** An error whose [message] is safe to show to the user (never contains keys or request headers). */
class AiException(val kind: AiErrorKind, message: String) : Exception(message)

object AiErrors {
    fun fromHttp(code: Int, body: String?): AiException = when (code) {
        401, 403 -> AiException(AiErrorKind.AUTH, "The provider rejected your API key. Check it in AI settings.")
        402 -> AiException(
            AiErrorKind.CREDITS,
            "Your provider credit is too low for this model. Top up, or pick a cheaper or free model.",
        )
        404 -> when {
            mentionsToolSupport(body) -> AiException(
                AiErrorKind.NO_TOOLS,
                "This model can't use tools, so Spectra AI can't read or change your system with it. Pick a model that supports tool calling, or answer without tools.",
            )
            else -> AiException(AiErrorKind.MODEL_NOT_FOUND, "The provider couldn't find this model. Pick another one in AI settings." + shortDetail(body))
        }
        429 -> AiException(AiErrorKind.RATE_LIMIT, "Rate limit or quota reached. Wait a moment and try again.")
        in 500..599 -> AiException(AiErrorKind.SERVER, "The provider had a server error ($code). Try again shortly.")
        else -> AiException(AiErrorKind.OTHER, "The provider rejected the request ($code)." + shortDetail(body))
    }

    fun fromThrowable(t: Throwable): AiException = when (t) {
        is AiException -> t
        is IOException -> AiException(AiErrorKind.NETWORK, "Network problem. Check your connection and the endpoint.")
        else -> AiException(AiErrorKind.OTHER, "Unexpected error talking to the provider.")
    }

    /** Removes every secret from [text]. */
    fun scrub(text: String, secrets: List<String>): String =
        secrets.filter { it.isNotBlank() }.fold(text) { acc, s -> acc.replace(s, "***") }

    /** True when a provider says the model or route cannot do tool/function calling. */
    fun mentionsToolSupport(body: String?): Boolean {
        val t = body.orEmpty().lowercase()
        return (("tool" in t || "function" in t) && ("support" in t || "endpoint" in t)) ||
            "requested parameters" in t ||
            "require_parameters" in t
    }

    /** Pulls the human message out of `{"error":{"message":...}}` so users never see raw JSON. */
    fun providerMessage(body: String?): String {
        val raw = body?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val msg = try {
            val root = com.google.gson.JsonParser.parseString(raw)
            val obj = if (root.isJsonArray) root.asJsonArray.firstOrNull()?.asJsonObject else root.asJsonObject
            val err = obj?.get("error")
            when {
                err == null -> obj?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
                err.isJsonObject -> err.asJsonObject.get("message")?.takeIf { it.isJsonPrimitive }?.asString
                err.isJsonPrimitive -> err.asString
                else -> null
            }
        } catch (e: Exception) {
            null
        } ?: raw
        return msg.replace(Regex("\\s+"), " ").trim()
    }

    private fun shortDetail(body: String?): String {
        val t = providerMessage(body)
        return if (t.isEmpty()) "" else " (" + t.take(160) + ")"
    }
}
