package com.photoclean.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoclean.app.data.model.CleanupSessionResult
import com.photoclean.app.data.model.DayEntry
import com.photoclean.app.data.model.MonthCleanupRecord
import com.photoclean.app.data.model.MonthSummary
import com.photoclean.app.ui.components.CleanedStampBadge
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.components.GlassPillButton
import com.photoclean.app.ui.components.MonthCalendarSpread
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.ShareCardRenderer
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Screen 05: 收工盖章分享卡 (Prototype A · OLED Pure Dark)
 */
@Composable
fun StampCompleteScreen(
    result: CleanupSessionResult,
    onContinueCleanup: () -> Unit,
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }

    val theme = CalendarUtils.themeForMonth(result.month)
    val monthName = CalendarUtils.monthNameZh(result.month)
    val eqPhotos = CalendarUtils.equivalentPhotosCount(result.freedBytes).coerceAtLeast(result.deletedCount)
    val fanPhotos = remember(result.keptPhotos) { result.keptPhotos.take(5) }

    val miniMonthSummary = remember(result) {
        val days = result.keptPhotos
            .groupBy { it.day }
            .entries
            .sortedBy { it.key }
            .map { (d, list) -> DayEntry(d, list.first(), list) }
        MonthSummary(
            year = result.year,
            month = result.month,
            photoCount = result.keptPhotos.size,
            totalBytes = result.keptPhotos.sumOf { it.sizeBytes },
            days = days,
            cleanup = MonthCleanupRecord(
                year = result.year,
                month = result.month,
                deletedCount = result.deletedCount,
                freedBytes = result.freedBytes,
                clearedDays = result.clearedDays,
                completedAtMillis = System.currentTimeMillis()
            )
        )
    }

    // Celebratory stamp slam-down animation
    val stampScale = remember { Animatable(2.3f) }
    val stampAlpha = remember { Animatable(0f) }

    LaunchedEffect(result) {
        delay(260)
        SoundEngine.playStampThud()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { stampAlpha.animateTo(1f) }
        stampScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    fun exportCard(share: Boolean) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val bmp = ShareCardRenderer.renderStampCardBitmap(
                    context = context,
                    year = result.year,
                    month = result.month,
                    deletedCount = result.deletedCount,
                    freedBytes = result.freedBytes,
                    keptPhotos = result.keptPhotos,
                    clearedDays = result.clearedDays
                )
                val fileName = "PhotoClean_${result.year}_${result.month}_stamp"
                if (share) {
                    ShareCardRenderer.shareBitmap(context, bmp, fileName)
                } else {
                    val ok = ShareCardRenderer.saveBitmapToGallery(context, bmp, fileName)
                    onShowMessage(if (ok) "高清盖章卡片已保存到相册" else "保存失败，请检查权限")
                }
                bmp.recycle()
            } finally {
                exporting = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomTokens.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top-right Close circle (48dp touch target)
        GlassCircleButton(
            onClick = onClose,
            size = 48.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 16.dp)
                .zIndex(30f)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "关闭",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 66.dp, bottom = 22.dp)
        ) {
            // Tonal Darkroom Share Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(DarkroomTokens.SurfaceLevel1)
                    .border(1.dp, DarkroomTokens.HairlineBorder, RoundedCornerShape(26.dp))
                    .padding(14.dp)
            ) {
                // Brand Stamp Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black)
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                    ) {
                        Text(
                            text = result.year.toString().takeLast(2),
                            fontFamily = DarkroomTokens.SerifFamily,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "PhotoClean",
                        fontFamily = DarkroomTokens.SerifFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                // Mini White Calendar Spread + Slam-Down Circular Stamp
                Box(modifier = Modifier.fillMaxWidth()) {
                    MonthCalendarSpread(
                        year = result.year,
                        monthSummary = miniMonthSummary,
                        compact = true,
                        showStamp = false
                    )
                    CleanedStampBadge(
                        month = result.month,
                        accentColor = theme.accent,
                        size = 70.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 8.dp)
                            .graphicsLayer {
                                scaleX = stampScale.value
                                scaleY = stampScale.value
                                alpha = stampAlpha.value
                            }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Center Hero Stats (high-contrast solid typography, zero AI gradient text)
                Text(
                    text = "${monthName}已清理",
                    color = DarkroomTokens.TextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = CalendarUtils.formatBytes(result.freedBytes),
                    fontFamily = DarkroomTokens.SerifFamily,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = "相当于又能多拍 $eqPhotos 张照片",
                    color = DarkroomTokens.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                // 5 Fanned Kept Photos along card bottom
                if (fanPhotos.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                    ) {
                        val center = (fanPhotos.size - 1) / 2f
                        fanPhotos.forEachIndexed { idx, photo ->
                            val offset = idx - center
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = (offset * 46f).dp,
                                        y = (abs(offset) * 5f).dp
                                    )
                                    .zIndex(10f - abs(offset))
                                    .rotate(offset * 5.2f)
                                    .size(width = 58.dp, height = 72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(photo.contentUri)
                                        .size(240)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Continue Cleanup Pill
            GlassPillButton(
                onClick = onContinueCleanup,
                horizontalPadding = 20.dp,
                verticalPadding = 9.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "继续清理",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "清空「最近删除」后才会释放空间",
                    color = DarkroomTokens.TextMuted,
                    fontSize = 12.sp
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = DarkroomTokens.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Bottom Action Row: Circle Download + Wide White Share Button
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassCircleButton(
                    onClick = { exportCard(share = false) },
                    size = 48.dp,
                    enabled = !exporting
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "保存图片",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(enabled = !exporting) { exportCard(share = true) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (exporting) "生成中…" else "分享",
                        color = Color.Black,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
