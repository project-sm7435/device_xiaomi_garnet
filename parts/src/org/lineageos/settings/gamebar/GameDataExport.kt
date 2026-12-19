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

import android.os.Environment
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GameDataExport private constructor() {

    private var mCapturing = false
    private val mStatsRows = mutableListOf<Array<String>>()

    fun startCapture() {
        mCapturing = true
        mStatsRows.clear()
        mStatsRows.add(CSV_HEADER)
    }

    fun stopCapture() {
        mCapturing = false
    }

    fun isCapturing(): Boolean = mCapturing

    fun addOverlayData(
        dateTime: String,
        packageName: String,
        fps: String,
        batteryTemp: String,
        cpuUsage: String,
        cpuTemp: String,
        gpuUsage: String,
        gpuClock: String,
        gpuTemp: String
    ) {
        if (!mCapturing) return
        mStatsRows.add(
            arrayOf(
                dateTime,
                packageName,
                fps,
                batteryTemp,
                cpuUsage,
                cpuTemp,
                gpuUsage,
                gpuClock,
                gpuTemp
            )
        )
    }

    @Suppress("DEPRECATION")
    fun exportDataToCsv() {
        if (mStatsRows.size <= 1) return
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val outFile = File(Environment.getExternalStorageDirectory(), "GameBar_log_$timeStamp.csv")

        try {
            BufferedWriter(FileWriter(outFile, true)).use { bw ->
                for (row in mStatsRows) {
                    bw.write(toCsvLine(row))
                    bw.newLine()
                }
                bw.flush()
            }
        } catch (_: IOException) {
        }
    }

    private fun toCsvLine(columns: Array<String>): String = columns.joinToString(",")

    companion object {
        @Volatile
        private var sInstance: GameDataExport? = null

        fun getInstance(): GameDataExport =
            sInstance ?: synchronized(this) {
                sInstance ?: GameDataExport().also { sInstance = it }
            }

        private val CSV_HEADER = arrayOf(
            "DateTime",
            "PackageName",
            "FPS",
            "Battery_Temp",
            "CPU_Usage",
            "CPU_Temp",
            "GPU_Usage",
            "GPU_Clock",
            "GPU_Temp"
        )
    }
}
