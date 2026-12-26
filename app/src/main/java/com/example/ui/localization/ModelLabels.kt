package com.example.ui.localization

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.TunerAudioSource
import com.example.model.AppThemeMode
import com.example.model.CapabilityStatus
import com.example.model.EqPreset
import com.example.model.FmRegion
import com.example.model.MediaFilter
import com.example.model.QuickSoundMode
import com.example.model.RadioCategory
import com.example.model.RepeatModeOption
import com.example.model.SpeakerProfile
import com.example.model.VehicleStereoType
import com.example.model.VideoFilter
import com.example.model.VideoResizeOption

// Display names for model enums. The enums keep their English `label` for logs, search and storage;
// screens show these localized names instead.

@get:StringRes
val FmRegion.labelRes: Int
  get() = when (this) {
    FmRegion.EUROPE_GLOBAL -> R.string.fm_region_label_europe_global
    FmRegion.SAUDI_ARABIA -> R.string.fm_region_label_saudi_arabia
    FmRegion.NORTH_AMERICA -> R.string.fm_region_label_north_america
    FmRegion.JAPAN -> R.string.fm_region_label_japan
  }

@Composable
fun FmRegion.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val CapabilityStatus.labelRes: Int
  get() = when (this) {
    CapabilityStatus.SUPPORTED -> R.string.capability_status_label_supported
    CapabilityStatus.UNSUPPORTED -> R.string.capability_status_label_unsupported
    CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED -> R.string.capability_status_label_external_hardware_required
    CapabilityStatus.PERMISSION_REQUIRED -> R.string.capability_status_label_permission_required
    CapabilityStatus.UNVERIFIED -> R.string.capability_status_label_unverified
  }

@Composable
fun CapabilityStatus.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val RadioCategory.labelRes: Int
  get() = when (this) {
    RadioCategory.TRENDING -> R.string.radio_category_label_trending
    RadioCategory.SAUDI_ARABIA -> R.string.radio_category_label_saudi_arabia
    RadioCategory.MUSIC -> R.string.radio_category_label_music
    RadioCategory.NEWS -> R.string.radio_category_label_news
    RadioCategory.SPORTS -> R.string.radio_category_label_sports
    RadioCategory.QURAN -> R.string.radio_category_label_quran
    RadioCategory.ENTERTAINMENT -> R.string.radio_category_label_entertainment
    RadioCategory.FAVORITES -> R.string.radio_category_label_favorites
    RadioCategory.RECENT -> R.string.radio_category_label_recent
  }

@Composable
fun RadioCategory.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val VehicleStereoType.labelRes: Int
  get() = when (this) {
    VehicleStereoType.FM_ONLY -> R.string.vehicle_stereo_type_label_fm_only
    VehicleStereoType.AUX_CASSETTE -> R.string.vehicle_stereo_type_label_aux_cassette
    VehicleStereoType.BLUETOOTH -> R.string.vehicle_stereo_type_label_bluetooth
    VehicleStereoType.USB_ANDROID_AUTO -> R.string.vehicle_stereo_type_label_usb_android_auto
    VehicleStereoType.WIFI_SMART_DISPLAY -> R.string.vehicle_stereo_type_label_wifi_smart_display
  }

@Composable
fun VehicleStereoType.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val VehicleStereoType.subtitleRes: Int
  get() = when (this) {
    VehicleStereoType.FM_ONLY -> R.string.vehicle_stereo_type_subtitle_fm_only
    VehicleStereoType.AUX_CASSETTE -> R.string.vehicle_stereo_type_subtitle_aux_cassette
    VehicleStereoType.BLUETOOTH -> R.string.vehicle_stereo_type_subtitle_bluetooth
    VehicleStereoType.USB_ANDROID_AUTO -> R.string.vehicle_stereo_type_subtitle_usb_android_auto
    VehicleStereoType.WIFI_SMART_DISPLAY -> R.string.vehicle_stereo_type_subtitle_wifi_smart_display
  }

@Composable
fun VehicleStereoType.uiSubtitle(): String = stringResource(subtitleRes)

@get:StringRes
val MediaFilter.labelRes: Int
  get() = when (this) {
    MediaFilter.ALL -> R.string.media_filter_label_all
    MediaFilter.AUDIO -> R.string.media_filter_label_audio
    MediaFilter.DEVICE -> R.string.media_filter_label_device
    MediaFilter.FAVORITES -> R.string.media_filter_label_favorites
    MediaFilter.VIDEO -> R.string.media_filter_label_video
  }

@Composable
fun MediaFilter.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val RepeatModeOption.labelRes: Int
  get() = when (this) {
    RepeatModeOption.ALL -> R.string.repeat_mode_option_label_all
    RepeatModeOption.ONE -> R.string.repeat_mode_option_label_one
    RepeatModeOption.OFF -> R.string.repeat_mode_option_label_off
  }

@Composable
fun RepeatModeOption.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val VideoFilter.labelRes: Int
  get() = when (this) {
    VideoFilter.ALL -> R.string.video_filter_label_all
    VideoFilter.DEVICE -> R.string.video_filter_label_device
    VideoFilter.FAVORITES -> R.string.video_filter_label_favorites
  }

@Composable
fun VideoFilter.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val VideoResizeOption.labelRes: Int
  get() = when (this) {
    VideoResizeOption.FIT -> R.string.video_resize_option_label_fit
    VideoResizeOption.FILL -> R.string.video_resize_option_label_fill
    VideoResizeOption.ZOOM -> R.string.video_resize_option_label_zoom
  }

@Composable
fun VideoResizeOption.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val SpeakerProfile.labelRes: Int
  get() = when (this) {
    SpeakerProfile.BALANCED -> R.string.speaker_profile_label_balanced
    SpeakerProfile.OLD_LOW_SPEAKER -> R.string.speaker_profile_label_old_low_speaker
    SpeakerProfile.GOOD_HIFI -> R.string.speaker_profile_label_good_hifi
    SpeakerProfile.CAR_CABIN -> R.string.speaker_profile_label_car_cabin
  }

@Composable
fun SpeakerProfile.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val SpeakerProfile.subtitleRes: Int
  get() = when (this) {
    SpeakerProfile.BALANCED -> R.string.speaker_profile_subtitle_balanced
    SpeakerProfile.OLD_LOW_SPEAKER -> R.string.speaker_profile_subtitle_old_low_speaker
    SpeakerProfile.GOOD_HIFI -> R.string.speaker_profile_subtitle_good_hifi
    SpeakerProfile.CAR_CABIN -> R.string.speaker_profile_subtitle_car_cabin
  }

@Composable
fun SpeakerProfile.uiSubtitle(): String = stringResource(subtitleRes)

@get:StringRes
val QuickSoundMode.labelRes: Int
  get() = when (this) {
    QuickSoundMode.OLD_LOW_SPEAKER_BOOST -> R.string.quick_sound_mode_label_old_low_speaker_boost
    QuickSoundMode.DEEP_BASS_CLEAN -> R.string.quick_sound_mode_label_deep_bass_clean
    QuickSoundMode.HIFI_CRISP -> R.string.quick_sound_mode_label_hifi_crisp
    QuickSoundMode.CAR_CLEAN_SAFE -> R.string.quick_sound_mode_label_car_clean_safe
  }

@Composable
fun QuickSoundMode.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val QuickSoundMode.subtitleRes: Int
  get() = when (this) {
    QuickSoundMode.OLD_LOW_SPEAKER_BOOST -> R.string.quick_sound_mode_subtitle_old_low_speaker_boost
    QuickSoundMode.DEEP_BASS_CLEAN -> R.string.quick_sound_mode_subtitle_deep_bass_clean
    QuickSoundMode.HIFI_CRISP -> R.string.quick_sound_mode_subtitle_hifi_crisp
    QuickSoundMode.CAR_CLEAN_SAFE -> R.string.quick_sound_mode_subtitle_car_clean_safe
  }

@Composable
fun QuickSoundMode.uiSubtitle(): String = stringResource(subtitleRes)

@get:StringRes
val EqPreset.labelRes: Int
  get() = when (this) {
    EqPreset.FLAT -> R.string.eq_preset_label_flat
    EqPreset.CAR_CLEAN -> R.string.eq_preset_label_car_clean
    EqPreset.OLD_SPEAKER_PRO -> R.string.eq_preset_label_old_speaker_pro
    EqPreset.DEEP_BASS -> R.string.eq_preset_label_deep_bass
    EqPreset.HIFI_STUDIO -> R.string.eq_preset_label_hifi_studio
    EqPreset.CAR_BASS -> R.string.eq_preset_label_car_bass
    EqPreset.CLUB_DANCE -> R.string.eq_preset_label_club_dance
    EqPreset.VOCAL -> R.string.eq_preset_label_vocal
    EqPreset.HIGHWAY -> R.string.eq_preset_label_highway
    EqPreset.ACOUSTIC -> R.string.eq_preset_label_acoustic
    EqPreset.ROCK_LIVE -> R.string.eq_preset_label_rock_live
    EqPreset.RNB_SOUL -> R.string.eq_preset_label_rnb_soul
    EqPreset.LOUNGE_NIGHT -> R.string.eq_preset_label_lounge_night
    EqPreset.PODCAST_NEWS -> R.string.eq_preset_label_podcast_news
    EqPreset.BASS_BOOSTER -> R.string.eq_preset_label_bass_booster
    EqPreset.BASS_REDUCER -> R.string.eq_preset_label_bass_reducer
    EqPreset.CLASSICAL -> R.string.eq_preset_label_classical
    EqPreset.DANCE -> R.string.eq_preset_label_dance
    EqPreset.ELECTRONIC -> R.string.eq_preset_label_electronic
    EqPreset.HIP_HOP -> R.string.eq_preset_label_hip_hop
    EqPreset.JAZZ -> R.string.eq_preset_label_jazz
    EqPreset.LATIN -> R.string.eq_preset_label_latin
    EqPreset.PIANO -> R.string.eq_preset_label_piano
    EqPreset.POP -> R.string.eq_preset_label_pop
    EqPreset.TREBLE_BOOSTER -> R.string.eq_preset_label_treble_booster
    EqPreset.TREBLE_REDUCER -> R.string.eq_preset_label_treble_reducer
    EqPreset.CUSTOM -> R.string.eq_preset_label_custom
  }

@Composable
fun EqPreset.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val TunerAudioSource.labelRes: Int
  get() = when (this) {
    TunerAudioSource.LIVE_FM -> R.string.tuner_audio_source_label_live_fm
    TunerAudioSource.DECK_AUDIO -> R.string.tuner_audio_source_label_deck_audio
  }

@Composable
fun TunerAudioSource.uiLabel(): String = stringResource(labelRes)

@get:StringRes
val AppThemeMode.labelRes: Int
  get() = when (this) {
    AppThemeMode.DARK -> R.string.app_theme_mode_label_dark
    AppThemeMode.LIGHT -> R.string.app_theme_mode_label_light
    AppThemeMode.AMOLED -> R.string.app_theme_mode_label_amoled
  }

@Composable
fun AppThemeMode.uiLabel(): String = stringResource(labelRes)

@StringRes
fun countryNameRes(code: String?): Int? = when (code) {
  null -> R.string.country_all
  "SA" -> R.string.country_sa
  "AE" -> R.string.country_ae
  "US" -> R.string.country_us
  "GB" -> R.string.country_gb
  "PK" -> R.string.country_pk
  "IN" -> R.string.country_in
  "TR" -> R.string.country_tr
  "FR" -> R.string.country_fr
  "DE" -> R.string.country_de
  "JP" -> R.string.country_jp
  else -> null
}

/**
 * Keeps [content] left-to-right in Arabic. Material guidance: playback controls, seek bars and
 * frequency dials describe time or frequency, not reading order, so they are not mirrored.
 */
@Composable
fun ForceLtr(content: @Composable () -> Unit) {
  androidx.compose.runtime.CompositionLocalProvider(
    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    content = content,
  )
}
