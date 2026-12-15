package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.CapabilityStatus
import com.example.model.CarConnectionPlan
import com.example.model.DeviceCompatibilityReport
import com.example.model.HardwareCapabilityItem
import com.example.model.HardwareDiagnostics
import com.example.model.VehicleStereoType
import java.util.Locale

object HardwareDiagnosticsHelper {

  fun registerRouteListener(
    context: Context,
    onRouteChanged: (HardwareDiagnostics) -> Unit,
  ): (() -> Unit) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      ?: return {}
    val callback = object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        onRouteChanged(inspect(context))
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        onRouteChanged(inspect(context))
      }
    }
    audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    return {
      try {
        audioManager.unregisterAudioDeviceCallback(callback)
      } catch (_: Throwable) {
      }
    }
  }

  fun inspect(context: Context): HardwareDiagnostics {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val pm = context.packageManager

    val sampleRate = audioManager
      ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
      ?.toIntOrNull()
      ?: 48000

    val framesPerBuffer = audioManager
      ?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
      ?.toIntOrNull()
      ?: 256

    val lowLatencySupported = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY) ||
      pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO)

    // Never assume FM reception means FM transmission is available.
    val hasInternalFmTx = pm.hasSystemFeature("android.hardware.fm.transmitter")

    val (routeLabel, routeType, isExternal) = detectActiveOutputRoute(audioManager)

    return HardwareDiagnostics(
      hasInternalFmTransmitter = hasInternalFmTx,
      activeOutputLabel = routeLabel,
      outputRouteType = routeType,
      audioSampleRateHz = sampleRate,
      bufferFrames = framesPerBuffer,
      lowLatencySupported = lowLatencySupported,
      isExternalCarRoute = isExternal,
    )
  }

  fun buildCompatibilityReport(context: Context): DeviceCompatibilityReport {
    val diagnostics = inspect(context)
    val pm = context.packageManager
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()

    val hasBtHardware = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
    val hasBtConnectPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
    val hasRecordPerm = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED

    val hasUsbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    val hasUsbAudioNow = outputs.any {
      it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY)
    }
    val hasWiredAuxNow = outputs.any {
      it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
        it.type == AudioDeviceInfo.TYPE_AUX_LINE ||
        it.type == AudioDeviceInfo.TYPE_LINE_ANALOG
    }
    val hasBtAudioNow = outputs.any {
      it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
    }

    val hasFmRxFeature = pm.hasSystemFeature("android.hardware.radio") ||
      pm.hasSystemFeature("android.hardware.fm.receiver")

    val hasWifiFeature = pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
    val isWifiConnected = hasActiveWifi(context)

    val hasAndroidAuto = try {
      pm.getPackageInfo("com.google.android.projection.gearhead", 0)
      true
    } catch (_: Throwable) {
      false
    }

    val capabilities = listOf(
      HardwareCapabilityItem(
        id = "fm_tx",
        title = "Native FM RF Transmitter",
        status = if (diagnostics.hasInternalFmTransmitter) {
          CapabilityStatus.UNVERIFIED
        } else {
          CapabilityStatus.UNSUPPORTED
        },
        detail = if (diagnostics.hasInternalFmTransmitter) {
          "Vendor FM TX flag found, but public Android SDK provides no unprivileged RF transmit API."
        } else {
          "No internal FM transmitter chip or public Android RF broadcast API. Use Bluetooth, AUX, USB, or an external FM modulator."
        },
      ),
      HardwareCapabilityItem(
        id = "fm_rx",
        title = "Native FM Radio Receiver Chip",
        status = if (hasFmRxFeature) CapabilityStatus.UNVERIFIED else CapabilityStatus.UNSUPPORTED,
        detail = if (hasFmRxFeature) {
          "Vendor tuner feature declared, though Android restricts raw chip access to preinstalled OEM apps. Reception never enables transmission."
        } else {
          "No accessible OEM FM receiver API reported. Worldwide Internet Radio works over Wi-Fi/mobile data instead."
        },
      ),
      HardwareCapabilityItem(
        id = "external_fm",
        title = "External 12V / AUX / USB FM Modulator",
        status = CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED,
        detail = "Match any 87.5–108.0 MHz FM modulator to your car stereo and WaveDeck's frequency dial with Anti-Whine clean headroom active.",
      ),
      HardwareCapabilityItem(
        id = "bluetooth",
        title = "Bluetooth Car Audio (A2DP / BLE)",
        status = when {
          !hasBtHardware -> CapabilityStatus.UNSUPPORTED
          !hasBtConnectPerm -> CapabilityStatus.PERMISSION_REQUIRED
          else -> CapabilityStatus.SUPPORTED
        },
        detail = when {
          !hasBtHardware -> "Device reports no Bluetooth radio."
          !hasBtConnectPerm -> "Bluetooth hardware present; grant Nearby Devices permission to inspect paired car head unit names."
          hasBtAudioNow -> "Connected now (${diagnostics.activeOutputLabel})."
          else -> "Bluetooth audio supported; pair your car stereo in Android settings."
        },
      ),
      HardwareCapabilityItem(
        id = "wired_aux",
        title = "Wired 3.5mm AUX / Line Output",
        status = if (hasWiredAuxNow) CapabilityStatus.SUPPORTED else CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED,
        detail = if (hasWiredAuxNow) {
          "Wired AUX / headset output detected right now with Anti-Whine protection."
        } else {
          "Plug a 3.5mm AUX cable (or USB-C to 3.5mm DAC dongle if your phone omits a headphone jack)."
        },
      ),
      HardwareCapabilityItem(
        id = "usb_audio",
        title = "USB-C Digital Audio Interface",
        status = when {
          hasUsbAudioNow -> CapabilityStatus.SUPPORTED
          hasUsbHost -> CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED
          else -> CapabilityStatus.UNSUPPORTED
        },
        detail = when {
          hasUsbAudioNow -> "USB audio interface connected (${diagnostics.activeOutputLabel})."
          hasUsbHost -> "USB Host supported; plug into a USB-audio car head unit or USB-C DAC."
          else -> "USB Host audio output not declared."
        },
      ),
      HardwareCapabilityItem(
        id = "wifi",
        title = "Wi-Fi & Worldwide Radio Streaming",
        status = if (hasWifiFeature) CapabilityStatus.SUPPORTED else CapabilityStatus.UNSUPPORTED,
        detail = if (isWifiConnected) {
          "Connected to Wi-Fi · Low-latency 250 ms streaming active."
        } else {
          "Wi-Fi radio supported (or streams over mobile cellular data)."
        },
      ),
      HardwareCapabilityItem(
        id = "android_auto",
        title = "Android Auto / MediaSession Controls",
        status = if (hasAndroidAuto) CapabilityStatus.SUPPORTED else CapabilityStatus.UNVERIFIED,
        detail = if (hasAndroidAuto) {
          "Android Auto installed; MediaSession lock-screen & steering wheel controls active."
        } else {
          "MediaSession steering-wheel & lock-screen controls active; Android Auto app not detected on this device."
        },
      ),
      HardwareCapabilityItem(
        id = "mic",
        title = "Live Broadcast Microphone Check",
        status = if (hasRecordPerm) CapabilityStatus.SUPPORTED else CapabilityStatus.PERMISSION_REQUIRED,
        detail = if (hasRecordPerm) {
          "Microphone permission granted for optional live broadcast mic level monitoring."
        } else {
          "Microphone permission only requested if you start Live Mic Check in Personal Radio."
        },
      ),
    )

    val interfaceNames = outputs.map { info ->
      val name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Audio Interface"
      "$name (type ${info.type})"
    }.distinct()

    return DeviceCompatibilityReport(
      manufacturer = Build.MANUFACTURER.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
      },
      model = Build.MODEL,
      hardware = Build.HARDWARE,
      androidVersion = Build.VERSION.RELEASE ?: "Android",
      sdkInt = Build.VERSION.SDK_INT,
      capabilities = capabilities,
      detectedInterfaces = interfaceNames,
      diagnostics = diagnostics,
    )
  }

  fun recommendCarConnectionPlans(
    stereoType: VehicleStereoType,
    diagnostics: HardwareDiagnostics,
    frequencyMhz: Double,
  ): List<CarConnectionPlan> {
    val freqStr = String.format(Locale.US, "%.1f MHz", frequencyMhz)
    val zeroGearPlan = CarConnectionPlan(
      methodTitle = "Phone Speaker Cabin Mode (No Adapter)",
      statusLabel = "Ready Now · $0",
      requiresExtraHardware = false,
      isRecommended = stereoType == VehicleStereoType.FM_ONLY && !diagnostics.isExternalCarRoute,
      steps = listOf(
        "Mount your phone securely on the car dashboard or vent holder.",
        "Tap Cabin Boost on the Tuner tab (+6.5 dB loudness & Highway EQ).",
        "Keep Screen Awake enabled for one-tap Driving Mode controls.",
      ),
    )

    return when (stereoType) {
      VehicleStereoType.FM_ONLY -> listOf(
        zeroGearPlan,
        CarConnectionPlan(
          methodTitle = "External 12V / AUX FM Transmitter ($freqStr)",
          statusLabel = "External Hardware Required",
          requiresExtraHardware = true,
          isRecommended = true,
          steps = listOf(
            "Tap Clear Channel on WaveDeck Tuner to pick a quiet station slot (currently $freqStr).",
            "Tune your car's FM radio AND the 12V/USB-C FM modulator to $freqStr.",
            "Keep Car Anti-Whine Filter ON (82% headroom, 0 dB loudness) and raise volume on the car stereo.",
          ),
        ),
      )

      VehicleStereoType.AUX_CASSETTE -> listOf(
        CarConnectionPlan(
          methodTitle = "3.5mm AUX Cable or Cassette Adapter",
          statusLabel = if (diagnostics.outputRouteType.contains("AUX")) "Connected Now" else "Zero-Adapter Audio",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            "Plug your phone (or USB-C to 3.5mm dongle) into the car AUX-IN jack.",
            "Switch car stereo source to AUX / TAPE.",
            "Keep Car Anti-Whine ON; if charging from 12V causes a buzz, unplug the charger or use a 3.5mm ground-loop isolator.",
          ),
        ),
        zeroGearPlan,
      )

      VehicleStereoType.BLUETOOTH -> listOf(
        CarConnectionPlan(
          methodTitle = "Car Bluetooth (A2DP / Steering Wheel Controls)",
          statusLabel = if (diagnostics.outputRouteType.contains("Bluetooth")) "Connected Now" else "Ready to Pair",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            "Pair your smartphone once in Android Settings > Bluetooth with your car stereo.",
            "WaveDeck detects Car Bluetooth automatically and keeps Anti-Whine clean headroom active.",
            "Use your car steering-wheel Next/Prev/Pause buttons or Driving Mode.",
          ),
        ),
        zeroGearPlan,
      )

      VehicleStereoType.USB_ANDROID_AUTO -> listOf(
        CarConnectionPlan(
          methodTitle = "USB-C Digital Car Audio",
          statusLabel = if (diagnostics.outputRouteType.contains("USB")) "Connected Now" else "Plug USB Cable",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            "Connect your phone to the car data USB port with a quality cable.",
            "Select USB / Media source on your infotainment display.",
            "Enjoy lossless digital playback without any alternator whine or FM interference.",
          ),
        ),
        zeroGearPlan,
      )

      VehicleStereoType.WIFI_SMART_DISPLAY -> listOf(
        CarConnectionPlan(
          methodTitle = "Wi-Fi / Smart Head Unit Stream",
          statusLabel = "Network Audio Active",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            "Connect phone and smart car head unit to the same Wi-Fi hotspot or Bluetooth link.",
            "Play worldwide radio or your personal 24/7 Icecast/AzuraCast station URL directly.",
            "Enable Low-Bandwidth mode in Settings if driving through weak cellular coverage.",
          ),
        ),
        zeroGearPlan,
      )
    }
  }

  private fun hasActiveWifi(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
  }

  private data class RouteDetection(
    val label: String,
    val typeLabel: String,
    val isExternal: Boolean,
  )

  private fun detectActiveOutputRoute(audioManager: AudioManager?): RouteDetection {
    if (audioManager == null) {
      return RouteDetection("Device Audio Output", "Speaker", isExternal = false)
    }
    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

    // Prioritize external car routes (USB-C, AUX/Line, Bluetooth) BEFORE Built-in Speaker
    val prioritized = outputs.firstOrNull { device ->
      device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
          device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY)
    } ?: outputs.firstOrNull { device ->
      device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
        device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
        device.type == AudioDeviceInfo.TYPE_AUX_LINE ||
        device.type == AudioDeviceInfo.TYPE_LINE_ANALOG
    } ?: outputs.firstOrNull { device ->
      device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
    } ?: outputs.firstOrNull { device ->
      device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    } ?: outputs.firstOrNull()

    if (prioritized == null) {
      return RouteDetection("Built-in Speaker", "Speaker", isExternal = false)
    }

    val productName = prioritized.productName?.toString()?.takeIf { it.isNotBlank() }
    val typeLabel = when (prioritized.type) {
      AudioDeviceInfo.TYPE_USB_DEVICE,
      AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C Audio"
      AudioDeviceInfo.TYPE_WIRED_HEADSET,
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
      AudioDeviceInfo.TYPE_AUX_LINE,
      AudioDeviceInfo.TYPE_LINE_ANALOG -> "3.5mm AUX / Line Out"
      AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
      AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
      AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Car Bluetooth"
      else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (prioritized.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
          prioritized.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
      ) {
        "Car Bluetooth LE"
      } else {
        "System Output"
      }
    }

    val isExternal = prioritized.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    val label = if (productName != null && isExternal) {
      "$productName ($typeLabel)"
    } else {
      typeLabel
    }

    return RouteDetection(label, typeLabel, isExternal)
  }
}
