package com.habib.gamedns

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class DnsVpnService : VpnService() {
    companion object {
        const val ACTION_START = "com.habib.gamedns.START"
        const val ACTION_STOP = "com.habib.gamedns.STOP"
        const val EXTRA_UPSTREAM = "upstream"
        private const val CHANNEL_ID = "habib_dns_channel"
        private const val NOTIFICATION_ID = 4102
        private const val VIRTUAL_DNS = "10.111.222.1"
    }

    private var tunnel: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null
    private var upstream = "1.1.1.1"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopTunnel()
            ACTION_START -> {
                upstream = intent.getStringExtra(EXTRA_UPSTREAM) ?: "1.1.1.1"
                startForeground(NOTIFICATION_ID, makeNotification())
                startTunnel()
            }
        }
        return START_NOT_STICKY
    }

    private fun startTunnel() {
        if (running.get()) stopTunnel()
        try {
            tunnel = Builder()
                .setSession("Habib Game DNS")
                .setMtu(1500)
                .addAddress("10.111.222.2", 32)
                .addDnsServer(VIRTUAL_DNS)
                .addRoute(VIRTUAL_DNS, 32)
                .establish()

            if (tunnel == null) {
                stopTunnel()
                return
            }
            running.set(true)
            getSharedPreferences("habib_dns", MODE_PRIVATE).edit().putBoolean("connected", true).apply()
            worker = thread(name = "HabibDnsTunnel") { packetLoop() }
        } catch (_: Exception) {
            stopTunnel()
        }
    }

    private fun packetLoop() {
        val pfd = tunnel ?: return
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)
        while (running.get()) {
            try {
                val length = input.read(buffer)
                if (length <= 0) continue
                val response = processDnsPacket(buffer, length) ?: continue
                output.write(response)
            } catch (_: Exception) {
                if (!running.get()) break
            }
        }
        try { input.close() } catch (_: Exception) {}
        try { output.close() } catch (_: Exception) {}
    }

    private fun processDnsPacket(packet: ByteArray, length: Int): ByteArray? {
        if (length < 28 || ((packet[0].toInt() ushr 4) and 0x0F) != 4) return null
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + 8 || (packet[9].toInt() and 0xFF) != 17) return null
        if ((u16(packet, 6) and 0x1FFF) != 0) return null
        val sourcePort = u16(packet, ihl)
        val destPort = u16(packet, ihl + 2)
        val udpLength = u16(packet, ihl + 4)
        if (destPort != 53 || udpLength < 20 || ihl + udpLength > length) return null

        val dnsStart = ihl + 8
        val dnsQuery = packet.copyOfRange(dnsStart, ihl + udpLength)
        if (dnsQuery.size < 12) return null

        val dnsResponse = try {
            DatagramSocket().use { socket ->
                if (!protect(socket)) return null
                socket.soTimeout = 3500
                val destination = InetAddress.getByName(upstream)
                socket.send(DatagramPacket(dnsQuery, dnsQuery.size, destination, 53))
                val bytes = ByteArray(4096)
                val answer = DatagramPacket(bytes, bytes.size)
                socket.receive(answer)
                answer.data.copyOfRange(answer.offset, answer.offset + answer.length)
            }
        } catch (_: Exception) { return null }

        val sourceIp = packet.copyOfRange(12, 16)
        val destIp = packet.copyOfRange(16, 20)
        val totalLength = 28 + dnsResponse.size
        if (totalLength > 65535) return null
        val result = ByteArray(totalLength)
        result[0] = 0x45
        result[1] = 0
        put16(result, 2, totalLength)
        put16(result, 4, 0)
        put16(result, 6, 0x4000)
        result[8] = 64
        result[9] = 17
        System.arraycopy(destIp, 0, result, 12, 4)
        System.arraycopy(sourceIp, 0, result, 16, 4)
        put16(result, 10, checksum(result, 0, 20))
        put16(result, 20, 53)
        put16(result, 22, sourcePort)
        put16(result, 24, 8 + dnsResponse.size)
        put16(result, 26, 0)
        System.arraycopy(dnsResponse, 0, result, 28, dnsResponse.size)

        val pseudo = ByteArray(12 + 8 + dnsResponse.size)
        System.arraycopy(result, 12, pseudo, 0, 8)
        pseudo[9] = 17
        put16(pseudo, 10, 8 + dnsResponse.size)
        System.arraycopy(result, 20, pseudo, 12, 8 + dnsResponse.size)
        var udpChecksum = checksum(pseudo, 0, pseudo.size)
        if (udpChecksum == 0) udpChecksum = 0xFFFF
        put16(result, 26, udpChecksum)
        return result
    }

    private fun u16(b: ByteArray, i: Int): Int =
        ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private fun put16(b: ByteArray, i: Int, value: Int) {
        b[i] = (value ushr 8).toByte()
        b[i + 1] = value.toByte()
    }

    private fun checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        while (i + 1 < offset + length) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < offset + length) sum += (data[i].toInt() and 0xFF) shl 8
        while ((sum ushr 16) != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.inv().toInt() and 0xFFFF
    }

    private fun makeNotification(): Notification {
        createChannel()
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val pending = PendingIntent.getActivity(
            this, 0, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("Habib Game DNS فعال است")
            .setContentText("درخواست‌های DNS از $upstream عبور می‌کنند")
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "اتصال DNS", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun stopTunnel() {
        running.set(false)
        try { tunnel?.close() } catch (_: Exception) {}
        tunnel = null
        getSharedPreferences("habib_dns", MODE_PRIVATE).edit().putBoolean("connected", false).apply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running.set(false)
        try { tunnel?.close() } catch (_: Exception) {}
        getSharedPreferences("habib_dns", MODE_PRIVATE).edit().putBoolean("connected", false).apply()
        super.onDestroy()
    }
}
