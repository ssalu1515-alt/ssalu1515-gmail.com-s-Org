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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

data class BottomNavItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

/**
 * Floating Liquid Glass bottom navigation bar inspired by Apple Liquid Glass.
 * Displays strictly 4 circular tab items in view at a time with left/right snap scrolling,
 * translucent frosted glass refraction, specular rim highlights, and a luminous selected circle.
 */
@Composable
fun BottomNavCarousel(
  items: List<BottomNavItem>,
  currentRoute: String,
  onSelectRoute: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
  val surfaceBase = MaterialTheme.colorScheme.surface

  val selectedIndex = items.indexOfFirst { it.route == currentRoute }
  LaunchedEffect(selectedIndex) {
    if (selectedIndex >= 0) {
      val layoutInfo = listState.layoutInfo
      val fullyVisibleIndices = layoutInfo.visibleItemsInfo
        .filter { it.offset >= 0 && (it.offset + it.size) <= layoutInfo.viewportEndOffset }
        .map { it.index }
      if (selectedIndex !in fullyVisibleIndices && items.isNotEmpty()) {
        val targetIndex = (selectedIndex - 1).coerceIn(0, (items.size - 4).coerceAtLeast(0))
        listState.animateScrollToItem(targetIndex)
      }
    }
  }

  val glassShape = remember { RoundedCornerShape(38.dp) }

  val glassBodyBrush = remember(isDark, surfaceHigh, surfaceBase) {
    if (isDark) {
      Brush.verticalGradient(
        colors = listOf(
          surfaceHigh.copy(alpha = 0.70f),
          surfaceBase.copy(alpha = 0.60f),
          Color(0xFF0A0F1A).copy(alpha = 0.76f),
        ),
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.80f),
          Color(0xFFF3F7FD).copy(alpha = 0.66f),
          Color(0xFFE3ECF7).copy(alpha = 0.74f),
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

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(horizontal = 14.dp, vertical = 10.dp),
  ) {
    Box(
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth()
        .shadow(
          elevation = 16.dp,
          shape = glassShape,
          ambientColor = if (isDark) Color.Black.copy(alpha = 0.72f) else Color(0xFF1E293B).copy(alpha = 0.24f),
          spotColor = if (isDark) primaryColor.copy(alpha = 0.22f) else Color(0xFF0F172A).copy(alpha = 0.18f),
        )
        .clip(glassShape)
        .background(glassBodyBrush)
        .drawWithCache {
          val cornerPx = 38.dp.toPx()
          val corner = CornerRadius(cornerPx, cornerPx)
          val sheenBrush = Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = if (isDark) 0.16f else 0.42f),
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
            endY = size.height * 0.36f,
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
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        val spacing = 6.dp
        val slotWidth = ((maxWidth - spacing * 3) / 4f).coerceAtLeast(52.dp)

        LazyRow(
          state = listState,
          flingBehavior = snapFlingBehavior,
          horizontalArrangement = Arrangement.spacedBy(spacing),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .width(maxWidth)
            .testTag("bottom_icons_carousel"),
        ) {
          items(items, key = { it.route }) { tab ->
            val isSelected = currentRoute == tab.route

            val circleScale by animateFloatAsState(
              targetValue = if (isSelected) 1.12f else 1.0f,
              animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
              ),
              label = "liquid_nav_scale_${tab.route}",
            )
            val circleFillColor by animateColorAsState(
              targetValue = if (isSelected) {
                primaryColor.copy(alpha = 0.92f)
              } else if (isDark) {
                Color.White.copy(alpha = 0.08f)
              } else {
                Color.White.copy(alpha = 0.45f)
              },
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
              label = "liquid_nav_bg_${tab.route}",
            )
            val iconColor by animateColorAsState(
              targetValue = if (isSelected) {
                MaterialTheme.colorScheme.onPrimary
              } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
              },
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
              label = "liquid_nav_tint_${tab.route}",
            )
            val borderColor by animateColorAsState(
              targetValue = if (isSelected) {
                Color.White.copy(alpha = if (isDark) 0.72f else 0.90f)
              } else if (isDark) {
                Color.White.copy(alpha = 0.18f)
              } else {
                Color.White.copy(alpha = 0.75f)
              },
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
              label = "liquid_nav_border_${tab.route}",
            )

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
              modifier = Modifier
                .width(slotWidth)
                .clip(RoundedCornerShape(26.dp))
                .clickable(
                  role = Role.Tab,
                  onClickLabel = tab.label,
                  onClick = { onSelectRoute(tab.route) },
                )
                .padding(vertical = 2.dp)
                .testTag("nav_tab_${tab.route}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = circleFillColor,
                  border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = borderColor,
                  ),
                  shadowElevation = if (isSelected) 8.dp else 0.dp,
                  modifier = Modifier
                    .size(41.dp)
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
                            Color.White.copy(alpha = if (isSelected) 0.34f else if (isDark) 0.14f else 0.45f),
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
                      imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                      tint = iconColor,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(1.dp))
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isSelected) {
                  primaryColor
                } else {
                  MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
