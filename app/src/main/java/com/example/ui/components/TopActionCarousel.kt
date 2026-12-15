package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class TopActionItem(
  val id: String,
  val icon: ImageVector,
  val contentDescription: String,
  val testTag: String,
  val isSelected: Boolean,
  val hasActiveDot: Boolean = false,
  val onClick: () -> Unit,
)

/**
 * Floating glassmorphism top navigation bar inspired by Apple Liquid Glass.
 * Houses the WaveDeck brand title alongside the 2-visible scrollable circular action carousel
 * inside a translucent frosted glass capsule with specular caustic highlights and refractive rim.
 */
@Composable
fun FloatingGlassTopBar(
  title: String,
  items: List<TopActionItem>,
  modifier: Modifier = Modifier,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
  val surfaceBase = MaterialTheme.colorScheme.surface

  val glassShape = remember { RoundedCornerShape(36.dp) }

  val glassBodyBrush = remember(isDark, surfaceHigh, surfaceBase) {
    if (isDark) {
      Brush.verticalGradient(
        colors = listOf(
          surfaceHigh.copy(alpha = 0.70f),
          surfaceBase.copy(alpha = 0.58f),
          Color(0xFF0A0F1A).copy(alpha = 0.74f),
        ),
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.80f),
          Color(0xFFF3F7FD).copy(alpha = 0.66f),
          Color(0xFFE3ECF7).copy(alpha = 0.72f),
        ),
      )
    }
  }

  val glassRimBrush = remember(isDark, primaryColor, secondaryColor) {
    if (isDark) {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.48f),
          Color.White.copy(alpha = 0.14f),
          secondaryColor.copy(alpha = 0.28f),
        ),
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.95f),
          Color.White.copy(alpha = 0.45f),
          primaryColor.copy(alpha = 0.20f),
        ),
      )
    }
  }

  val dotBrush = remember(primaryColor) {
    Brush.radialGradient(
      colors = listOf(
        Color.White.copy(alpha = 0.85f),
        primaryColor,
      ),
    )
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.statusBars)
      .padding(horizontal = 14.dp, vertical = 6.dp),
  ) {
    Box(
      modifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxWidth()
        .shadow(
          elevation = 14.dp,
          shape = glassShape,
          ambientColor = if (isDark) Color.Black.copy(alpha = 0.70f) else Color(0xFF1E293B).copy(alpha = 0.20f),
          spotColor = if (isDark) primaryColor.copy(alpha = 0.20f) else Color(0xFF0F172A).copy(alpha = 0.16f),
        )
        .clip(glassShape)
        .background(glassBodyBrush)
        .drawWithCache {
          val corner = CornerRadius(36.dp.toPx(), 36.dp.toPx())
          val sheenBrush = Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = if (isDark) 0.16f else 0.44f),
              Color.Transparent,
              secondaryColor.copy(alpha = if (isDark) 0.09f else 0.06f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
          )
          val causticBrush = Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (isDark) 0.24f else 0.65f),
              Color.Transparent,
            ),
            startY = 0f,
            endY = size.height * 0.40f,
          )
          onDrawBehind {
            drawRoundRect(brush = sheenBrush, cornerRadius = corner)
            drawRoundRect(brush = causticBrush, cornerRadius = corner)
          }
        }
        .border(
          width = 1.25.dp,
          brush = glassRimBrush,
          shape = glassShape,
        ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(dotBrush),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        TopActionCarousel(items = items)
      }
    }
  }
}

/**
 * Horizontally scrollable Liquid Glass circular icon carousel for the top navigation bar.
 * Displays strictly 2 circular icons in view at a time, supports left/right snap scrolling,
 * and highlights the selected item with a glowing Liquid Glass circular lens.
 */
@Composable
fun TopActionCarousel(
  items: List<TopActionItem>,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val primaryColor = MaterialTheme.colorScheme.primary

  val selectedIndex = items.indexOfFirst { it.isSelected }
  LaunchedEffect(selectedIndex) {
    if (selectedIndex >= 0) {
      val layoutInfo = listState.layoutInfo
      val fullyVisibleIndices = layoutInfo.visibleItemsInfo
        .filter { it.offset >= 0 && (it.offset + it.size) <= layoutInfo.viewportEndOffset }
        .map { it.index }
      if (selectedIndex !in fullyVisibleIndices) {
        val targetIndex = (selectedIndex - 1).coerceIn(0, (items.size - 2).coerceAtLeast(0))
        listState.animateScrollToItem(targetIndex)
      }
    }
  }

  Box(
    modifier = modifier
      .clip(CircleShape)
      .background(
        color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.38f),
      )
      .border(
        width = 1.dp,
        color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
        shape = CircleShape,
      ),
  ) {
    // 48.dp + 6.dp + 48.dp = 102.dp -> strictly 2 circular icons visible at once
    LazyRow(
      state = listState,
      flingBehavior = snapFlingBehavior,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .width(102.dp)
        .height(48.dp)
        .testTag("top_icons_carousel"),
    ) {
      items(items, key = { it.id }) { item ->
        val circleScale by animateFloatAsState(
          targetValue = if (item.isSelected) 1.10f else 1.0f,
          animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
          ),
          label = "top_icon_scale_${item.id}",
        )
        val containerColor by animateColorAsState(
          targetValue = if (item.isSelected) {
            primaryColor.copy(alpha = 0.92f)
          } else if (isDark) {
            Color.White.copy(alpha = 0.09f)
          } else {
            Color.White.copy(alpha = 0.52f)
          },
          animationSpec = spring(stiffness = Spring.StiffnessMedium),
          label = "top_icon_bg_${item.id}",
        )
        val iconColor by animateColorAsState(
          targetValue = if (item.isSelected) {
            MaterialTheme.colorScheme.onPrimary
          } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
          },
          animationSpec = spring(stiffness = Spring.StiffnessMedium),
          label = "top_icon_tint_${item.id}",
        )
        val borderColor by animateColorAsState(
          targetValue = if (item.isSelected) {
            Color.White.copy(alpha = if (isDark) 0.75f else 0.92f)
          } else if (isDark) {
            Color.White.copy(alpha = 0.20f)
          } else {
            Color.White.copy(alpha = 0.80f)
          },
          animationSpec = spring(stiffness = Spring.StiffnessMedium),
          label = "top_icon_border_${item.id}",
        )

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
              role = Role.Button,
              onClickLabel = item.contentDescription,
              onClick = item.onClick,
            )
            .testTag(item.testTag),
        ) {
          Surface(
            shape = CircleShape,
            color = containerColor,
            border = BorderStroke(
              width = if (item.isSelected) 1.5.dp else 1.dp,
              color = borderColor,
            ),
            shadowElevation = if (item.isSelected) 6.dp else 0.dp,
            modifier = Modifier
              .size(40.dp)
              .graphicsLayer {
                scaleX = circleScale
                scaleY = circleScale
              },
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                  val topSpec = Brush.verticalGradient(
                    colors = listOf(
                      Color.White.copy(alpha = if (item.isSelected) 0.34f else if (isDark) 0.14f else 0.48f),
                      Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.55f,
                  )
                  onDrawBehind {
                    drawCircle(brush = topSpec)
                  }
                },
            ) {
              Icon(
                imageVector = item.icon,
                contentDescription = item.contentDescription,
                tint = iconColor,
                modifier = Modifier.size(20.dp),
              )
            }
          }

          if (item.hasActiveDot) {
            Surface(
              shape = CircleShape,
              color = if (item.isSelected) {
                MaterialTheme.colorScheme.onPrimary
              } else {
                primaryColor
              },
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.surface),
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(8.dp),
            ) {}
          }
        }
      }
    }
  }
}
