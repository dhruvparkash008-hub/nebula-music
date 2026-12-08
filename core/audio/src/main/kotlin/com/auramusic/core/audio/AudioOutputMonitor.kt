package com.auramusic.core.audio

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.OutputMode
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.SoundConfig
import com.auramusic.core.model.Track
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class OutputDeviceType(val displayName: String) {
    PHONE_SPEAKER("Phone Speaker"),
    BLUETOOTH("Bluetooth"),
    WIRED_HEADPHONES("Wired Headphones"),
    USB_DAC("USB DAC")
}

@Singleton
class AudioOutputMonitor @Inject constructor(
    private val audioManager: AudioManager
) {
    private val _activeDeviceType = MutableStateFlow(OutputDeviceType.PHONE_SPEAKER)
    val activeDeviceType: StateFlow<OutputDeviceType> = _activeDeviceType.asStateFlow()

    private val _activeDeviceName = MutableStateFlow(OutputDeviceType.PHONE_SPEAKER.displayName)
    val activeDeviceName: StateFlow<String> = _activeDeviceName.asStateFlow()

    private val _audioInfo = MutableStateFlow(PlaybackAudioInfo())
    val audioInfo: StateFlow<PlaybackAudioInfo> = _audioInfo.asStateFlow()

    private val _pauseOnMuteEnabledState = MutableStateFlow(true)
    val pauseOnMuteEnabledState: StateFlow<Boolean> = _pauseOnMuteEnabledState.asStateFlow()
    var pauseOnMuteEnabled: Boolean
        get() = _pauseOnMuteEnabledState.value
        set(value) {
            _pauseOnMuteEnabledState.value = value
        }

    private val _resumeOnBluetoothEnabledState = MutableStateFlow(true)
    val resumeOnBluetoothEnabledState: StateFlow<Boolean> = _resumeOnBluetoothEnabledState.asStateFlow()
    var resumeOnBluetoothEnabled: Boolean
        get() = _resumeOnBluetoothEnabledState.value
        set(value) {
            _resumeOnBluetoothEnabledState.value = value
        }

    private val _automixEnabledState = MutableStateFlow(false)
    val automixEnabledState: StateFlow<Boolean> = _automixEnabledState.asStateFlow()
    var automixEnabled: Boolean
        get() = _automixEnabledState.value
        set(value) {
            _automixEnabledState.value = value
        }

    private val _bluetoothConnectedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val bluetoothConnectedEvents: SharedFlow<Unit> = _bluetoothConnectedEvents.asSharedFlow()

    private var lastTrack: Track? = null
    private var lastConfig: SoundConfig = SoundConfig()
    private var lastCodecOverride: String? = null
    private var lastSampleRateOverride: Int? = null
    private var lastBitDepthOverride: Int? = null
    private var lastBitrateOverride: Int? = null
    private var lastIsLosslessOverride: Boolean? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveDevice()
            if (addedDevices?.any { isBluetooth(it.type) } == true) {
                _bluetoothConnectedEvents.tryEmit(Unit)
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveDevice()
        }
    }

    init {
        refreshActiveDevice()
        audioManager.registerAudioDeviceCallback(
            deviceCallback,
            Handler(Looper.getMainLooper())
        )
    }

    fun refreshActiveDevice() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val detected = detectPrimaryOutput(outputs)
        _activeDeviceType.value = detected.first
        _activeDeviceName.value = detected.second
        recomputeAudioInfo()
    }

    fun updatePlaybackFormat(
        track: Track?,
        config: SoundConfig,
        codecOverride: String? = null,
        sampleRateOverride: Int? = null,
        bitDepthOverride: Int? = null,
        bitrateOverride: Int? = null,
        isLosslessOverride: Boolean? = null
    ) {
        lastTrack = track
        lastConfig = config
        if (codecOverride != null) lastCodecOverride = codecOverride
        if (sampleRateOverride != null) lastSampleRateOverride = sampleRateOverride
        if (bitDepthOverride != null) lastBitDepthOverride = bitDepthOverride
        if (bitrateOverride != null) lastBitrateOverride = bitrateOverride
        if (isLosslessOverride != null) lastIsLosslessOverride = isLosslessOverride
        recomputeAudioInfo()
    }

    fun updateVerifiedFormat(track: Track?, verified: VerifiedAudioFormat) {
        if (track != null) {
            lastTrack = track
        }
        lastCodecOverride = verified.codec
        lastSampleRateOverride = verified.sampleRateHz
        lastBitDepthOverride = verified.bitDepth
        lastBitrateOverride = verified.bitrateKbps
        lastIsLosslessOverride = verified.isLossless
        recomputeAudioInfo()
    }

    fun updateConfig(config: SoundConfig) {
        lastConfig = config
        recomputeAudioInfo()
    }

    fun clearFormatOverrides() {
        lastCodecOverride = null
        lastSampleRateOverride = null
        lastBitDepthOverride = null
        lastBitrateOverride = null
        lastIsLosslessOverride = null
    }

    fun release() {
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
    }

    private fun recomputeAudioInfo() {
        val track = lastTrack
        val codec = lastCodecOverride ?: track?.formatLabel ?: "OPUS"
        val sampleRate = lastSampleRateOverride ?: track?.sampleRateHz ?: 48000
        val bitDepth = lastBitDepthOverride ?: track?.bitDepth ?: 16
        val bitrate = lastBitrateOverride ?: track?.bitrateKbps ?: 160

        val upperCodec = codec.uppercase()
        val isLossless = lastIsLosslessOverride ?: (
            upperCodec in AudioFormatInspector.LOSSLESS_CODECS ||
                bitDepth >= 24 ||
                track?.sourceType == AudioSourceType.LOCAL_FLAC ||
                track?.sourceType == AudioSourceType.LOSSLESS_PROVIDER
            )

        val isBitPerfect = _activeDeviceType.value == OutputDeviceType.USB_DAC &&
            lastConfig.outputMode == OutputMode.BIT_PERFECT_DAC

        _audioInfo.value = PlaybackAudioInfo(
            codec = codec,
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            bitrateKbps = bitrate,
            isLossless = isLossless,
            isBitPerfectActive = isBitPerfect,
            outputDeviceName = _activeDeviceName.value
        )
    }

    private fun detectPrimaryOutput(devices: Array<AudioDeviceInfo>): Pair<OutputDeviceType, String> {
        val usbDevice = devices.firstOrNull { isUsbDac(it.type) }
        if (usbDevice != null) {
            val label = usbDevice.productName?.toString()?.takeIf { it.isNotBlank() }
                ?.let { "USB DAC ($it)" }
                ?: OutputDeviceType.USB_DAC.displayName
            return OutputDeviceType.USB_DAC to label
        }

        val wiredDevice = devices.firstOrNull { isWiredHeadphones(it.type) }
        if (wiredDevice != null) {
            return OutputDeviceType.WIRED_HEADPHONES to OutputDeviceType.WIRED_HEADPHONES.displayName
        }

        val btDevice = devices.firstOrNull { isBluetooth(it.type) }
        if (btDevice != null) {
            return OutputDeviceType.BLUETOOTH to detectBluetoothLabel(btDevice)
        }

        return OutputDeviceType.PHONE_SPEAKER to OutputDeviceType.PHONE_SPEAKER.displayName
    }

    private fun detectBluetoothLabel(btDevice: AudioDeviceInfo): String {
        val deviceName = btDevice.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
        val codecHint = detectBluetoothCodecHint(btDevice, deviceName)
        val baseName = deviceName ?: OutputDeviceType.BLUETOOTH.displayName

        return if (codecHint != null && !baseName.contains(codecHint, ignoreCase = true)) {
            "$baseName • $codecHint"
        } else {
            baseName
        }
    }

    private fun detectBluetoothCodecHint(btDevice: AudioDeviceInfo, deviceName: String?): String? {
        if (!deviceName.isNullOrBlank()) {
            when {
                deviceName.contains("LDAC", ignoreCase = true) -> return "LDAC"
                deviceName.contains("aptX HD", ignoreCase = true) ||
                    deviceName.contains("aptX-HD", ignoreCase = true) -> return "aptX HD"
                deviceName.contains("aptX", ignoreCase = true) -> return "aptX"
                deviceName.contains("LHDC", ignoreCase = true) -> return "LHDC"
                deviceName.contains("AAC", ignoreCase = true) -> return "AAC"
                deviceName.contains("SBC", ignoreCase = true) -> return "SBC"
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val profileFormats = runCatching {
                btDevice.audioProfiles.map { it.format }
            }.getOrDefault(emptyList())
            codecNameFromEncodings(profileFormats)?.let { return it }
        }

        val encodings = runCatching { btDevice.encodings.toList() }.getOrDefault(emptyList())
        return codecNameFromEncodings(encodings)
    }

    private fun codecNameFromEncodings(encodings: List<Int>): String? {
        for (encoding in encodings) {
            when (encoding) {
                AudioFormat.ENCODING_AAC_LC,
                AudioFormat.ENCODING_AAC_HE_V1,
                AudioFormat.ENCODING_AAC_HE_V2,
                AudioFormat.ENCODING_AAC_ELD,
                AudioFormat.ENCODING_AAC_XHE -> return "AAC"
                AudioFormat.ENCODING_OPUS -> return "Opus"
            }
        }
        return null
    }

    private fun isUsbDac(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_USB_ACCESSORY

    private fun isWiredHeadphones(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
            type == AudioDeviceInfo.TYPE_LINE_DIGITAL

    private fun isBluetooth(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && type == AudioDeviceInfo.TYPE_HEARING_AID) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
                return true
            }
        }
        return false
    }
}
