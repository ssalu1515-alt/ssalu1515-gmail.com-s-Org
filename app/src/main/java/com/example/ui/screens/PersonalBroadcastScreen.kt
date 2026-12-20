package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BroadcastOnPersonal
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.BroadcastServerType
import com.example.model.PersonalStationConfig
import com.example.ui.WaveDeckUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun PersonalBroadcastScreen(
  state: WaveDeckUiState,
  savedApiKey: String,
  onSaveConfig: (PersonalStationConfig, String) -> Unit,
  onCheckLiveServer: () -> Unit,
  onListenPersonalStream: () -> Unit,
  onToggleScheduledTrack: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val cfg = state.settings.personalStation
  var stationName by remember(cfg.stationName) { mutableStateOf(cfg.stationName) }
  var genre by remember(cfg.genre) { mutableStateOf(cfg.genre) }
  var tagline by remember(cfg.tagline) { mutableStateOf(cfg.tagline) }
  var isPublic by remember(cfg.isPublic) { mutableStateOf(cfg.isPublic) }
  var serverType by remember(cfg.serverType) { mutableStateOf(cfg.serverType) }
  var streamUrl by remember(cfg.streamUrl) { mutableStateOf(cfg.streamUrl) }
  var statusApiUrl by remember(cfg.statusApiUrl) { mutableStateOf(cfg.statusApiUrl) }
  var bitrateKbps by remember(cfg.bitrateKbps) { mutableStateOf(cfg.bitrateKbps) }
  var apiKey by remember(savedApiKey) { mutableStateOf(savedApiKey) }

  // Explicit microphone permission & consent for live mic level check
  val context = LocalContext.current
  var showMicConsentDialog by remember { mutableStateOf(false) }
  var micCheckActive by remember { mutableStateOf(false) }
  var micLevel by remember { mutableFloatStateOf(0f) }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      micCheckActive = true
    }
  }

  if (micCheckActive) {
    LaunchedEffect(Unit) {
      monitorMicLevel(context) { level ->
        micLevel = level
      }
    }
    DisposableEffect(Unit) {
      onDispose {
        micCheckActive = false
      }
    }
  }

  if (showMicConsentDialog) {
    AlertDialog(
      onDismissRequest = { showMicConsentDialog = false },
      title = { Text(stringResource(R.string.live_broadcast_mic_check)) },
      text = {
        Text(
          stringResource(R.string.wavedeck_only_accesses_your_microphone_while),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showMicConsentDialog = false
            val granted = ContextCompat.checkSelfPermission(
              context,
              Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
              micCheckActive = true
            } else {
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
        ) {
          Text(stringResource(R.string.allow_start))
        }
      },
      dismissButton = {
        TextButton(onClick = { showMicConsentDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  val builtInAudioTracks = remember(state.tracks) {
    state.tracks.filter { !it.isVideo && !it.isLiveRadio }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Text(
            text = stringResource(R.string.t_24_7_server_broadcasting_icecast_azuracast),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }
    }

    // Live Server Status Card
    item {
      val liveStatus = state.personalStationStatus
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.BroadcastOnPersonal,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stationName.ifBlank { stringResource(R.string.my_24_7_station) },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
            Surface(
              color = if (liveStatus.isLive) {
                MaterialTheme.colorScheme.tertiaryContainer
              } else {
                MaterialTheme.colorScheme.surfaceVariant
              },
              shape = MaterialTheme.shapes.small,
            ) {
              Text(
                text = if (liveStatus.isLive) stringResource(R.string.on_air_listeners, liveStatus.listeners) else stringResource(R.string.standby),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          Text(
            text = liveStatus.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (liveStatus.currentTrackTitle.isNotBlank()) {
            Text(
              text = stringResource(R.string.now_spinning, liveStatus.currentTrackTitle),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.secondary,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilledTonalButton(
              onClick = onCheckLiveServer,
              enabled = !liveStatus.isChecking,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("check_personal_server_button"),
            ) {
              if (liveStatus.isChecking) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.check_server))
            }
            Button(
              onClick = onListenPersonalStream,
              enabled = streamUrl.trim().startsWith("http"),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("listen_personal_station_button"),
            ) {
              Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.listen_live))
            }
          }
        }
      }
    }

    // Station Configuration Form
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.station_identity_server_settings),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BroadcastServerType.entries.forEach { type ->
              FilterChip(
                selected = serverType == type,
                onClick = { serverType = type },
                label = { Text(type.label) },
              )
            }
          }

          OutlinedTextField(
            value = stationName,
            onValueChange = { stationName = it },
            label = { Text(stringResource(R.string.station_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = genre,
            onValueChange = { genre = it },
            label = { Text(stringResource(R.string.primary_genre)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = tagline,
            onValueChange = { tagline = it },
            label = { Text(stringResource(R.string.station_slogan_description)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = streamUrl,
            onValueChange = { streamUrl = it },
            label = { Text(stringResource(R.string.unique_listen_stream_url_icecast_azuracast)) },
            placeholder = { Text("https://radio.example.com/listen/station/radio.mp3") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("personal_stream_url_input"),
          )
          OutlinedTextField(
            value = statusApiUrl,
            onValueChange = { statusApiUrl = it },
            label = { Text(stringResource(R.string.status_json_endpoint_azuracast_api_icecast)) },
            placeholder = { Text("https://radio.example.com/api/nowplaying/station") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text(stringResource(R.string.broadcast_api_source_key_keystore_encrypted)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            leadingIcon = { Icon(imageVector = Icons.Rounded.Security, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
          )

          Text(text = stringResource(R.string.stream_quality), style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(64, 128, 192).forEach { br ->
              FilterChip(
                selected = bitrateKbps == br,
                onClick = { bitrateKbps = br },
                label = { Text("\u2066$br kbps\u2069") },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(stringResource(R.string.public_directory_listing), style = MaterialTheme.typography.titleSmall)
              Text(
                text = stringResource(R.string.off_private_authenticated_car_family_stream),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(checked = isPublic, onCheckedChange = { isPublic = it })
          }

          val defaultStationName = stringResource(R.string.my_wavedeck_24_7_fm)
          Button(
            onClick = {
              onSaveConfig(
                cfg.copy(
                  stationName = stationName.trim().ifEmpty { defaultStationName },
                  genre = genre.trim(),
                  tagline = tagline.trim(),
                  isPublic = isPublic,
                  serverType = serverType,
                  streamUrl = streamUrl.trim(),
                  statusApiUrl = statusApiUrl.trim(),
                  bitrateKbps = bitrateKbps,
                ),
                apiKey,
              )
            },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("save_personal_station_button"),
          ) {
            Icon(imageVector = Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.save_station_settings))
          }
        }
      }
    }

    // Live Microphone Input Monitor (Explicit Permission)
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.live_host_microphone_check),
              style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(
              onClick = {
                if (micCheckActive) {
                  micCheckActive = false
                  micLevel = 0f
                } else {
                  showMicConsentDialog = true
                }
              },
            ) {
              Icon(
                imageVector = if (micCheckActive) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (micCheckActive) stringResource(R.string.stop_mic) else stringResource(R.string.test_mic))
            }
          }
          LinearProgressIndicator(
            progress = { micLevel.coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp),
          )
          Text(
            text = if (micCheckActive) stringResource(R.string.monitoring_live_mic_input_level_cleanly) else stringResource(R.string.respects_explicit_microphone_permission_before_a),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // AutoDJ / Scheduled Playlist Selector
    item {
      Text(
        text = stringResource(R.string.t_24_7_autodj_rotation_queue_selected, cfg.scheduledTrackIds.size),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      )
    }

    items(builtInAudioTracks, key = { it.id }) { track ->
      val checked = cfg.scheduledTrackIds.contains(track.id)
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = checked,
            onCheckedChange = { onToggleScheduledTrack(track.id) },
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.titleSmall)
            Text(
              text = "${track.artist} · ${track.genre}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      OutlinedButton(
        onClick = onBack,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .height(48.dp),
      ) {
        Text(stringResource(R.string.back_to_radio_explorer))
      }
    }
  }
}

@SuppressLint("MissingPermission")
private suspend fun monitorMicLevel(
  context: android.content.Context,
  onLevel: (Float) -> Unit,
) = withContext(Dispatchers.IO) {
  if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
    PackageManager.PERMISSION_GRANTED
  ) {
    return@withContext
  }
  val sampleRate = 16000
  val minBuf = AudioRecord.getMinBufferSize(
    sampleRate,
    AudioFormat.CHANNEL_IN_MONO,
    AudioFormat.ENCODING_PCM_16BIT,
  ).coerceAtLeast(1024)
  val recorder = try {
    AudioRecord(
      MediaRecorder.AudioSource.MIC,
      sampleRate,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
      minBuf,
    )
  } catch (_: Throwable) {
    null
  } ?: return@withContext

  val buffer = ShortArray(minBuf)
  try {
    recorder.startRecording()
    while (isActive) {
      val read = recorder.read(buffer, 0, buffer.size)
      if (read > 0) {
        var peak = 0
        for (i in 0 until read) {
          val v = abs(buffer[i].toInt())
          if (v > peak) peak = v
        }
        val norm = (peak / 18000f).coerceIn(0f, 1f)
        withContext(Dispatchers.Main) { onLevel(norm) }
      }
      delay(80L)
    }
  } catch (_: Throwable) {
  } finally {
    try {
      recorder.stop()
    } catch (_: Throwable) {
    }
    recorder.release()
  }
}
