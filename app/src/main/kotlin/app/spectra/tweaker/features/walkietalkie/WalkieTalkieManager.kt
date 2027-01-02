// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.walkietalkie

import app.spectra.tweaker.i18n.trText
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.*
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap

data class ChatMessage(val text: String, val isMine: Boolean, val time: String)

/** One shared engine, so the screen and the background service never fight over the port. */
object WalkieTalkieManager {
    private const val PORT = 50005
    private const val RATE = 16000
    private const val FRAME = 640 // 20 ms of 16-bit mono: fits one Wi-Fi packet
    private const val VOICE: Byte = 1
    private const val CHAT: Byte = 2
    private const val HELLO: Byte = 3

    val talking = MutableStateFlow(false)
    val peers = MutableStateFlow<List<String>>(emptyList())
    val messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val speaker = MutableStateFlow("")

    @Volatile private var crypto: WalkieCrypto? = null
    private var scope: CoroutineScope? = null
    private var socket: DatagramSocket? = null
    private var lock: WifiManager.MulticastLock? = null
    private var app: Context? = null
    private val selfId = Random().nextLong()
    private val seen = ConcurrentHashMap<Long, Pair<String, Long>>()

    var channel = "public"
        private set
    private var password = ""

    fun setChannel(name: String, pass: String) {
        channel = name.trim().ifBlank { "public" }
        password = pass
        crypto = null
        seen.clear()
        peers.value = emptyList()
        scope?.launch { crypto = WalkieCrypto(channel, password) }
    }

    @Synchronized
    fun start(context: Context) {
        if (scope != null) return
        val ctx = context.applicationContext
        app = ctx
        val s = try {
            DatagramSocket(PORT).apply { broadcast = true }
        } catch (_: Exception) { return }
        socket = s
        lock = runCatching {
            ctx.getSystemService(WifiManager::class.java)?.createMulticastLock("SpectraWalkie")
                ?.apply { setReferenceCounted(false); acquire() }
        }.getOrNull()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also {
            it.launch { crypto = WalkieCrypto(channel, password); receive(s) }
            it.launch {
                while (isActive) {
                    send(HELLO, Build.MODEL.toByteArray())
                    val cutoff = SystemClock.elapsedRealtime() - 10_000
                    seen.values.removeAll { p -> p.second < cutoff }
                    peers.value = seen.values.map { p -> p.first }.sorted()
                    delay(3000)
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        talking.value = false
        scope?.cancel()
        scope = null
        socket?.close()
        socket = null
        runCatching { lock?.release() }
        lock = null
        seen.clear()
        peers.value = emptyList()
    }

    /** The real broadcast address of every active interface, so non-/24 networks and hotspots work. */
    private fun targets(): List<InetAddress> = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.interfaceAddresses.asSequence() }
            .mapNotNull { it.broadcast }
            .toList()
    }.getOrDefault(emptyList()).ifEmpty { listOf(InetAddress.getByName("255.255.255.255")) }

    private fun send(type: Byte, payload: ByteArray) {
        val c = crypto ?: return
        val s = socket ?: return
        val data = c.seal(ByteBuffer.allocate(9 + payload.size).put(type).putLong(selfId).put(payload).array())
        targets().forEach { runCatching { s.send(DatagramPacket(data, data.size, it, PORT)) } }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim().take(1000)
        if (clean.isEmpty()) return
        messages.update { (it + ChatMessage(clean, true, now())).takeLast(200) }
        scope?.launch { send(CHAT, clean.toByteArray()) }
    }

    @SuppressLint("MissingPermission")
    fun startTalking() {
        val ctx = app ?: return
        if (!PermissionManager.hasRecordAudio(ctx) || !talking.compareAndSet(false, true)) return
        scope?.launch {
            var recorder: AudioRecord? = null
            val effects = mutableListOf<android.media.audiofx.AudioEffect>()
            try {
                val size = maxOf(
                    AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
                    FRAME * 4,
                )
                val r = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION, RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size,
                )
                recorder = r
                val id = r.audioSessionId
                listOfNotNull(
                    if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(id) else null,
                    if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(id) else null,
                    if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(id) else null,
                ).forEach { it.enabled = true; effects += it }
                r.startRecording()
                val buf = ByteArray(FRAME)
                while (isActive && talking.value) {
                    val n = r.read(buf, 0, FRAME)
                    if (n < 0) break
                    if (n > 0) send(VOICE, buf.copyOf(n))
                }
            } catch (_: Exception) {
            } finally {
                effects.forEach { it.release() }
                runCatching { recorder?.stop() }
                recorder?.release()
                talking.value = false
            }
        }
    }

    fun stopTalking() { talking.value = false }

    private fun CoroutineScope.receive(s: DatagramSocket) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), FRAME * 6))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        val packet = DatagramPacket(ByteArray(8192), 8192)
        var floor = 0L
        var floorUntil = 0L
        launch {
            while (isActive) {
                delay(500)
                if (SystemClock.elapsedRealtime() > floorUntil) speaker.value = ""
            }
        }
        try {
            track.play()
            while (isActive) {
                packet.length = 8192
                s.receive(packet)
                val plain = crypto?.open(packet.data, packet.length) ?: continue
                if (plain.size < 9) continue
                val head = ByteBuffer.wrap(plain)
                val type = head.get()
                val id = head.long
                if (id == selfId) continue
                val body = plain.copyOfRange(9, plain.size)
                val now = SystemClock.elapsedRealtime()
                val name = if (type == HELLO) String(body).take(40) else seen[id]?.first ?: "Nearby user"
                seen[id] = name to now
                if (type == HELLO) {
                    peers.value = seen.values.map { it.first }.sorted()
                } else if (type == VOICE) {
                    // One speaker at a time: others wait until the current one pauses.
                    if (id != floor && now < floorUntil) continue
                    floor = id
                    floorUntil = now + 400
                    speaker.value = name
                    track.write(body, 0, body.size, AudioTrack.WRITE_NON_BLOCKING)
                } else if (type == CHAT) {
                    val text = String(body)
                    messages.update { (it + ChatMessage(text, false, now())).takeLast(200) }
                    notifyChat(text)
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }

    private fun now() = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    private fun notifyChat(text: String) {
        val ctx = app ?: return
        if (!PermissionManager.hasPostNotifications(ctx)) return
        ctx.getSystemService(NotificationManager::class.java).notify(
            2001,
            NotificationCompat.Builder(ctx, SpectraApp.CHANNEL_ALERTS)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle(trText("Walkie Talkie message"))
                .setContentText(text)
                .setAutoCancel(true)
                .build(),
        )
    }
}
