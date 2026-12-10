package uz.devprof.vibeforgepro.system

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import uz.devprof.vibeforgepro.bridge.NativeAudioBridge
import uz.devprof.vibeforgepro.model.HardwareTelemetry

class HardwareMonitor(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun readAndSyncTelemetry(): HardwareTelemetry {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val availMb = memInfo.availMem / (1024L * 1024L)

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager.currentThermalStatus
        } else {
            0
        }

        NativeAudioBridge.nativeUpdateHardwareState(availMb, thermal)
        val threads = NativeAudioBridge.nativeGetOptimalThreads()

        return HardwareTelemetry(
            totalRamGb = totalGb,
            availableRamMb = availMb,
            thermalStatus = thermal,
            activeThreads = threads
        )
    }
}
