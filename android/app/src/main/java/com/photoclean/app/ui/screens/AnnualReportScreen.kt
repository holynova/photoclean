package com.photoclean.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoclean.app.data.model.AnnualReportData
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.ShareCardRenderer
import kotlinx.coroutines.launch

/**
 * 3:4 Portrait Annual Cleanup Report Screen (Distilled OLED Darkroom, zero gradient text,
 * zero Unicode checkmarks, full-screen tap on highlight photos).
 */
@Composable
fun AnnualReportScreen(
    report: AnnualReportData,
    availableYears: List<Int>,
    onChangeYear: (Int) -> Unit,
    onOpenLightbox: (List<PhotoItem>, Int) -> Unit,
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }

    val eqPhotos = CalendarUtils.equivalentPhotosCount(report.freedBytes).coerceAtLeast(report.deletedCount)

    fun exportPoster(share: Boolean) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val bmp = ShareCardRenderer.renderAnnualReportBitmap(context, report)
                val fileName = "PhotoClean_${report.year}_AnnualReport"
                if (share) {
                    ShareCardRenderer.shareBitmap(context, bmp, fileName)
                } else {
                    val ok = ShareCardRenderer.saveBitmapToGallery(context, bmp, fileName)
                    onShowMessage(if (ok) "年度战报已保存到相册" else "保存失败，请检查相册权限")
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
        GlassCircleButton(
            onClick = onClose,
            size = 48.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 16.dp)
                .zIndex(30f)
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White, modifier = Modifier.size(20.dp))
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 66.dp, bottom = 24.dp)
        ) {
            if (availableYears.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    availableYears.forEach { y ->
                        val active = y == report.year
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) Color.White else DarkroomTokens.SurfaceLevel2)
                                .clickable { onChangeYear(y) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = y.toString(),
                                fontFamily = DarkroomTokens.SerifFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.Black else DarkroomTokens.TextSecondary
                            )
                        }
                    }
                }
            }

            // 3:4 Darkroom Poster Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(DarkroomTokens.SurfaceLevel1)
                    .border(1.dp, DarkroomTokens.HairlineBorder, RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "PhotoClean",
                        fontFamily = DarkroomTokens.SerifFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkroomTokens.TextSecondary
                    )
                    Text(
                        text = "${report.year}",
                        fontFamily = DarkroomTokens.SerifFamily,
                        color = DarkroomTokens.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${report.year} 年度相册清理战报",
                        color = DarkroomTokens.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = CalendarUtils.formatBytes(report.freedBytes),
                        fontFamily = DarkroomTokens.SerifFamily,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = "清理 ${report.deletedCount} 项，相当于多拍 $eqPhotos 张照片",
                        color = DarkroomTokens.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // 12-Month Stamp Wall
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("月度盖章墙", color = DarkroomTokens.TextSecondary, fontSize = 12.sp)
                    Text(
                        text = "已点亮 ${report.cleanedMonthsCount} / 12 月",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(10.dp))

                for (row in 0 until 2) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (row == 1) 6.dp else 0.dp)
                    ) {
                        for (col in 0 until 6) {
                            val m = report.months[row * 6 + col]
                            val mTheme = CalendarUtils.themeForMonth(m.month)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (m.cleaned) mTheme.accent.copy(alpha = 0.28f)
                                        else DarkroomTokens.SurfaceLevel2
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (m.cleaned) mTheme.accent else DarkroomTokens.HairlineBorder,
                                        shape = CircleShape
                                    )
                            ) {
                                Text(
                                    text = "${m.month}月",
                                    color = if (m.cleaned) Color.White else DarkroomTokens.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (m.cleaned) {
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已清理",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "年度保留瞬间（共 ${report.keptCount} 项）",
                    color = DarkroomTokens.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                for (row in 0 until 2) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (row == 1) 7.dp else 0.dp)
                    ) {
                        for (col in 0 until 3) {
                            val index = row * 3 + col
                            val photo = report.highlightPhotos.getOrNull(index)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.25f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DarkroomTokens.SurfaceLevel2)
                                    .then(
                                        if (photo != null) {
                                            Modifier.clickable { onOpenLightbox(report.highlightPhotos, index) }
                                        } else Modifier
                                    )
                            ) {
                                if (photo != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(photo.contentUri)
                                            .size(320)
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
            }

            Spacer(Modifier.height(20.dp))

            // Save & Share Actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassCircleButton(
                    onClick = { exportPoster(share = false) },
                    size = 48.dp,
                    enabled = !exporting
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "保存到相册", tint = Color.White, modifier = Modifier.size(20.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(enabled = !exporting) { exportPoster(share = true) }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (exporting) "正在生成…" else "导出并分享 3:4 战报",
                        color = Color.Black,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
