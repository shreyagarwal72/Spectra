// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONObject

/** Pure HTTP request descriptor produced by [FlowIntegrations] builders. */
data class FlowHttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String = "",
)

/** MQTT publish descriptor. */
data class FlowMqttMessage(
    val topic: String,
    val payload: String,
    val qos: Int = 0,
    val retain: Boolean = false,
)

/**
 * Pure Kotlin builders for Home Assistant, MQTT, ntfy, Telegram, Discord, Slack, and Tasker intents.
 */
object FlowIntegrations {
    fun homeAssistantService(baseUrl: String, token: String, domain: String, service: String, dataJson: JSONObject = JSONObject()): FlowHttpRequest {
        val cleanBase = baseUrl.trim().trimEnd('/')
        return FlowHttpRequest(
            method = "POST",
            url = "$cleanBase/api/services/${domain.trim()}/${service.trim()}",
            headers = mapOf(
                "Authorization" to "Bearer ${token.trim()}",
                "Content-Type" to "application/json",
            ),
            body = dataJson.toString(),
        )
    }

    fun ntfyPublish(serverUrl: String, topic: String, message: String, title: String? = null): FlowHttpRequest {
        val cleanBase = serverUrl.trim().trimEnd('/')
        val headers = LinkedHashMap<String, String>()
        if (!title.isNullOrBlank()) headers["Title"] = title.trim()
        return FlowHttpRequest("POST", "$cleanBase/${topic.trim()}", headers, message)
    }

    fun telegramMessage(botToken: String, chatId: String, text: String): FlowHttpRequest =
        FlowHttpRequest(
            method = "POST",
            url = "https://api.telegram.org/bot${botToken.trim()}/sendMessage",
            headers = mapOf("Content-Type" to "application/json"),
            body = JSONObject().put("chat_id", chatId.trim()).put("text", text).toString(),
        )

    fun discordWebhook(webhookUrl: String, content: String): FlowHttpRequest =
        FlowHttpRequest(
            method = "POST",
            url = webhookUrl.trim(),
            headers = mapOf("Content-Type" to "application/json"),
            body = JSONObject().put("content", content).toString(),
        )

    fun slackWebhook(webhookUrl: String, text: String): FlowHttpRequest =
        FlowHttpRequest(
            method = "POST",
            url = webhookUrl.trim(),
            headers = mapOf("Content-Type" to "application/json"),
            body = JSONObject().put("text", text).toString(),
        )

    fun mqtt(topic: String, payload: String, qos: Int = 0, retain: Boolean = false): FlowMqttMessage =
        FlowMqttMessage(topic.trim(), payload, qos.coerceIn(0, 2), retain)

    const val TASKER_ACTION_RUN = "net.dinglisch.android.tasker.ACTION_TASK"
}
