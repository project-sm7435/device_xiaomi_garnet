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
import java.io.FileReader
import java.io.IOException

object GameBarMemInfo {

    fun getRamUsage(): String {
        var memTotal = 0L
        var memAvailable = 0L

        try {
            BufferedReader(FileReader("/proc/meminfo")).use { br ->
                var line: String?
                while (br.readLine().also { line = it } != null) {
                    val l = line!!
                    if (l.startsWith("MemTotal:")) {
                        memTotal = parseMemValue(l)
                    } else if (l.startsWith("MemAvailable:")) {
                        memAvailable = parseMemValue(l)
                    }
                    if (memTotal > 0 && memAvailable > 0) break
                }
            }
        } catch (_: IOException) {
            return "N/A"
        }

        if (memTotal == 0L) return "N/A"

        val usedKb = memTotal - memAvailable
        val usedMb = usedKb / 1024L
        return usedMb.toString()
    }

    private fun parseMemValue(line: String): Long {
        val parts = line.split(Regex("\\s+"))
        if (parts.size < 3) return 0L
        return parts[1].toLongOrNull() ?: 0L
    }

    fun getRamSpeed(): String {
        val path = "/sys/devices/system/cpu/bus_dcvs/DDR/cur_freq"
        try {
            BufferedReader(FileReader(path)).use { br ->
                val line = br.readLine()
                if (!line.isNullOrEmpty()) {
                    try {
                        val khz = line.trim().toInt()
                        val mhz = khz / 1000f
                        return if (mhz >= 1000f) {
                            String.format("%.3f GHz", mhz / 1000f)
                        } else {
                            String.format("%.0f MHz", mhz)
                        }
                    } catch (_: NumberFormatException) {
                    }
                }
            }
        } catch (_: IOException) {
        }
        return "N/A"
    }

    fun getRamTemp(): String {
        val path = "/sys/class/thermal/thermal_zone27/temp"
        try {
            BufferedReader(FileReader(path)).use { br ->
                val line = br.readLine()
                if (!line.isNullOrEmpty()) {
                    try {
                        val raw = line.trim().toInt()
                        val c = raw / 1000f
                        return String.format("%.1f°C", c)
                    } catch (_: NumberFormatException) {
                    }
                }
            }
        } catch (_: IOException) {
        }
        return "N/A"
    }
}
