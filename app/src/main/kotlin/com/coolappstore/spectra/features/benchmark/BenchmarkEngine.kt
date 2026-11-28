// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.features.benchmark

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlin.math.sqrt
import kotlin.random.Random

data class BenchmarkResult(
    val cpuSingleScore: Int = 0,
    val cpuMultiScore: Int = 0,
    val ramBandwidthGbSec: Float = 0f,
    val storageSeqWriteMbSec: Float = 0f,
    val storageSeqReadMbSec: Float = 0f,
    val storageRandomIops: Int = 0,
    val thermalDeltaC: Float = 0f,
    val totalScore: Int = 0,
)

object BenchmarkEngine {

    private fun cpuWorkload(iterations: Int): Long {
        var acc = 0L
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64)
        for (i in 0 until iterations) {
            // Prime check + FP math + SHA-256 mix
            var primeCount = 0
            for (n in 2..320) {
                var isPrime = true
                val limit = sqrt(n.toDouble()).toInt()
                for (d in 2..limit) {
                    if (n % d == 0) { isPrime = false; break }
                }
                if (isPrime) primeCount++
            }
            buf[0] = (i and 0xFF).toByte()
            val digest = md.digest(buf)
            acc += primeCount + (digest[0].toInt() and 0xFF)
        }
        return acc
    }

    suspend fun runAll(
        context: Context,
        onProgress: (Float, String) -> Unit,
    ): BenchmarkResult = withContext(Dispatchers.Default) {
        onProgress(0.1f, "Running CPU Single-Core test…")
        val t1Start = System.nanoTime()
        cpuWorkload(350)
        val singleMs = ((System.nanoTime() - t1Start) / 1_000_000.0).coerceAtLeast(1.0)
        val singleScore = (250_000.0 / singleMs).toInt().coerceAtLeast(100)

        onProgress(0.32f, "Running CPU Multi-Core test…")
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val tMultiStart = System.nanoTime()
        coroutineScope {
            List(cores) {
                async(Dispatchers.Default) { cpuWorkload(350) }
            }.awaitAll()
        }
        val multiMs = ((System.nanoTime() - tMultiStart) / 1_000_000.0).coerceAtLeast(1.0)
        val multiScore = ((250_000.0 * cores) / multiMs).toInt().coerceAtLeast(singleScore)

        onProgress(0.55f, "Testing RAM Bandwidth…")
        val ramInts = 4 * 1024 * 1024 // 16 MB
        val src = IntArray(ramInts) { it }
        val dst = IntArray(ramInts)
        val ramStart = System.nanoTime()
        repeat(16) {
            System.arraycopy(src, 0, dst, 0, ramInts)
        }
        val ramSec = ((System.nanoTime() - ramStart) / 1_000_000_000.0).coerceAtLeast(0.001)
        val ramGbSec = ((16.0 * 16.0) / 1024.0 / ramSec).toFloat()

        onProgress(0.75f, "Testing Storage Sequential & Random I/O…")
        val (seqW, seqR, randIops) = withContext(Dispatchers.IO) {
            val tmp = File(context.cacheDir, "spectra_bench.tmp")
            val chunk = ByteArray(1024 * 1024) { (it and 0xFF).toByte() } // 1 MB
            val mbCount = 24
            try {
                val wStart = System.nanoTime()
                FileOutputStream(tmp).use { fos ->
                    repeat(mbCount) { fos.write(chunk) }
                    fos.fd.sync()
                }
                val wSec = ((System.nanoTime() - wStart) / 1_000_000_000.0).coerceAtLeast(0.001)
                val seqWrite = (mbCount / wSec).toFloat()

                val rBuf = ByteArray(1024 * 1024)
                val rStart = System.nanoTime()
                FileInputStream(tmp).use { fis ->
                    while (fis.read(rBuf) != -1) { /* read */ }
                }
                val rSec = ((System.nanoTime() - rStart) / 1_000_000_000.0).coerceAtLeast(0.001)
                val seqRead = (mbCount / rSec).toFloat()

                val randOps = 400
                val randBuf = ByteArray(4096)
                val fileLen = tmp.length().coerceAtLeast(4096L)
                val randStart = System.nanoTime()
                RandomAccessFile(tmp, "r").use { raf ->
                    repeat(randOps) {
                        val pos = Random.nextLong(0, (fileLen - 4096L).coerceAtLeast(1L))
                        raf.seek(pos)
                        raf.read(randBuf)
                    }
                }
                val randSec = ((System.nanoTime() - randStart) / 1_000_000_000.0).coerceAtLeast(0.001)
                val iops = (randOps / randSec).toInt()
                Triple(seqWrite, seqRead, iops)
            } finally {
                tmp.delete()
            }
        }

        onProgress(0.92f, "Sampling Thermal Delta…")
        fun readTempC(): Float {
            val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            return (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        }
        val tBefore = readTempC()
        coroutineScope {
            List(cores) { async(Dispatchers.Default) { cpuWorkload(250) } }.awaitAll()
        }
        val tAfter = readTempC()

        val total = singleScore + multiScore + (ramGbSec * 120).toInt() + (seqW + seqR).toInt()
        onProgress(1f, "Complete")
        BenchmarkResult(
            cpuSingleScore = singleScore,
            cpuMultiScore = multiScore,
            ramBandwidthGbSec = ramGbSec,
            storageSeqWriteMbSec = seqW,
            storageSeqReadMbSec = seqR,
            storageRandomIops = randIops,
            thermalDeltaC = (tAfter - tBefore),
            totalScore = total,
        )
    }
}
