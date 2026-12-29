package com.example.audio

import com.example.R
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

    val (routeLabel, routeType, isExternal) = detectActiveOutputRoute(context, audioManager)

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
        title = context.getString(R.string.native_fm_rf_transmitter),
        status = if (diagnostics.hasInternalFmTransmitter) {
          CapabilityStatus.UNVERIFIED
        } else {
          CapabilityStatus.UNSUPPORTED
        },
        detail = if (diagnostics.hasInternalFmTransmitter) {
          context.getString(R.string.vendor_fm_tx_flag_found_but)
        } else {
          context.getString(R.string.no_internal_fm_transmitter_chip_or)
        },
      ),
      HardwareCapabilityItem(
        id = "fm_rx",
        title = context.getString(R.string.native_fm_radio_receiver_chip),
        status = if (hasFmRxFeature) CapabilityStatus.UNVERIFIED else CapabilityStatus.UNSUPPORTED,
        detail = if (hasFmRxFeature) {
          context.getString(R.string.vendor_tuner_feature_declared_though_android)
        } else {
          context.getString(R.string.no_accessible_oem_fm_receiver_api)
        },
      ),
      HardwareCapabilityItem(
        id = "external_fm",
        title = context.getString(R.string.external_12v_aux_usb_fm_modulator),
        status = CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED,
        detail = context.getString(R.string.match_any_87_5_108_0),
      ),
      HardwareCapabilityItem(
        id = "bluetooth",
        title = context.getString(R.string.bluetooth_car_audio_a2dp_ble),
        status = when {
          !hasBtHardware -> CapabilityStatus.UNSUPPORTED
          !hasBtConnectPerm -> CapabilityStatus.PERMISSION_REQUIRED
          else -> CapabilityStatus.SUPPORTED
        },
        detail = when {
          !hasBtHardware -> context.getString(R.string.device_reports_no_bluetooth_radio)
          !hasBtConnectPerm -> context.getString(R.string.bluetooth_hardware_present_grant_nearby_devices)
          hasBtAudioNow -> context.getString(R.string.connected_now, diagnostics.activeOutputLabel)
          else -> context.getString(R.string.bluetooth_audio_supported_pair_your_car)
        },
      ),
      HardwareCapabilityItem(
        id = "wired_aux",
        title = context.getString(R.string.wired_3_5mm_aux_line_output),
        status = if (hasWiredAuxNow) CapabilityStatus.SUPPORTED else CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED,
        detail = if (hasWiredAuxNow) {
          context.getString(R.string.wired_aux_headset_output_detected_right)
        } else {
          context.getString(R.string.plug_a_3_5mm_aux_cable)
        },
      ),
      HardwareCapabilityItem(
        id = "usb_audio",
        title = context.getString(R.string.usb_c_digital_audio_interface),
        status = when {
          hasUsbAudioNow -> CapabilityStatus.SUPPORTED
          hasUsbHost -> CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED
          else -> CapabilityStatus.UNSUPPORTED
        },
        detail = when {
          hasUsbAudioNow -> context.getString(R.string.usb_audio_interface_connected, diagnostics.activeOutputLabel)
          hasUsbHost -> context.getString(R.string.usb_host_supported_plug_into_a)
          else -> context.getString(R.string.usb_host_audio_output_not_declared)
        },
      ),
      HardwareCapabilityItem(
        id = "wifi",
        title = context.getString(R.string.wi_fi_worldwide_radio_streaming),
        status = if (hasWifiFeature) CapabilityStatus.SUPPORTED else CapabilityStatus.UNSUPPORTED,
        detail = if (isWifiConnected) {
          context.getString(R.string.connected_to_wi_fi_low_latency)
        } else {
          context.getString(R.string.wi_fi_radio_supported_or_streams)
        },
      ),
      HardwareCapabilityItem(
        id = "android_auto",
        title = context.getString(R.string.android_auto_mediasession_controls),
        status = if (hasAndroidAuto) CapabilityStatus.SUPPORTED else CapabilityStatus.UNVERIFIED,
        detail = if (hasAndroidAuto) {
          context.getString(R.string.android_auto_installed_mediasession_lock_screen)
        } else {
          context.getString(R.string.mediasession_steering_wheel_lock_screen_controls)
        },
      ),
      HardwareCapabilityItem(
        id = "mic",
        title = context.getString(R.string.live_broadcast_microphone_check),
        status = if (hasRecordPerm) CapabilityStatus.SUPPORTED else CapabilityStatus.PERMISSION_REQUIRED,
        detail = if (hasRecordPerm) {
          context.getString(R.string.microphone_permission_granted_for_optional_live)
        } else {
          context.getString(R.string.microphone_permission_only_requested_if_you)
        },
      ),
    )

    val interfaceNames = outputs.map { info ->
      val name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: context.getString(R.string.audio_interface)
      context.getString(R.string.type, name, info.type.toString())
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
    context: Context,
    stereoType: VehicleStereoType,
    diagnostics: HardwareDiagnostics,
    frequencyMhz: Double,
  ): List<CarConnectionPlan> {
    val freqStr = String.format(Locale.US, "%.1f MHz", frequencyMhz)
    val zeroGearPlan = CarConnectionPlan(
      methodTitle = context.getString(R.string.phone_speaker_cabin_mode_no_adapter),
      statusLabel = context.getString(R.string.ready_now_0),
      requiresExtraHardware = false,
      isRecommended = stereoType == VehicleStereoType.FM_ONLY && !diagnostics.isExternalCarRoute,
      steps = listOf(
        context.getString(R.string.mount_your_phone_securely_on_the),
        context.getString(R.string.tap_cabin_boost_on_the_tuner),
        context.getString(R.string.keep_screen_awake_enabled_for_one),
      ),
    )

    return when (stereoType) {
      VehicleStereoType.FM_ONLY -> listOf(
        zeroGearPlan,
        CarConnectionPlan(
          methodTitle = context.getString(R.string.external_12v_aux_fm_transmitter, freqStr),
          statusLabel = context.getString(R.string.external_hardware_required),
          requiresExtraHardware = true,
          isRecommended = true,
          steps = listOf(
            context.getString(R.string.tap_clear_channel_on_wavedeck_tuner, freqStr),
            context.getString(R.string.tune_your_car_s_fm_radio, freqStr),
            context.getString(R.string.keep_car_anti_whine_filter_on),
          ),
        ),
      )

      VehicleStereoType.AUX_CASSETTE -> listOf(
        CarConnectionPlan(
          methodTitle = context.getString(R.string.t_3_5mm_aux_cable_or_cassette),
          statusLabel = if (diagnostics.outputRouteType.contains("AUX")) "Connected Now" else "Zero-Adapter Audio",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            context.getString(R.string.plug_your_phone_or_usb_c),
            context.getString(R.string.switch_car_stereo_source_to_aux),
            context.getString(R.string.keep_car_anti_whine_on_if),
          ),
        ),
        zeroGearPlan,
      )

      VehicleStereoType.BLUETOOTH -> listOf(
        CarConnectionPlan(
          methodTitle = context.getString(R.string.car_bluetooth_a2dp_steering_wheel_controls),
          statusLabel = if (diagnostics.outputRouteType.contains("Bluetooth")) "Connected Now" else "Ready to Pair",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            context.getString(R.string.pair_your_smartphone_once_in_android),
            context.getString(R.string.wavedeck_detects_car_bluetooth_automatically_and),
            context.getString(R.string.use_your_car_steering_wheel_next),
          ),
        ),
        zeroGearPlan,
      )

      VehicleStereoType.USB_ANDROID_AUTO -> listOf(
        CarConnectionPlan(
          methodTitle = context.getString(R.string.usb_c_digital_car_audio),
          statusLabel = if (diagnostics.outputRouteType.contains("USB")) "Connected Now" else "Plug USB Cable",
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            context.getString(R.string.connect_your_phone_to_the_car),
            context.getString(R.string.select_usb_media_source_on_your),
            context.getString(R.string.enjoy_lossless_digital_playback_without_any),
          ),
        ),
        zeroGearPlan,
      )

      VehicleStereoType.WIFI_SMART_DISPLAY -> listOf(
        CarConnectionPlan(
          methodTitle = context.getString(R.string.wi_fi_smart_head_unit_stream),
          statusLabel = context.getString(R.string.network_audio_active),
          requiresExtraHardware = false,
          isRecommended = true,
          steps = listOf(
            context.getString(R.string.connect_phone_and_smart_car_head),
            context.getString(R.string.play_worldwide_radio_or_your_personal),
            context.getString(R.string.enable_low_bandwidth_mode_in_settings),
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

  private fun detectActiveOutputRoute(context: Context, audioManager: AudioManager?): RouteDetection {
    if (audioManager == null) {
      return RouteDetection(context.getString(R.string.device_audio_output), "Speaker", isExternal = false)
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
      return RouteDetection(context.getString(R.string.built_in_speaker), "Speaker", isExternal = false)
    }

    val productName = prioritized.productName?.toString()?.takeIf { it.isNotBlank() }
    val typeLabel = when (prioritized.type) {
      AudioDeviceInfo.TYPE_USB_DEVICE,
      AudioDeviceInfo.TYPE_USB_HEADSET -> context.getString(R.string.usb_c_audio)
      AudioDeviceInfo.TYPE_WIRED_HEADSET,
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
      AudioDeviceInfo.TYPE_AUX_LINE,
      AudioDeviceInfo.TYPE_LINE_ANALOG -> context.getString(R.string.t_3_5mm_aux_line_out)
      AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> context.getString(R.string.phone_speaker)
      AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
      AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> context.getString(R.string.car_bluetooth)
      else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (prioritized.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
          prioritized.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
      ) {
        context.getString(R.string.car_bluetooth_le)
      } else {
        context.getString(R.string.system_output)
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
