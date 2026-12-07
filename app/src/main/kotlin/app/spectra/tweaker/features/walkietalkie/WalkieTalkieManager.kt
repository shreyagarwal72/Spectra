// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.walkietalkie

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.*
import android.net.wifi.WifiManager
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.SpectraApp
import kotlinx.coroutines.*
import java.io.*
import java.net.*
import java.text.SimpleDateFormat
import java.util.*

data class ChatMessage(val text: String, val isMine: Boolean, val time: String)

class WalkieTalkieManager(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val SAMPLE_RATE = 16000
    private val VOICE_PORT  = 50005
    private val CHAT_PORT   = 50006  // TCP for reliable text delivery

    private var serverSocket: DatagramSocket? = null
    private var chatServerSocket: ServerSocket? = null
    private var chatUdpSocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var targetAddress: InetAddress? = null   // null = broadcast

    var isTalking = false
    var statusCallback: ((String) -> Unit)? = null
    var onMessageReceived: ((ChatMessage) -> Unit)? = null

    // Auto-detect LAN broadcast address (using NetworkInterface instead of deprecated WifiInfo.ipAddress)
    fun getLocalIp(): String {
        return try {
            NetworkInterface.getNetworkInterfaces()?.asSequence()
                ?.filter { it.isUp && !it.isLoopback }
                ?.flatMap { it.inetAddresses.asSequence() }
                ?.firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress ?: ""
        } catch (_: Exception) { "" }
    }

    // Derive broadcast address from local IP (e.g. 192.168.1.255)
    fun getBroadcastAddress(): InetAddress {
        return try {
            val localIp = getLocalIp()
            val parts   = localIp.split(".")
            if (parts.size == 4) InetAddress.getByName("${parts[0]}.${parts[1]}.${parts[2]}.255")
            else                 InetAddress.getByName("255.255.255.255")
        } catch (_: Exception) { InetAddress.getByName("255.255.255.255") }
    }

    fun setTarget(address: String) {
        targetAddress = if (address.isBlank()) null
                        else try { InetAddress.getByName(address) } catch (_: Exception) { null }
    }

    // Voice
    fun startTalking() {
        if (isTalking) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ mic restriction warning if no active microphone FGS
            statusCallback?.invoke("Transmitting… (Ensure Spectra background service is active)")
        } else {
            statusCallback?.invoke("Transmitting…")
        }
        isTalking = true
        scope.launch {
            val bufSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (bufSize <= 0) { isTalking = false; return@launch }
            val recorder = try {
                AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize)
            } catch (_: SecurityException) {
                isTalking = false
                withContext(Dispatchers.Main) { statusCallback?.invoke("Microphone permission denied") }
                return@launch
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                isTalking = false
                withContext(Dispatchers.Main) { statusCallback?.invoke("AudioRecord init failed") }
                return@launch
            }
            val socket = DatagramSocket().also { it.broadcast = true }
            recorder.startRecording()
            val buf = ByteArray(bufSize)
            try {
                while (isTalking) {
                    val read = recorder.read(buf, 0, bufSize)
                    if (read > 0) {
                        val dest = targetAddress ?: getBroadcastAddress()
                        try { socket.send(DatagramPacket(buf, read, dest, VOICE_PORT)) } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                socket.close()
            }
        }
    }

    fun stopTalking() {
        isTalking = false
        statusCallback?.invoke("Ready")
    }

    fun startListening() {
        scope.launch {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = runCatching {
                wifi?.createMulticastLock("SpectraWalkie")?.apply { setReferenceCounted(false); acquire() }
            }.getOrNull()
            val bufSize = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                .coerceAtLeast(1024)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(bufSize).setTransferMode(AudioTrack.MODE_STREAM).build()
            serverSocket = try { DatagramSocket(VOICE_PORT) } catch (_: Exception) { track.release(); return@launch }
            serverSocket?.broadcast = true
            val buf = ByteArray(bufSize)
            val packet = DatagramPacket(buf, buf.size)
            val localIp = getLocalIp()
            track.play()
            try {
                while (serverSocket?.isClosed == false) {
                    try {
                        packet.length = buf.size
                        serverSocket?.receive(packet)
                        if (localIp.isNotEmpty() && packet.address?.hostAddress == localIp) continue
                        track.write(packet.data, 0, packet.length)
                    } catch (_: Exception) { break }
                }
            } finally {
                runCatching { track.stop() }
                track.release()
                serverSocket?.close()
                runCatching { multicastLock?.release() }
                multicastLock = null
            }
        }
    }

    fun stopListening() {
        try { serverSocket?.close() } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) }
        serverSocket = null
    }

    // Text chat via TCP + UDP broadcast fallback on CHAT_PORT + 1
    fun startChatServer() {
        scope.launch {
            chatServerSocket = try { ServerSocket(CHAT_PORT) } catch (_: Exception) { null }
            try {
                while (chatServerSocket?.isClosed == false) {
                    val client = try { chatServerSocket?.accept() } catch (_: Exception) { break } ?: break
                    launch {
                        try {
                            val line = client.getInputStream().bufferedReader().readLine() ?: return@launch
                            deliverIncomingChat(line)
                        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) } finally { try { client.close() } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) } }
                    }
                }
            } finally { chatServerSocket?.close() }
        }
        scope.launch {
            chatUdpSocket = try { DatagramSocket(CHAT_PORT + 1).also { it.broadcast = true } } catch (_: Exception) { return@launch }
            val buf = ByteArray(4096)
            val packet = DatagramPacket(buf, buf.size)
            val localIp = getLocalIp()
            try {
                while (chatUdpSocket?.isClosed == false) {
                    try {
                        packet.length = buf.size
                        chatUdpSocket?.receive(packet)
                        if (localIp.isNotEmpty() && packet.address?.hostAddress == localIp) continue
                        val line = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        if (line.isNotEmpty()) deliverIncomingChat(line)
                    } catch (_: Exception) { break }
                }
            } finally { chatUdpSocket?.close() }
        }
    }

    private suspend fun deliverIncomingChat(line: String) {
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val msg = ChatMessage(line, isMine = false, time = time)
        withContext(Dispatchers.Main) {
            onMessageReceived?.invoke(msg)
        }
        postChatNotification(line)
    }

    fun stopChatServer() {
        try { chatServerSocket?.close() } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) }
        try { chatUdpSocket?.close() } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) }
        chatServerSocket = null
        chatUdpSocket = null
    }

    fun sendChatMessage(text: String) {
        scope.launch {
            val dest = targetAddress ?: getBroadcastAddress()
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(dest, CHAT_PORT), 2000)
                socket.getOutputStream().bufferedWriter().use { it.write(text); it.newLine(); it.flush() }
                socket.close()
            } catch (_: Exception) {
                // Fallback: UDP broadcast for text (less reliable but works without target IP)
                try {
                    val udp = DatagramSocket().also { it.broadcast = true }
                    val payload = text.toByteArray(Charsets.UTF_8)
                    udp.send(DatagramPacket(payload, payload.size, getBroadcastAddress(), CHAT_PORT + 1))
                    udp.close()
                } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("WalkieTalkieManager", "Handled Exception", e) }
            }
        }
    }

    private fun postChatNotification(text: String) {
        if (!app.spectra.tweaker.utils.PermissionManager.hasPostNotifications(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = PendingIntent.getActivity(
            context,
            CHAT_NOTIF_ID,
            Intent(context, app.spectra.tweaker.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        nm.notify(
            CHAT_NOTIF_ID,
            NotificationCompat.Builder(context, SpectraApp.CHANNEL_ALERTS)
                .setContentTitle("📻 Walkie Talkie Message")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
        )
    }

    fun release() {
        stopTalking()
        stopListening()
        stopChatServer()
        scope.cancel()
    }

    companion object {
        private const val CHAT_NOTIF_ID = 2001
    }
}
