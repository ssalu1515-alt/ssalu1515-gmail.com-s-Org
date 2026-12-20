package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.localization.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.BroadcastOnPersonal
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.RadioDirectoryResult
import com.example.model.RadioCategory
import com.example.model.RadioStation
import com.example.ui.WaveDeckUiState
import com.example.ui.localization.AppStrings
import java.util.Locale

private data class QuickCountryFilter(val code: String?, val label: String)

private val QUICK_COUNTRIES = listOf(
  QuickCountryFilter(null, "All Countries"),
  QuickCountryFilter("SA", "Saudi Arabia"),
  QuickCountryFilter("AE", "UAE"),
  QuickCountryFilter("US", "USA"),
  QuickCountryFilter("GB", "UK"),
  QuickCountryFilter("PK", "Pakistan"),
  QuickCountryFilter("IN", "India"),
  QuickCountryFilter("TR", "Turkey"),
  QuickCountryFilter("FR", "France"),
  QuickCountryFilter("DE", "Germany"),
  QuickCountryFilter("JP", "Japan"),
)

@Composable
fun RadioExplorerScreen(
  state: WaveDeckUiState,
  strings: AppStrings,
  onSelectCategory: (RadioCategory) -> Unit,
  onSelectCountryCode: (String?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onRefreshDirectory: () -> Unit,
  onToggleLowBandwidth: () -> Unit,
  onPlayStation: (RadioStation) -> Unit,
  onToggleFavoriteStation: (RadioStation) -> Unit,
  onShareStation: (RadioStation) -> Unit,
  onReportBrokenStation: (RadioStation) -> Unit,
  onTogglePlayPause: () -> Unit,
  onOpenPersonalStation: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var detailStation by remember { mutableStateOf<RadioStation?>(null) }

  detailStation?.let { station ->
    StationDetailsSheet(
      station = station,
      isFavorite = state.settings.favoriteRadioStations.any { it.stationUuid == station.stationUuid },
      strings = strings,
      onPlay = {
        onPlayStation(station)
        detailStation = null
      },
      onToggleFavorite = { onToggleFavoriteStation(station) },
      onShare = { onShareStation(station) },
      onReportBroken = {
        onReportBrokenStation(station)
        detailStation = null
      },
      onDismiss = { detailStation = null },
    )
  }

  val displayedStations = state.visibleRadioStations
  val activeRadio = state.activeRadioStation
  val isLivePlaying = state.playback.isPlaying && state.activeTrack?.isLiveRadio == true

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Live Now Playing Radio Card + Personal 24/7 Station Entry
    item(key = "radio_hero_card", contentType = "radio_hero_card") {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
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
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = strings.worldwideRadio,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Speed,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = if (state.settings.lowLatencyMode) "\u2066250 ms\u2069" else stringResource(R.string.std),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }

          if (activeRadio != null) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              shape = MaterialTheme.shapes.medium,
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                StationLogoBox(
                  faviconUrl = activeRadio.faviconUrl,
                  isPlaying = isLivePlaying,
                  modifier = Modifier.size(50.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = activeRadio.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("active_radio_title"),
                  )
                  val liveSong = state.playback.liveMetadataTitle
                  Text(
                    text = when {
                      state.playback.isReconnecting -> stringResource(R.string.reconnecting_3, state.playback.reconnectAttempt)
                      !liveSong.isNullOrBlank() -> liveSong
                      else -> "${activeRadio.country.ifBlank { stringResource(R.string.radio_global) }} · ${activeRadio.codec} ${activeRadio.bitrateKbps}k"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                FilledIconButton(
                  onClick = onTogglePlayPause,
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("radio_hero_play_pause"),
                ) {
                  Icon(
                    imageVector = if (isLivePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isLivePlaying) strings.pauseAudio else strings.playDeckAudio,
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilledTonalButton(
              onClick = onOpenPersonalStation,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("open_personal_station_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.BroadcastOnPersonal,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.personalStation, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = onRefreshDirectory,
              modifier = Modifier
                .height(48.dp)
                .testTag("refresh_radio_directory_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.refresh_stations),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }

    // Search, Country Chips, Categories, Low Bandwidth Toggle
    item(key = "radio_filters_header", contentType = "radio_filters_header") {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = state.radioSearchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text(strings.searchRadioHint) },
          leadingIcon = {
            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
          },
          trailingIcon = {
            if (state.radioSearchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(imageVector = Icons.Rounded.Clear, contentDescription = stringResource(R.string.clear_search))
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("radio_search_input"),
        )

        // Category Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(RadioCategory.entries) { cat ->
            FilterChip(
              selected = state.radioCategory == cat,
              onClick = { onSelectCategory(cat) },
              label = { Text(cat.uiLabel()) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("radio_cat_${cat.name.lowercase(Locale.US)}"),
            )
          }
        }

        // Country Quick Filter
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(QUICK_COUNTRIES) { item ->
            val selected = state.selectedRadioCountryCode == item.code &&
              state.radioCategory != RadioCategory.FAVORITES &&
              state.radioCategory != RadioCategory.RECENT
            FilterChip(
              selected = selected,
              onClick = { onSelectCountryCode(item.code) },
              label = { Text(countryNameRes(item.code)?.let { stringResource(it) } ?: item.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
            )
          }
        }

        // Low-bandwidth toggle
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.medium,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.DataSaverOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
              )
              Column {
                Text(
                  text = strings.lowBandwidthMode,
                  style = MaterialTheme.typography.labelLarge,
                )
                Text(
                  text = stringResource(R.string.same_250_ms_low_latency_engine),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = state.settings.lowBandwidthRadio,
              onCheckedChange = { onToggleLowBandwidth() },
              modifier = Modifier.testTag("radio_low_bandwidth_switch"),
            )
          }
        }
      }
    }

    // Directory Body
    when (val dir = state.radioDirectoryResult) {
      is RadioDirectoryResult.Loading -> {
        if (state.radioCategory != RadioCategory.FAVORITES &&
          state.radioCategory != RadioCategory.RECENT
        ) {
          item {
            Column(
              modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(vertical = 32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator()
              Text(
                text = stringResource(R.string.loading_worldwide_live_radio_directory),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      is RadioDirectoryResult.Error -> {
        if (state.radioCategory != RadioCategory.FAVORITES &&
          state.radioCategory != RadioCategory.RECENT
        ) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.radio_directory_offline),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = stringResource(R.string.saved_favorites_recent_stations_and_built, dir.message),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Button(onClick = onRefreshDirectory) {
                  Text(stringResource(R.string.retry_directory))
                }
              }
            }
          }
        }
      }

      is RadioDirectoryResult.Success -> Unit
    }

    if (displayedStations.isEmpty() && state.radioDirectoryResult !is RadioDirectoryResult.Loading) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Radio,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = when (state.radioCategory) {
                RadioCategory.FAVORITES -> stringResource(R.string.no_favorite_radio_stations_yet)
                RadioCategory.RECENT -> stringResource(R.string.no_recently_played_radio_stations_yet)
                else -> stringResource(R.string.no_live_stations_matched_your_search)
              },
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
      }
    } else {
      items(
        items = displayedStations,
        key = { "${it.stationUuid}_${it.streamUrl}" },
        contentType = { "radio_station_row" },
      ) { station ->
        val isSelected = state.activeTrack?.id == "radio_${station.stationUuid}"
        val isFav = state.settings.favoriteRadioStations.any { it.stationUuid == station.stationUuid }
        RadioStationRow(
          station = station,
          isSelected = isSelected,
          isPlaying = isSelected && isLivePlaying,
          isFavorite = isFav,
          onPlay = { onPlayStation(station) },
          onShowDetails = { detailStation = station },
          onToggleFavorite = { onToggleFavoriteStation(station) },
          modifier = Modifier.widthIn(max = 640.dp),
        )
      }
    }
  }
}

@Composable
private fun RadioStationRow(
  station: RadioStation,
  isSelected: Boolean,
  isPlaying: Boolean,
  isFavorite: Boolean,
  onPlay: () -> Unit,
  onShowDetails: () -> Unit,
  onToggleFavorite: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (isSelected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    },
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(
      1.dp,
      if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onPlay)
      .testTag("radio_station_${station.stationUuid}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      StationLogoBox(
        faviconUrl = station.faviconUrl,
        isPlaying = isPlaying,
        modifier = Modifier.size(48.dp),
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = station.name,
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
          ),
          color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = listOfNotNull(
            station.country.takeIf { it.isNotBlank() },
            station.language.takeIf { it.isNotBlank() },
          ).joinToString(" · ").ifEmpty { stringResource(R.string.worldwide_live_radio) },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            shape = CircleShape,
          ) {
            Text(
              text = "${station.codec} ${station.bitrateKbps}k",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
          val firstTag = station.tags.split(",").firstOrNull()?.trim().orEmpty()
          if (firstTag.isNotEmpty()) {
            Text(
              text = firstTag,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      IconButton(
        onClick = onShowDetails,
        modifier = Modifier.size(48.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Info,
          contentDescription = stringResource(R.string.station_details),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.size(48.dp),
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = if (isFavorite) stringResource(R.string.remove_favorite) else stringResource(R.string.add_favorite),
          tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun StationLogoBox(
  faviconUrl: String,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(MaterialTheme.shapes.small)
      .background(MaterialTheme.colorScheme.surfaceVariant),
    contentAlignment = Alignment.Center,
  ) {
    if (faviconUrl.startsWith("http")) {
      val context = LocalContext.current
      val request = remember(context, faviconUrl) {
        ImageRequest.Builder(context)
          .data(faviconUrl)
          .size(128)
          .crossfade(false)
          .build()
      }
      AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Rounded.Radio,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    }
    if (isPlaying) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = stringResource(R.string.playing),
          tint = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationDetailsSheet(
  station: RadioStation,
  isFavorite: Boolean,
  strings: AppStrings,
  onPlay: () -> Unit,
  onToggleFavorite: () -> Unit,
  onShare: () -> Unit,
  onReportBroken: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = strings.stationDetails,
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = station.name,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = stringResource(
          R.string.station_country_language,
          station.country.ifBlank { stringResource(R.string.radio_global) },
          station.language.ifBlank { stringResource(R.string.radio_multi_language) },
        ),
        style = MaterialTheme.typography.bodyMedium,
      )
      Text(
        text = stringResource(R.string.stream_kbps_clicks, station.codec, station.bitrateKbps, station.clickCount),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (station.tags.isNotBlank()) {
        Text(
          text = stringResource(R.string.tags, station.tags),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Button(
        onClick = onPlay,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp),
      ) {
        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.listen_now_250_ms_low_latency))
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onToggleFavorite,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isFavorite) stringResource(R.string.saved) else stringResource(R.string.favorite))
        }
        OutlinedButton(
          onClick = onShare,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.shareStation)
        }
      }

      OutlinedButton(
        onClick = onReportBroken,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Flag,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(strings.reportBroken)
      }
    }
  }
}
