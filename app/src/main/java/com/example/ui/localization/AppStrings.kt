package com.example.ui.localization

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R

data class AppStrings(
  val navTuner: String,
  val navRadio: String,
  val navAudio: String,
  val navVideo: String,
  val navEq: String,
  val drivingMode: String,
  val carConnect: String,
  val personalStation: String,
  val hardwareReport: String,
  val settingsTitle: String,
  val worldwideRadio: String,
  val searchRadioHint: String,
  val lowBandwidthMode: String,
  val playDeckAudio: String,
  val pauseAudio: String,
  val exitDrivingMode: String,
  val stationDetails: String,
  val reportBroken: String,
  val shareStation: String,
)

object AppLocalization {
  /** Text for the current app language, read from values/ and values-ar/ string resources. */
  @Composable
  fun current(): AppStrings = AppStrings(
    navTuner = stringResource(R.string.ui_nav_tuner),
    navRadio = stringResource(R.string.ui_nav_radio),
    navAudio = stringResource(R.string.ui_nav_audio),
    navVideo = stringResource(R.string.ui_nav_video),
    navEq = stringResource(R.string.ui_nav_eq),
    drivingMode = stringResource(R.string.ui_driving_mode),
    carConnect = stringResource(R.string.ui_car_connect),
    personalStation = stringResource(R.string.ui_personal_station),
    hardwareReport = stringResource(R.string.ui_hardware_report),
    settingsTitle = stringResource(R.string.ui_settings_title),
    worldwideRadio = stringResource(R.string.ui_worldwide_radio),
    searchRadioHint = stringResource(R.string.ui_search_radio_hint),
    lowBandwidthMode = stringResource(R.string.ui_low_bandwidth_mode),
    playDeckAudio = stringResource(R.string.ui_play_deck_audio),
    pauseAudio = stringResource(R.string.ui_pause_audio),
    exitDrivingMode = stringResource(R.string.ui_exit_driving_mode),
    stationDetails = stringResource(R.string.ui_station_details),
    reportBroken = stringResource(R.string.ui_report_broken),
    shareStation = stringResource(R.string.ui_share_station),
  )
}
