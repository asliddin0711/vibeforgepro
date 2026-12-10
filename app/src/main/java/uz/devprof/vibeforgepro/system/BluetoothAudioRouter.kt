package uz.devprof.vibeforgepro.system

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OutputDeviceType(val label: String) {
    SPEAKER("📱 Telefon Dinamigi"),
    HEADPHONES("🎧 Quloqchin Ulangan"),
    BLUETOOTH_CAR("🚗 Bluetooth / Avto Ulangan")
}

object BluetoothAudioRouter {

    private val _currentDevice = MutableStateFlow(OutputDeviceType.SPEAKER)
    val currentDevice = _currentDevice.asStateFlow()

    fun startMonitoring(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        updateState(am)

        am.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                updateState(am)
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                updateState(am)
            }
        }, null)
    }

    private fun updateState(am: AudioManager) {
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        var detected = OutputDeviceType.SPEAKER
        for (dev in devices) {
            when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> {
                    detected = OutputDeviceType.BLUETOOTH_CAR
                    break
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET -> {
                    detected = OutputDeviceType.HEADPHONES
                }
            }
        }
        _currentDevice.value = detected
    }
}
