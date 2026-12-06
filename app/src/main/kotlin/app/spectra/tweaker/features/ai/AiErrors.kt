// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import java.io.IOException

enum class AiErrorKind { MISSING_KEY, AUTH, RATE_LIMIT, SERVER, NETWORK, EMPTY, BAD_ENDPOINT, BLOCKED, OTHER }

/** An error whose [message] is safe to show to the user (never contains keys or request headers). */
class AiException(val kind: AiErrorKind, message: String) : Exception(message)

object AiErrors {
    fun fromHttp(code: Int, body: String?): AiException = when (code) {
        401, 403 -> AiException(AiErrorKind.AUTH, "The provider rejected your API key. Check it in AI settings.")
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

    private fun shortDetail(body: String?): String {
        val t = body?.trim().orEmpty().replace(Regex("\\s+"), " ")
        return if (t.isEmpty()) "" else " " + t.take(200)
    }
}
