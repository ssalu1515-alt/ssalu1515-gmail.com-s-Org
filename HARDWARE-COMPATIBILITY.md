# Hardware Compatibility Matrix — WaveDeck

WaveDeck distinguishes strictly between verified capabilities, unsupported APIs, external gear requirements, permission-gated features, and unverified hardware.

| Capability | Status Determination | Technical Basis |
|---|---|---|
| **Native FM RF Transmitter** | `Unsupported` (or `Unverified` if OEM flag present) | Standard Android SDK provides no unprivileged RF broadcast API; never assumes FM RX implies FM TX. |
| **Native FM Receiver** | `Unsupported` / `Unverified` | Checked via `PackageManager` (`android.hardware.radio` / `fm.receiver`); OEM tuner chips are typically locked to system apps. |
| **External FM Modulator** | `External Hardware Required` | Compatible with any 12V cigarette-lighter, AUX, or USB-C FM transmitter (`87.5–108.0 MHz`). |
| **Bluetooth Car Audio** | `Supported` / `Permission Required` | Uses `FEATURE_BLUETOOTH` + `BLUETOOTH_CONNECT` runtime status + `AudioDeviceInfo` A2DP/BLE detection. |
| **Wired 3.5mm AUX / Line** | `Supported` / `External Hardware Required` | Live detection via `AudioDeviceInfo` (`TYPE_AUX_LINE`, `TYPE_WIRED_HEADSET`, `TYPE_LINE_ANALOG`). |
| **USB-C Audio** | `Supported` / `External Hardware Required` | Live detection via `AudioDeviceInfo` (`TYPE_USB_DEVICE`, `TYPE_USB_HEADSET`) + `FEATURE_USB_HOST`. |
| **Wi-Fi / Internet Radio** | `Supported` / `Unsupported` | Checked via `FEATURE_WIFI` and `ConnectivityManager` transport capabilities. |
| **Android Auto / Steering Controls** | `Supported` / `Unverified` | Media3 `MediaSessionService` active; projection app presence checked via `com.google.android.projection.gearhead`. |
| **Live Broadcast Mic Check** | `Permission Required` / `Supported` | Gated behind explicit consent dialog + `RECORD_AUDIO` runtime check. |

## Verification Disclosure
- **Verified in JVM / Robolectric:** DataStore persistence, FM region band math, DSP presets, Radio Browser JSON parsing, AzuraCast/Icecast status parsing, URL validation, and `CarConnect` recommendation logic.
- **Requires Physical Hardware Testing:** Actual vehicle Bluetooth A2DP/AVRCP steering buttons, 3.5mm AUX alternator ground-loop behavior, USB-C DAC handshakes, and OEM FM modulator pairing across Samsung, HONOR, Xiaomi, Pixel, OPPO, Vivo, and Motorola handsets.
