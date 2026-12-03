package com.photoclean.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.photoclean.app.data.model.MonthSummary
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils

/**
 * Circular darkroom control button honoring Android's 48dp minimum touch target.
 */
@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size.coerceAtLeast(44.dp))
            .clip(CircleShape)
            .background(DarkroomTokens.GlassFill)
            .border(1.dp, DarkroomTokens.GlassBorder, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        content()
    }
}

/**
 * Pill darkroom control button with accessible touch height.
 */
@Composable
fun GlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    horizontalPadding: Dp = 18.dp,
    verticalPadding: Dp = 12.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .clip(CircleShape)
            .background(if (enabled) DarkroomTokens.GlassFill else DarkroomTokens.GlassFill.copy(alpha = 0.4f))
            .border(1.dp, DarkroomTokens.GlassBorder, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        content = content
    )
}

/**
 * Signature FlipYear 3D Hardcover Book Cover:
 * - Straight left spine (4dp radius), rounded right corners (18-22dp)
 * - Protruding white page block furthest right
 * - Vivid colored spine band protruding between cover and pages
 * - Full-bleed cover photo + subtle top scrim + bold serif year overlay
 */
@Composable
fun Yearbook3DCover(
    yearLabel: String,
    coverPhoto: PhotoItem?,
    bandColor: Color,
    modifier: Modifier = Modifier,
    width: Dp = 176.dp,
    height: Dp = 204.dp
) {
    val coverShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp)
    val bandShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 22.dp, bottomEnd = 22.dp)
    val pageShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 24.dp, bottomEnd = 24.dp)

    Box(modifier = modifier.width(width + 22.dp).height(height)) {
        // Protruding White Page Block furthest right
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 14.dp)
                .width(width + 8.dp)
                .height(height - 6.dp)
                .shadow(14.dp, pageShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(pageShape)
                .background(Color.White)
        )

        // Vivid Colored Spine Band
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 7.dp)
                .width(width + 5.dp)
                .height(height - 3.dp)
                .clip(bandShape)
                .background(bandColor)
        )

        // Front Photo Cover
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(width)
                .height(height)
                .shadow(22.dp, coverShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(coverShape)
                .background(Color(0xFF1A1A1E))
        ) {
            if (coverPhoto != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(coverPhoto.contentUri)
                        .crossfade(true)
                        .size(600)
                        .build(),
                    contentDescription = yearLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Subtle top scrim for year legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x66000000), Color.Transparent)
                        )
                    )
            )
            Text(
                text = yearLabel,
                style = TextStyle(
                    fontFamily = DarkroomTokens.SerifFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 38.sp,
                    color = Color.White.copy(alpha = 0.96f),
                    shadow = Shadow(
                        color = Color(0x8C000000),
                        offset = Offset(0f, 3f),
                        blurRadius = 10f
                    )
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            )
        }
    }
}

/**
 * Center V-fold crease shadow overlay for open 3D book spreads.
 */
@Composable
fun CenterFoldCrease(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x22000000),
                        Color.Transparent
                    )
                )
            )
    )
}

/**
 * Translucent double-ring circular "十一月 / 已清理" stamp rotated -12 degrees.
 */
@Composable
fun CleanedStampBadge(
    month: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .rotate(-12f)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.82f))
            .border(2.dp, accentColor, CircleShape)
            .padding(4.dp)
            .border(1.2.dp, accentColor, CircleShape)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = CalendarUtils.monthNameZh(month),
                color = accentColor,
                fontSize = if (size >= 72.dp) 12.sp else 10.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 13.sp
            )
            Text(
                text = "已清理",
                color = accentColor,
                fontSize = if (size >= 72.dp) 11.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 12.sp
            )
        }
    }
}

/**
 * White double-page photo calendar spread matching Prototype A Screen 02 & mini-spread in Screen 05.
 */
@Composable
fun MonthCalendarSpread(
    year: Int,
    monthSummary: MonthSummary,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showStamp: Boolean = monthSummary.cleanup != null,
    onDayClick: ((Int) -> Unit)? = null
) {
    val theme = CalendarUtils.themeForMonth(monthSummary.month)
    val cells = remember(year, monthSummary.month) { CalendarUtils.getMonthCalendarCells(year, monthSummary.month) }
    val dayMap = remember(monthSummary.days) { monthSummary.days.associateBy { it.day } }
    val clearedSet = monthSummary.cleanup?.clearedDays ?: emptySet()

    val outerRadius = if (compact) 18.dp else 24.dp
    val padH = if (compact) 10.dp else 14.dp
    val padV = if (compact) 10.dp else 14.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (compact) 12.dp else 26.dp, RoundedCornerShape(outerRadius), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(outerRadius))
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padH, vertical = padV)
        ) {
            // Header: Month Chinese Name + Serif Year on left, Serif Month Number on right
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = CalendarUtils.monthNameZh(monthSummary.month),
                        color = theme.accent,
                        fontSize = if (compact) 16.sp else 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = if (compact) 18.sp else 26.sp
                    )
                    Text(
                        text = year.toString(),
                        color = Color(0xFFA1A1AA),
                        fontFamily = DarkroomTokens.SerifFamily,
                        fontSize = if (compact) 10.sp else 12.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Text(
                    text = String.format("%02d", monthSummary.month),
                    color = theme.accent,
                    fontFamily = DarkroomTokens.SerifFamily,
                    fontSize = if (compact) 16.sp else 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = if (compact) 18.sp else 26.sp
                )
            }

            // Weekday pastel header pills (Mon–Sun)
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (compact) 5.dp else 8.dp, bottom = if (compact) 4.dp else 7.dp)
            ) {
                CalendarUtils.WEEK_LABELS_ZH.forEach { label ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(theme.pillBg)
                            .padding(vertical = if (compact) 1.dp else 3.dp)
                    ) {
                        Text(
                            text = label,
                            color = theme.accent,
                            fontSize = if (compact) 8.sp else 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Tight 7-column photo calendar grid
            val rowCount = cells.size / 7
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (compact) 6.dp else 10.dp))
                    .border(0.8.dp, Color(0xFFEFEFEF), RoundedCornerShape(if (compact) 6.dp else 10.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    for (r in 0 until rowCount) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val day = cells[r * 7 + c]
                                val entry = day?.let { dayMap[it] }
                                val isClearedStar = day != null && entry == null && clearedSet.contains(day)

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(if (compact) 1.15f else 0.96f)
                                        .border(0.5.dp, Color(0xFFF0F0F0))
                                        .background(if (entry != null) Color(0xFFEDEDED) else Color.White)
                                        .then(
                                            if (entry != null && onDayClick != null) {
                                                Modifier.clickable { onDayClick(day) }
                                            } else Modifier
                                        )
                                ) {
                                    if (entry != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(entry.coverPhoto.contentUri)
                                                .size(180)
                                                .precision(Precision.INEXACT)
                                                .crossfade(false)
                                                .build(),
                                            contentDescription = "$day",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Text(
                                            text = day.toString(),
                                            style = TextStyle(
                                                color = Color.White,
                                                fontSize = if (compact) 7.sp else 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                shadow = Shadow(
                                                    color = Color(0xD9000000),
                                                    offset = Offset(0f, 1f),
                                                    blurRadius = 3f
                                                )
                                            ),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 2.dp, end = 3.dp)
                                        )
                                    } else if (day != null) {
                                        Text(
                                            text = day.toString(),
                                            color = if (c >= 5) Color(0xFFD4605A) else Color(0xFF8E8E93),
                                            fontSize = if (compact) 7.sp else 9.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 2.dp, end = 3.dp)
                                        )
                                        if (isClearedStar) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = "已清空",
                                                tint = theme.accent.copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .size(if (compact) 11.dp else 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showStamp) {
                    CleanedStampBadge(
                        month = monthSummary.month,
                        accentColor = theme.accent,
                        size = if (compact) 64.dp else 78.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = if (compact) 6.dp else 10.dp, bottom = if (compact) 4.dp else 8.dp)
                    )
                }
            }
        }
    }
}
