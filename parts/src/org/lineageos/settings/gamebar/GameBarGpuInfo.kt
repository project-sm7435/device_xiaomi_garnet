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

object GameBarGpuInfo {

    private const val GPU_USAGE_PATH = "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage"
    private const val GPU_CLOCK_PATH = "/sys/class/kgsl/kgsl-3d0/gpuclk"
    private const val GPU_TEMP_PATH = "/sys/class/kgsl/kgsl-3d0/temp"

    fun getGpuUsage(): String {
        val line = readLine(GPU_USAGE_PATH)?.replace("%", "")?.trim() ?: return "N/A"
        return line.toIntOrNull()?.toString() ?: "N/A"
    }

    fun getGpuClock(): String {
        val line = readLine(GPU_CLOCK_PATH)?.trim() ?: return "N/A"
        return try {
            val hz = line.toLong()
            val mhz = hz / 1_000_000L
            mhz.toString()
        } catch (_: NumberFormatException) {
            "N/A"
        }
    }

    fun getGpuTemp(): String {
        val line = readLine(GPU_TEMP_PATH)?.trim() ?: return "N/A"
        return try {
            val raw = line.toFloat()
            val c = raw / 1000f
            String.format("%.1f", c)
        } catch (_: NumberFormatException) {
            "N/A"
        }
    }

    private fun readLine(path: String): String? = try {
        BufferedReader(FileReader(path)).use { it.readLine() }
    } catch (_: IOException) {
        null
    }
}
