package com.reitzg1.cpugovviz

import java.io.BufferedReader
import java.io.InputStreamReader

object CpuReader {

    private val CPU_DIR = "/sys/devices/system/cpu"

    private fun readFile(path: String): String? {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat $path 2>/dev/null || echo ''"))
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readLine() }
        } catch (_: Exception) { null }
    }

    private fun readLines(path: String): List<String> {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat $path 2>/dev/null"))
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readLines() }
        } catch (_: Exception) { emptyList() }
    }

    private fun writeFile(path: String, value: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "echo '$value' > $path 2>/dev/null"))
            process.waitFor() == 0
        } catch (_: Exception) { false }
    }

    fun readCpuInfo(): CpuInfo {
        val coreCount = readFile("$CPU_DIR/present")?.let {
            val parts = it.split("-")
            if (parts.size == 2) parts[1].trim().toIntOrNull()?.plus(1) else null
        } ?: readOnlineCores().size.coerceAtLeast(1)

        val onlineIndices = readOnlineCoreIndices()
        val cores = (0 until coreCount).map { index ->
            val online = index in onlineIndices
            if (online) readCoreState(index) else CoreState(
                index = index,
                online = false,
                freqKhz = 0,
                governor = "offline",
                availableGovernors = emptyList(),
                minFreq = 0,
                maxFreq = 0,
                temp = 0
            )
        }

        return CpuInfo(coreCount = coreCount, cores = cores)
    }

    private fun readOnlineCoreIndices(): Set<Int> {
        return readFile("$CPU_DIR/online")?.let {
            it.split(",").flatMap { part ->
                val range = part.trim().split("-")
                if (range.size == 2) {
                    val s = range[0].toIntOrNull() ?: return@let null
                    val e = range[1].toIntOrNull() ?: return@let null
                    (s..e).toList()
                } else {
                    part.trim().toIntOrNull()?.let { listOf(it) } ?: return@let null
                }
            }?.toSet()
        } ?: setOf(0)
    }

    private fun readOnlineCores(): List<Int> {
        return readLines("$CPU_DIR/cpu*/online").mapNotNull { it.trim().let { v -> if (v == "1") 1 else null } }
    }

    private fun readCoreState(index: Int): CoreState {
        val base = "$CPU_DIR/cpu$index/cpufreq"
        return CoreState(
            index = index,
            online = true,
            freqKhz = readFile("$base/scaling_cur_freq")?.trim()?.toIntOrNull() ?: 0,
            governor = readFile("$base/scaling_governor")?.trim() ?: "unknown",
            availableGovernors = readFile("$base/scaling_available_governors")?.trim()?.split(" ") ?: emptyList(),
            minFreq = readFile("$base/scaling_min_freq")?.trim()?.toIntOrNull() ?: 0,
            maxFreq = readFile("$base/scaling_max_freq")?.trim()?.toIntOrNull() ?: 0,
            temp = readThermal(index)
        )
    }

    private fun readThermal(index: Int): Int {
        val thermalPaths = listOf(
            "$CPU_DIR/cpu$index/cooling_device0/cur_state",
            "/sys/class/thermal/thermal_zone0/temp"
        )
        for (p in thermalPaths) {
            val v = readFile(p)?.trim()?.toIntOrNull()
            if (v != null) return if (v > 1000) v / 1000 else v
        }
        return 0
    }

    fun setGovernor(index: Int, governor: String): Boolean {
        return writeFile("$CPU_DIR/cpu$index/cpufreq/scaling_governor", governor)
    }

    fun setMaxFreq(index: Int, freqKhz: Int): Boolean {
        return writeFile("$CPU_DIR/cpu$index/cpufreq/scaling_max_freq", freqKhz.toString())
    }

    fun setMinFreq(index: Int, freqKhz: Int): Boolean {
        return writeFile("$CPU_DIR/cpu$index/cpufreq/scaling_min_freq", freqKhz.toString())
    }
}
