package com.photoclean.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoclean.app.data.model.DiagnosticsSummary
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.SpecialCleanupMode
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.SoundEngine

/**
 * Storage Diagnostics & Quick Cleanup Hub (Distilled OLED Darkroom — zero AI slop,
 * zero gradient text, zero eyebrow pills, zero custom-drawn rings/icons).
 */
@Composable
fun DiagnosticsScreen(
    diagnostics: DiagnosticsSummary,
    onStartSpecialCleanup: (SpecialCleanupMode) -> Unit,
    onBack: () -> Unit
) {
    val totalReclaim = diagnostics.totalReclaimableBytes
    val vidPct = if (totalReclaim > 0L) ((diagnostics.videoBytes * 100L) / totalReclaim).toInt() else 0
    val simPct = if (totalReclaim > 0L) ((diagnostics.similarReclaimableBytes * 100L) / totalReclaim).toInt() else 0
    val scrPct = if (totalReclaim > 0L) (100 - vidPct - simPct).coerceAtLeast(0) else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomTokens.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
    ) {
        // Top App Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            GlassCircleButton(
                onClick = onBack,
                size = 48.dp,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "返回",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "空间诊断",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Spacer(Modifier.height(20.dp))

        // Direct Reclaimable Storage Summary (flat typography, no nested card box)
        Text(
            text = "预计可释放空间",
            color = DarkroomTokens.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = CalendarUtils.formatBytes(diagnostics.totalReclaimableBytes),
            fontFamily = DarkroomTokens.SerifFamily,
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1).sp,
            color = Color.White,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = "共检测到 ${diagnostics.totalReclaimableCount} 项待整理文件",
            color = DarkroomTokens.TextMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(Modifier.height(16.dp))

        // Native Material 3 linear bar showing storage composition (clean monochrome + semantic danger)
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(DarkroomTokens.SurfaceLevel2)
        ) {
            if (vidPct > 0) Box(Modifier.weight(vidPct.toFloat()).fillMaxSize().background(DarkroomTokens.DangerRed))
            if (simPct > 0) Box(Modifier.weight(simPct.toFloat()).fillMaxSize().background(Color.White))
            if (scrPct > 0) Box(Modifier.weight(scrPct.toFloat()).fillMaxSize().background(Color(0xFF71717A)))
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            LegendItem(Icons.Rounded.Videocam, "视频 $vidPct%", DarkroomTokens.DangerRed)
            LegendItem(Icons.Rounded.FilterNone, "连拍 $simPct%", Color.White)
            LegendItem(Icons.Rounded.Screenshot, "截图 $scrPct%", Color(0xFFA1A1AA))
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(color = DarkroomTokens.HairlineBorder)

        // Category Rows separated by clean hairlines
        DiagnosticCategoryRow(
            title = "大视频排行",
            subtitle = if (diagnostics.videoCount > 0) {
                "${diagnostics.videoCount} 个视频，最大 ${CalendarUtils.formatBytes(diagnostics.largestVideoBytes)}"
            } else "暂无视频文件",
            sizeText = CalendarUtils.formatBytes(diagnostics.videoBytes),
            preview = diagnostics.videoPreview,
            fallbackIcon = Icons.Rounded.Videocam,
            isVideo = true,
            enabled = diagnostics.videoCount > 0,
            onClick = {
                SoundEngine.playPaperFlip()
                onStartSpecialCleanup(SpecialCleanupMode.BIG_VIDEOS)
            }
        )
        HorizontalDivider(color = DarkroomTokens.HairlineBorder)

        DiagnosticCategoryRow(
            title = "相似连拍",
            subtitle = if (diagnostics.similarStackCount > 0) {
                "${diagnostics.similarStackCount} 组连拍，自动保留清晰度最高帧"
            } else "暂无相似连拍组",
            sizeText = CalendarUtils.formatBytes(diagnostics.similarReclaimableBytes),
            preview = diagnostics.similarPreview,
            fallbackIcon = Icons.Rounded.FilterNone,
            isVideo = false,
            enabled = diagnostics.similarStackCount > 0,
            onClick = {
                SoundEngine.playPaperFlip()
                onStartSpecialCleanup(SpecialCleanupMode.SIMILAR_BURSTS)
            }
        )
        HorizontalDivider(color = DarkroomTokens.HairlineBorder)

        DiagnosticCategoryRow(
            title = "屏幕截图",
            subtitle = if (diagnostics.screenshotCount > 0) {
                "${diagnostics.screenshotCount} 张截屏文件"
            } else "暂无屏幕截图",
            sizeText = CalendarUtils.formatBytes(diagnostics.screenshotBytes),
            preview = diagnostics.screenshotPreview,
            fallbackIcon = Icons.Rounded.Screenshot,
            isVideo = false,
            enabled = diagnostics.screenshotCount > 0,
            onClick = {
                SoundEngine.playPaperFlip()
                onStartSpecialCleanup(SpecialCleanupMode.SCREENSHOTS)
            }
        )
        HorizontalDivider(color = DarkroomTokens.HairlineBorder)

        Spacer(Modifier.height(28.dp))

        // Global Cleanup Progress Section using standard Material 3 LinearProgressIndicator
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(
                    text = "全局整理进度",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "已完成 ${diagnostics.cleanedMonthsCount} / ${diagnostics.totalActiveMonthsCount} 个活跃月份，累计释放 ${CalendarUtils.formatBytes(diagnostics.totalFreedBytes)}",
                    color = DarkroomTokens.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Text(
                text = "${diagnostics.progressPercent}%",
                fontFamily = DarkroomTokens.SerifFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { (diagnostics.progressPercent / 100f).coerceIn(0f, 1f) },
            color = Color.White,
            trackColor = DarkroomTokens.SurfaceLevel2,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )

        Spacer(Modifier.height(32.dp))

        // Primary Action: Random Blind-Box 20
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(DarkroomTokens.SurfaceLevel1)
                .border(1.dp, DarkroomTokens.HairlineBorder, RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Text(
                text = "随机盲盒 20 张",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "随机抽取 20 项跨年份照片或视频，快速完成一轮整理。",
                color = DarkroomTokens.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable {
                        SoundEngine.playPaperFlip()
                        onStartSpecialCleanup(SpecialCleanupMode.RANDOM_20)
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "开始随机 20 张",
                    color = Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LegendItem(icon: ImageVector, label: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, color = DarkroomTokens.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun DiagnosticCategoryRow(
    title: String,
    subtitle: String,
    sizeText: String,
    preview: PhotoItem?,
    fallbackIcon: ImageVector,
    isVideo: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkroomTokens.SurfaceLevel2)
            ) {
                if (preview != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(preview.contentUri)
                            .size(160)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isVideo) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.4f))
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    Icon(fallbackIcon, null, tint = DarkroomTokens.TextSecondary, modifier = Modifier.size(22.dp))
                }
            }

            Column {
                Text(
                    text = title,
                    color = if (enabled) Color.White else DarkroomTokens.TextMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = DarkroomTokens.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = sizeText,
                fontFamily = DarkroomTokens.SerifFamily,
                color = if (enabled) Color.White else DarkroomTokens.TextMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = DarkroomTokens.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
