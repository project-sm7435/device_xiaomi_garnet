/*
 * Copyright (C) 2025 kenway214
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.gamebar

import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.io.IOException

object GameBarCpuInfo {

    private var sPrevIdle = -1L
    private var sPrevTotal = -1L

    private const val CPU_TEMP_PATH = "/sys/class/thermal/thermal_zone0/temp"

    fun getCpuUsage(): String {
        val line = readLine("/proc/stat")
        if (line == null || !line.startsWith("cpu ")) return "N/A"
        val parts = line.split(Regex("\\s+"))
        if (parts.size < 8) return "N/A"

        return try {
            val user = parts[1].toLong()
            val nice = parts[2].toLong()
            val system = parts[3].toLong()
            val idle = parts[4].toLong()
            val iowait = parts[5].toLong()
            val irq = parts[6].toLong()
            val softirq = parts[7].toLong()
            val steal = if (parts.size > 8) parts[8].toLong() else 0L

            val total = user + nice + system + idle + iowait + irq + softirq + steal

            if (sPrevTotal != -1L && total != sPrevTotal) {
                val diffTotal = total - sPrevTotal
                val diffIdle = idle - sPrevIdle
                val usage = 100L * (diffTotal - diffIdle) / diffTotal
                sPrevTotal = total
                sPrevIdle = idle
                usage.toString()
            } else {
                sPrevTotal = total
                sPrevIdle = idle
                "N/A"
            }
        } catch (_: NumberFormatException) {
            "N/A"
        }
    }

    fun getCpuFrequencies(): List<String> {
        val result = mutableListOf<String>()
        val cpuDir = File("/sys/devices/system/cpu/")
        val files = cpuDir.listFiles { _, name -> name.matches(Regex("cpu\\d+")) }
        if (files == null || files.isEmpty()) return result

        val cpuFolders = files.sortedBy { extractCpuNumber(it) }

        for (cpu in cpuFolders) {
            val freqPath = "${cpu.absolutePath}/cpufreq/scaling_cur_freq"
            val freqStr = readLine(freqPath)
            if (!freqStr.isNullOrEmpty()) {
                try {
                    val khz = freqStr.trim().toInt()
                    val mhz = khz / 1000
                    result.add("${cpu.name}: $mhz MHz")
                } catch (_: NumberFormatException) {
                    result.add("${cpu.name}: N/A")
                }
            } else {
                result.add("${cpu.name}: offline or frequency not available")
            }
        }
        return result
    }

    fun getCpuTemp(): String {
        val line = readLine(CPU_TEMP_PATH)?.trim() ?: return "N/A"
        return try {
            val raw = line.toFloat()
            val c = raw / 1000f
            String.format("%.1f", c)
        } catch (_: NumberFormatException) {
            "N/A"
        }
    }

    private fun extractCpuNumber(cpuFolder: File): Int {
        val name = cpuFolder.name.replace("cpu", "")
        return name.toIntOrNull() ?: -1
    }

    private fun readLine(path: String): String? = try {
        BufferedReader(FileReader(path)).use { it.readLine() }
    } catch (_: IOException) {
        null
    }
}
