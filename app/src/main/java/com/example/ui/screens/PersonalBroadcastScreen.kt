package com.example.ui.screens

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
      title = { Text("Live Broadcast Mic Check") },
      text = {
        Text(
          "WaveDeck only accesses your microphone while this Live Mic Check is active to show input levels before going live on Icecast/AzuraCast. Audio is never uploaded silently or recorded in the background.",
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
          Text("Allow & Start")
        }
      },
      dismissButton = {
        TextButton(onClick = { showMicConsentDialog = false }) {
          Text("Cancel")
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
            text = "24/7 Server Broadcasting (Icecast / AzuraCast) streams continuously from your cloud server even when your phone sleeps. It is separate from short-range physical FM radio transmission.",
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
                text = stationName.ifBlank { "My 24/7 Station" },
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
                text = if (liveStatus.isLive) "ON AIR · ${liveStatus.listeners} listeners" else "STANDBY",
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
              text = "Now Spinning: ${liveStatus.currentTrackTitle}",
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
              Text("Check Server")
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
              Text("Listen Live")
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
            text = "Station Identity & Server Settings",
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
            label = { Text("Station Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = genre,
            onValueChange = { genre = it },
            label = { Text("Primary Genre") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = tagline,
            onValueChange = { tagline = it },
            label = { Text("Station Slogan / Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = streamUrl,
            onValueChange = { streamUrl = it },
            label = { Text("Unique Listen Stream URL (Icecast/AzuraCast)") },
            placeholder = { Text("https://radio.example.com/listen/station/radio.mp3") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("personal_stream_url_input"),
          )
          OutlinedTextField(
            value = statusApiUrl,
            onValueChange = { statusApiUrl = it },
            label = { Text("Status JSON Endpoint (AzuraCast API / Icecast status-json.xsl)") },
            placeholder = { Text("https://radio.example.com/api/nowplaying/station") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("Broadcast API / Source Key (Keystore Encrypted)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            leadingIcon = { Icon(imageVector = Icons.Rounded.Security, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
          )

          Text(text = "Stream Quality", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(64, 128, 192).forEach { br ->
              FilterChip(
                selected = bitrateKbps == br,
                onClick = { bitrateKbps = br },
                label = { Text("$br kbps") },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Public Directory Listing", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "Off = private authenticated car & family stream only",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(checked = isPublic, onCheckedChange = { isPublic = it })
          }

          Button(
            onClick = {
              onSaveConfig(
                cfg.copy(
                  stationName = stationName.trim().ifEmpty { "My WaveDeck 24/7 FM" },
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
            Text("Save Station Settings")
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
              text = "Live Host Microphone Check",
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
              Text(if (micCheckActive) "Stop Mic" else "Test Mic")
            }
          }
          LinearProgressIndicator(
            progress = { micLevel.coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp),
          )
          Text(
            text = if (micCheckActive) "Monitoring live mic input level cleanly." else "Respects explicit microphone permission before activating.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // AutoDJ / Scheduled Playlist Selector
    item {
      Text(
        text = "24/7 AutoDJ Rotation Queue (${cfg.scheduledTrackIds.size} selected)",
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
        Text("Back to Radio Explorer")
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
