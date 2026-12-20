// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowIntegrationsTest {
    @Test
    fun buildsValidRequestsForAllIntegrations() {
        val ha = FlowIntegrations.homeAssistantService("http://ha.local:8123/", "tok", "light", "turn_on")
        assertEquals("http://ha.local:8123/api/services/light/turn_on", ha.url)
        assertEquals("Bearer tok", ha.headers["Authorization"])

        val ntfy = FlowIntegrations.ntfyPublish("https://ntfy.sh/", "spectra", "hello", "Alert")
        assertEquals("https://ntfy.sh/spectra", ntfy.url)
        assertEquals("Alert", ntfy.headers["Title"])

        val tg = FlowIntegrations.telegramMessage("123:ABC", "42", "hi")
        assertTrue(tg.url.contains("/bot123:ABC/sendMessage"))
        assertTrue(tg.body.contains("\"chat_id\":\"42\""))

        val discord = FlowIntegrations.discordWebhook("https://discord.com/api/webhooks/1/x", "ping")
        assertTrue(discord.body.contains("\"content\":\"ping\""))

        val slack = FlowIntegrations.slackWebhook("https://hooks.slack.com/services/a/b/c", "pong")
        assertTrue(slack.body.contains("\"text\":\"pong\""))

        val mqtt = FlowIntegrations.mqtt("home/desk", "on", qos = 5, retain = true)
        assertEquals(2, mqtt.qos)
        assertTrue(mqtt.retain)
    }
}
