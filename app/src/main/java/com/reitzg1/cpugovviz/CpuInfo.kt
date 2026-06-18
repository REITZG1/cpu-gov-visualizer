package com.reitzg1.cpugovviz

data class CpuInfo(
    val coreCount: Int,
    val cores: List<CoreState>,
    val gpuFreq: Int = 0,
    val gpuLoad: Int = 0,
    val fps: Float = 0f
) {
    val gpuFreqMhz: Float get() = gpuFreq / 1000f
}

data class CoreState(
    val index: Int,
    val online: Boolean,
    val freqKhz: Int,
    val governor: String,
    val availableGovernors: List<String>,
    val minFreq: Int,
    val maxFreq: Int,
    val temp: Int
) {
    val freqMhz: Float get() = freqKhz / 1000f
    val usagePercent: Float get() = if (maxFreq > 0) (freqKhz.toFloat() / maxFreq) * 100f else 0f
}
