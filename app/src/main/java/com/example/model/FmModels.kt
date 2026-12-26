package com.example.model

enum class FmRegion(
  val label: String,
  val minFreqMhz: Double,
  val maxFreqMhz: Double,
  val stepMhz: Double,
) {
  EUROPE_GLOBAL("EU / Global", 87.5, 108.0, 0.1),
  SAUDI_ARABIA("Saudi Arabia", 87.5, 108.0, 0.1),
  NORTH_AMERICA("US / Americas", 87.9, 107.9, 0.2),
  JAPAN("Japan", 76.0, 95.0, 0.1),
}

data class FmPresetSlot(
  val slotIndex: Int,
  val frequencyMhz: Double,
  val stationLabel: String,
)

data class HardwareDiagnostics(
  val hasInternalFmTransmitter: Boolean,
  val activeOutputLabel: String,
  val outputRouteType: String,
  val audioSampleRateHz: Int,
  val bufferFrames: Int,
  val lowLatencySupported: Boolean,
  val isExternalCarRoute: Boolean = false,
)

enum class CapabilityStatus(val label: String) {
  SUPPORTED("Supported"),
  UNSUPPORTED("Unsupported"),
  EXTERNAL_HARDWARE_REQUIRED("External Hardware Required"),
  PERMISSION_REQUIRED("Permission Required"),
  UNVERIFIED("Compatibility Unverified"),
}

data class HardwareCapabilityItem(
  val id: String,
  val title: String,
  val status: CapabilityStatus,
  val detail: String,
)

data class DeviceCompatibilityReport(
  val manufacturer: String,
  val model: String,
  val hardware: String,
  val androidVersion: String,
  val sdkInt: Int,
  val capabilities: List<HardwareCapabilityItem>,
  val detectedInterfaces: List<String>,
  val diagnostics: HardwareDiagnostics,
)

data class RadioStation(
  val stationUuid: String,
  val name: String,
  val country: String,
  val countryCode: String,
  val language: String,
  val tags: String,
  val streamUrl: String,
  val homepage: String = "",
  val faviconUrl: String = "",
  val codec: String = "MP3",
  val bitrateKbps: Int = 128,
  val votes: Int = 0,
  val clickCount: Int = 0,
  val isPersonalStation: Boolean = false,
) {
  fun toMediaTrackItem(): MediaTrackItem = MediaTrackItem(
    id = "radio_$stationUuid",
    title = name,
    subtitle = listOf(country, tags.split(",").firstOrNull()?.trim()).filterNotNull()
      .filter { it.isNotBlank() }.joinToString(" · ").ifEmpty { "Live Worldwide Radio" },
    uriString = streamUrl,
    isVideo = false,
    isBuiltInTone = false,
    isLiveRadio = true,
    artist = if (country.isNotBlank()) "$country · $codec ${bitrateKbps}k" else "$codec ${bitrateKbps}k",
    album = language.ifBlank { "Worldwide FM" },
    genre = tags.split(",").firstOrNull()?.trim()?.take(18)?.ifBlank { "Radio" } ?: "Radio",
    durationLabel = "LIVE",
    artworkUrl = faviconUrl.takeIf { it.startsWith("http") },
  )
}

enum class RadioCategory(val label: String, val tagQuery: String?, val countryCode: String?) {
  TRENDING("Trending", null, null),
  SAUDI_ARABIA("Saudi Arabia", null, "SA"),
  MUSIC("Music", "music", null),
  NEWS("News", "news", null),
  SPORTS("Sports", "sport", null),
  QURAN("Quran / Faith", "islam", null),
  ENTERTAINMENT("Pop / Talk", "pop", null),
  FAVORITES("Favorites", null, null),
  RECENT("Recent", null, null),
}

enum class VehicleStereoType(val label: String, val subtitle: String) {
  FM_ONLY("Standard FM/AM Stereo", "Older car without AUX, USB, or Bluetooth"),
  AUX_CASSETTE("3.5mm AUX or Tape Deck", "Car with AUX-in jack or cassette slot"),
  BLUETOOTH("Bluetooth Car Stereo", "Built-in Bluetooth A2DP or BT adapter"),
  USB_ANDROID_AUTO("USB Audio / Android Auto", "Modern infotainment with USB-C/A port"),
  WIFI_SMART_DISPLAY("Wi-Fi / Smart Head Unit", "Connected Android head unit or car hotspot"),
}

data class CarConnectionPlan(
  val methodTitle: String,
  val statusLabel: String,
  val requiresExtraHardware: Boolean,
  val isRecommended: Boolean,
  val steps: List<String>,
)

enum class BroadcastServerType(val label: String) {
  AZURACAST("AzuraCast"),
  ICECAST("Icecast"),
}

data class PersonalStationConfig(
  val stationName: String = "My WaveDeck 24/7 FM",
  val genre: String = "Car Mix & Talk",
  val tagline: String = "Independent 24/7 internet station",
  val isPublic: Boolean = false,
  val serverType: BroadcastServerType = BroadcastServerType.AZURACAST,
  val streamUrl: String = "",
  val statusApiUrl: String = "",
  val bitrateKbps: Int = 128,
  val scheduledTrackIds: List<String> = emptyList(),
)

data class PersonalStationLiveStatus(
  val isChecking: Boolean = false,
  val isReachable: Boolean = false,
  val isLive: Boolean = false,
  val listeners: Int = 0,
  val currentTrackTitle: String = "",
  val detectedBitrateKbps: Int = 0,
  val message: String = "Configure an Icecast or AzuraCast stream URL to monitor your 24/7 broadcast.",
)

enum class AppThemeMode(val label: String) {
  DARK("Dark Cockpit"),
  LIGHT("Daylight"),
  AMOLED("AMOLED Black"),
}

enum class AppLanguage(
  val code: String,
  val nativeName: String,
  val isRtl: Boolean,
) {
  EN("en", "English", false),
  AR("ar", "العربية", true),
  UR("ur", "اردو", true),
  ES("es", "Español", false),
  FR("fr", "Français", false),
  DE("de", "Deutsch", false),
  TR("tr", "Türkçe", false),
  HI("hi", "हिन्दी", false),
  ZH("zh", "中文", false),
}

data class MediaTrackItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val uriString: String,
  val isVideo: Boolean,
  val isBuiltInTone: Boolean = false,
  val isLiveRadio: Boolean = false,
  val isDeviceFile: Boolean = false,
  val sourceLabel: String = "Built-In",
  val artist: String = "WaveDeck Studio",
  val album: String = "Built-In Collection",
  val genre: String = "Audio",
  val durationLabel: String = "00:18",
  val artworkResId: Int? = null,
  val artworkUrl: String? = null,
)

data class EqBandState(
  val bandIndex: Int,
  val centerFreqHz: Int,
  val levelMb: Int,
  val minLevelMb: Int,
  val maxLevelMb: Int,
)

enum class MediaFilter(val label: String) {
  ALL("All"),
  AUDIO("Music"),
  DEVICE("Mobile"),
  FAVORITES("Favorites"),
  VIDEO("Video"),
}

enum class RepeatModeOption(val label: String) {
  ALL("Repeat All"),
  ONE("Repeat One"),
  OFF("Repeat Off"),
}

enum class VideoFilter(val label: String) {
  ALL("All Videos"),
  DEVICE("Mobile"),
  FAVORITES("Favorites"),
}

enum class VideoResizeOption(val label: String) {
  FIT("Fit"),
  FILL("Fill"),
  ZOOM("Zoom"),
}

enum class SpeakerProfile(
  val label: String,
  val subtitle: String,
  val bassCapStrength: Int,
) {
  BALANCED("Standard", "Balanced output for built-in speakers & headphones", 1000),
  OLD_LOW_SPEAKER("Old / Low Speaker", "Protects weak speakers from rattle while boosting punch & vocals", 650),
  GOOD_HIFI("Hi-Fi / Good Speaker", "Deep sub-bass, crisp treble air & full dynamic range", 1000),
  CAR_CABIN("Car Cabin", "Punchy low-mid warmth & road-noise clarity for car speakers", 900),
}

enum class QuickSoundMode(val label: String, val subtitle: String) {
  OLD_LOW_SPEAKER_BOOST("Old / Low Speakers", "Fix weak or tinny speakers with clean punch & clarity"),
  DEEP_BASS_CLEAN("Deep Bass Clean", "Heavy sub-bass & rich warmth with zero distortion"),
  HIFI_CRISP("Hi-Fi Studio Crisp", "Wide 3D soundstage & crystal detail for good speakers"),
  CAR_CLEAN_SAFE("Car Clean Safe", "Zero AUX/FM whine with safe car cabin balance"),
}

enum class EqPreset(val label: String, val bandRatios: List<Float>) {
  FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f)),
  CAR_CLEAN("Car Clean", listOf(0.18f, 0.11f, -0.01f, -0.17f, -0.36f, -0.60f)),
  OLD_SPEAKER_PRO("Old Speaker Fix", listOf(-0.12f, 0.34f, 0.48f, 0.37f, 0.43f, 0.16f)),
  DEEP_BASS("Deep Bass", listOf(0.84f, 0.64f, 0.30f, -0.04f, 0.10f, 0.28f)),
  HIFI_STUDIO("Hi-Fi Studio", listOf(0.36f, 0.24f, 0.14f, 0.09f, 0.22f, 0.46f)),
  CAR_BASS("Car Bass", listOf(0.68f, 0.46f, 0.17f, -0.08f, 0.11f, 0.38f)),
  CLUB_DANCE("Club & EDM", listOf(0.72f, 0.50f, 0.17f, -0.14f, 0.19f, 0.54f)),
  VOCAL("Vocal", listOf(-0.25f, 0f, 0.31f, 0.57f, 0.51f, 0.18f)),
  HIGHWAY("Highway", listOf(0.46f, 0.27f, 0.25f, 0.37f, 0.47f, 0.42f)),
  ACOUSTIC("Acoustic", listOf(0.34f, 0.26f, 0.20f, 0.17f, 0.26f, 0.26f)),
  ROCK_LIVE("Rock & Live", listOf(0.44f, 0.29f, 0.08f, -0.10f, 0.23f, 0.48f)),
  RNB_SOUL("R&B & Warm", listOf(0.58f, 0.43f, 0.27f, 0.14f, 0.17f, 0.24f)),
  LOUNGE_NIGHT("Night / Soft", listOf(0.32f, 0.28f, 0.20f, 0.12f, 0.08f, -0.12f)),
  PODCAST_NEWS("Voice & FM", listOf(-0.34f, -0.14f, 0.21f, 0.58f, 0.54f, 0.12f)),
  BASS_BOOSTER("Bass Booster", listOf(0.45f, 0.34f, 0.12f, 0f, 0f, 0f)),
  BASS_REDUCER("Bass Reducer", listOf(-0.45f, -0.34f, -0.12f, 0f, 0f, 0f)),
  CLASSICAL("Classical", listOf(0.32f, 0.22f, -0.08f, -0.08f, 0f, 0.26f)),
  DANCE("Dance", listOf(0.30f, 0.42f, 0.18f, 0f, 0.14f, 0.26f)),
  ELECTRONIC("Electronic", listOf(0.30f, 0.24f, 0f, -0.12f, 0.10f, 0.34f)),
  HIP_HOP("Hip-Hop", listOf(0.36f, 0.26f, 0.06f, -0.06f, 0.08f, 0.20f)),
  JAZZ("Jazz", listOf(0.26f, 0.18f, 0.10f, -0.10f, 0f, 0.26f)),
  LATIN("Latin", listOf(0.30f, 0.16f, 0f, -0.08f, -0.06f, 0.32f)),
  PIANO("Piano", listOf(0.16f, 0.10f, 0f, 0.14f, 0.20f, 0.24f)),
  POP("Pop", listOf(-0.08f, 0f, 0.14f, 0.28f, 0.22f, -0.06f)),
  TREBLE_BOOSTER("Treble Booster", listOf(0f, 0f, 0f, 0.08f, 0.26f, 0.45f)),
  TREBLE_REDUCER("Treble Reducer", listOf(0f, 0f, 0f, -0.08f, -0.26f, -0.45f)),
  CUSTOM("Custom", emptyList()),
}

data class UserAccount(
  val email: String = "",
  val displayName: String = "",
  val isAuthenticated: Boolean = false,
  val signedInAtMs: Long = 0L,
  val authProvider: String = "email",
)

data class CustomCloudApp(
  val id: String,
  val name: String,
  val url: String,
  val category: String = "Added Cloud App",
  val defaultDesktopMode: Boolean = false,
)

data class CustomEqPreset(
  val id: String,
  val name: String,
  val bandLevelsMb: List<Int>,
  val bassBoost: Int = 200,
  val warmthBoost: Int = 0,
  val clarityBoost: Int = 0,
  val virtualizerStrength: Int = 0,
  val loudnessGainMb: Int = 0,
  val speakerProfile: SpeakerProfile = SpeakerProfile.BALANCED,
)


