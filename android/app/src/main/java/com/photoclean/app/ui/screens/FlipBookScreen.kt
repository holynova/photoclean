package com.photoclean.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.YearbookDetail
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.components.GlassPillButton
import com.photoclean.app.ui.components.MonthCalendarSpread
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.ShareCardRenderer
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Screen 02: 3D 月历翻页书 (Prototype A · OLED Pure Dark)
 */
@Composable
fun FlipBookScreen(
    detail: YearbookDetail,
    initialMonth: Int?,
    onBack: () -> Unit,
    onOpenCoverPicker: () -> Unit,
    onRenameYearbook: (String) -> Unit,
    onStartCleanup: (Int, Int) -> Unit,
    onOpenAnnualReport: (Int) -> Unit,
    onOpenDayLightbox: (List<PhotoItem>, Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val defaultMonthIdx = remember(detail.yearbook.year, initialMonth) {
        if (initialMonth != null) {
            (initialMonth - 1).coerceIn(0, 11)
        } else {
            val richest = detail.months.maxByOrNull { it.photoCount }
            val lastWithPhotos = detail.months.lastOrNull { it.photoCount > 0 }
            ((if (richest != null && richest.photoCount >= 8) richest.month else lastWithPhotos?.month) ?: 11) - 1
        }
    }

    val pagerState = rememberPagerState(initialPage = defaultMonthIdx, pageCount = { 12 })
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var moreMenuExpanded by remember { mutableStateOf(false) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var titleDraft by remember(detail.yearbook.title) { mutableStateOf(detail.yearbook.title) }

    // Trigger tactile haptic + subtle paper-flip sound on page turn
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .drop(1)
            .collect {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                SoundEngine.playPaperFlip()
            }
    }

    val activeMonth = detail.months[pagerState.currentPage]
    val activeTheme = CalendarUtils.themeForMonth(activeMonth.month)
    val animatedCenterColor by animateColorAsState(
        targetValue = activeTheme.backdropCenter,
        animationSpec = tween(360),
        label = "flipbook_backdrop"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(animatedCenterColor, Color(0xFF09090B)),
                    center = Offset(240f, 340f),
                    radius = 1250f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar: Back left, Cover Picker right (48dp touch targets)
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter)
        ) {
            GlassCircleButton(onClick = onBack, size = 48.dp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "返回",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            GlassCircleButton(onClick = onOpenCoverPicker, size = 48.dp) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = "选择封面",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Center Stage: Book Title + 3D Fanned HorizontalPager Calendar Spread
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 76.dp)
        ) {
            Text(
                text = detail.yearbook.title,
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        titleDraft = detail.yearbook.title
                        renameDialogOpen = true
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )

            Spacer(Modifier.height(22.dp))

            // 3D Fanned Calendar Pager with peeking left & right month pages
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 24.dp),
                pageSpacing = 12.dp,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                val monthSummary = detail.months[page]

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            cameraDistance = 16f * density
                            rotationY = (pageOffset * -22f).coerceIn(-30f, 30f)
                            val scale = 1f - absOffset * 0.08f
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - absOffset * 0.25f
                        }
                ) {
                    MonthCalendarSpread(
                        year = detail.yearbook.year,
                        monthSummary = monthSummary,
                        compact = false,
                        showStamp = monthSummary.cleanup != null,
                        onDayClick = { day ->
                            val monthPhotos = detail.photos.filter { it.month == monthSummary.month }
                            val idx = monthPhotos.indexOfFirst { it.day == day }.coerceAtLeast(0)
                            if (monthPhotos.isNotEmpty()) {
                                onOpenDayLightbox(monthPhotos, idx)
                            }
                        }
                    )
                }
            }
        }

        // Bottom Bar: More menu and Clean current month
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
        ) {
            Box {
                GlassPillButton(
                    onClick = { moreMenuExpanded = true },
                    horizontalPadding = 16.dp,
                    verticalPadding = 12.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "更多",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    modifier = Modifier.background(DarkroomTokens.SurfaceLevel2)
                ) {
                    DropdownMenuItem(
                        text = { Text("选择封面", color = Color.White) },
                        onClick = {
                            moreMenuExpanded = false
                            onOpenCoverPicker()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("重命名年鉴", color = Color.White) },
                        onClick = {
                            moreMenuExpanded = false
                            titleDraft = detail.yearbook.title
                            renameDialogOpen = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("保存本月卡片到相册", color = Color.White) },
                        onClick = {
                            moreMenuExpanded = false
                            scope.launch {
                                val mPhotos = detail.photos.filter { it.month == activeMonth.month }
                                val bmp = ShareCardRenderer.renderStampCardBitmap(
                                    context = context,
                                    year = detail.yearbook.year,
                                    month = activeMonth.month,
                                    deletedCount = activeMonth.cleanup?.deletedCount ?: 0,
                                    freedBytes = activeMonth.cleanup?.freedBytes ?: 0L,
                                    keptPhotos = mPhotos,
                                    clearedDays = activeMonth.cleanup?.clearedDays ?: emptySet()
                                )
                                val saved = ShareCardRenderer.saveBitmapToGallery(
                                    context,
                                    bmp,
                                    "PhotoClean_${detail.yearbook.year}_${activeMonth.month}"
                                )
                                bmp.recycle()
                                onShowMessage(if (saved) "月历卡片已保存到相册" else "保存失败，请检查相册权限")
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("年度清理战报卡 (3:4)", color = Color.White) },
                        onClick = {
                            moreMenuExpanded = false
                            onOpenAnnualReport(detail.yearbook.year)
                        }
                    )
                }
            }

            GlassPillButton(
                onClick = {
                    SoundEngine.playPaperFlip()
                    onStartCleanup(detail.yearbook.year, activeMonth.month)
                },
                enabled = activeMonth.photoCount > 0,
                horizontalPadding = 24.dp,
                verticalPadding = 12.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "清理${CalendarUtils.monthNameZh(activeMonth.month)}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (renameDialogOpen) {
        AlertDialog(
            onDismissRequest = { renameDialogOpen = false },
            containerColor = Color(0xFF1A1A1F),
            title = { Text("重命名年鉴", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    placeholder = { Text("我的 ${detail.yearbook.year}") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renameDialogOpen = false
                        onRenameYearbook(titleDraft)
                    }
                ) {
                    Text("保存", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameDialogOpen = false }) {
                    Text("取消", color = DarkroomTokens.TextSecondary)
                }
            }
        )
    }
}
