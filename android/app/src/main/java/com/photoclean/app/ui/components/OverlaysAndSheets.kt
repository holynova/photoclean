package com.photoclean.app.ui.components

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.photoclean.app.BuildConfig
import com.photoclean.app.data.model.CleanupStats
import com.photoclean.app.data.model.MediaType
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Profile, Cleanup Footprint Stats, On This Day, Custom Books & Local Library Controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    stats: CleanupStats,
    useDemoMode: Boolean,
    hasMediaPermission: Boolean,
    hasLocationPermission: Boolean,
    soundEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAnnualReport: () -> Unit,
    onOpenOnThisDay: () -> Unit,
    onOpenCustomBooks: () -> Unit,
    onSwitchToDemo: () -> Unit,
    onSwitchToDevice: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onToggleSound: () -> Unit,
    onResetDemo: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DarkroomTokens.SurfaceLevel1,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .navigationBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "PhotoClean",
                    fontFamily = DarkroomTokens.SerifFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    color = DarkroomTokens.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Text(
                text = if (useDemoMode) "当前图库：内置演示相册" else "当前图库：本机系统相册",
                fontSize = 12.sp,
                color = DarkroomTokens.TextSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                MetricItem("累计释放", CalendarUtils.formatBytes(stats.totalFreedBytes), Modifier.weight(1f))
                MetricItem("已清理", "${stats.totalDeletedCount} 项", Modifier.weight(1f))
                MetricItem("已盖章月份", "${stats.cleanedMonthsCount} 个", Modifier.weight(1f))
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DarkroomTokens.HairlineBorder)
            Spacer(Modifier.height(8.dp))

            SheetActionRow(
                icon = Icons.Rounded.Storage,
                title = "空间诊断与随机盲盒",
                subtitle = "大视频排行、连拍择优、截图清理",
                onClick = onOpenDiagnostics
            )
            SheetActionRow(
                icon = Icons.Rounded.Assessment,
                title = "年度清理战报卡",
                subtitle = "12 月盖章墙与 3:4 竖版长图导出",
                onClick = onOpenAnnualReport
            )
            SheetActionRow(
                icon = Icons.Rounded.History,
                title = "那年今日",
                subtitle = "跨年份翻阅同一天的照片",
                onClick = onOpenOnThisDay
            )
            SheetActionRow(
                icon = Icons.Rounded.CollectionsBookmark,
                title = "自定义主题书",
                subtitle = "自由挑选照片装订翻页书",
                onClick = onOpenCustomBooks
            )

            HorizontalDivider(
                color = DarkroomTokens.HairlineBorder,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("翻页与盖章音效", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Switch(checked = soundEnabled, onCheckedChange = { onToggleSound() })
            }

            if (useDemoMode) {
                SheetActionRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = if (hasMediaPermission) "切换到本机系统相册" else "授权并读取本机系统相册",
                    subtitle = "直接整理手机相册，文件保留在本地",
                    onClick = onSwitchToDevice
                )
                SheetActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = "重置演示相册",
                    subtitle = "恢复演示照片与清理记录",
                    onClick = onResetDemo
                )
            } else {
                if (!hasLocationPermission) {
                    SheetActionRow(
                        icon = Icons.Rounded.LocationOn,
                        title = "开启照片位置权限以显示城市",
                        subtitle = "纯离线解析 EXIF 经纬度，不上传任何位置信息",
                        onClick = onRequestLocationPermission
                    )
                }
                SheetActionRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "切换到内置演示相册",
                    subtitle = "使用内置样片体验全部功能",
                    onClick = onSwitchToDemo
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MetricItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
    ) {
        Text(
            text = value,
            fontFamily = DarkroomTokens.SerifFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = DarkroomTokens.TextMuted,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = DarkroomTokens.TextMuted, fontSize = 12.sp)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = DarkroomTokens.TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Yearbook Cover & Spine Color Picker Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverPickerSheet(
    year: Int,
    currentCover: PhotoItem?,
    currentAccentHex: String?,
    yearPhotos: List<PhotoItem>,
    onSave: (coverPhotoId: Long, accentHex: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedPhoto by remember { mutableStateOf(currentCover ?: yearPhotos.firstOrNull()) }
    val spineHexes = listOf("#1AA3C4", "#F7C600", "#F5342A", "#2EB85C", "#9B6BFF", "#FF8A00")
    var selectedAccentHex by remember { mutableStateOf(currentAccentHex) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DarkroomTokens.SurfaceLevel1,
        contentColor = Color.White
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            Text("更换 $year 封面", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            Yearbook3DCover(
                yearLabel = year.toString(),
                coverPhoto = selectedPhoto,
                bandColor = CalendarUtils.getYearBandColor(year, selectedAccentHex),
                width = 124.dp,
                height = 146.dp
            )

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                spineHexes.forEach { hex ->
                    val col = Color(android.graphics.Color.parseColor(hex))
                    val chosen = selectedAccentHex == hex
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(if (chosen) 2.5.dp else 0.dp, Color.White, CircleShape)
                            .clickable { selectedAccentHex = hex }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
            ) {
                items(yearPhotos, key = { it.id }) { photo ->
                    val active = selectedPhoto?.id == photo.id
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (active) 2.dp else 0.dp,
                                color = if (active) Color.White else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedPhoto = photo }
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

            Spacer(Modifier.height(16.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(enabled = selectedPhoto != null) {
                        selectedPhoto?.let { onSave(it.id, selectedAccentHex) }
                    }
            ) {
                Text("保存封面", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private data class DayGroupRange(
    val key: Triple<Int, Int, Int>,
    val startIndex: Int,
    val count: Int
)

/**
 * True Immersive Full-Screen Viewer:
 * - Left / Right swipe ALWAYS moves to previous / next photo seamlessly (non-greedy pinch handler!)
 * - Up / Down swipe at 1x zoom switches Day Groups (previous day / next day)
 * - Single tap toggles chrome & Android system status/navigation bars
 * - Double tap toggles 1x <-> 2.6x zoom; 2-finger pinch zooms 1x..5x
 * - Displays full date (YYYY-MM-DD), time (HH:mm), offline city, and file metadata
 */
@Composable
fun LightboxOverlay(
    photos: List<PhotoItem>,
    initialIndex: Int,
    onPhotoVisible: (PhotoItem) -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onDeletePhoto: (PhotoItem) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val verticalGroupThresholdPx = with(density) { 52.dp.toPx() }

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size }
    )
    val safePage = pagerState.currentPage.coerceIn(0, (photos.size - 1).coerceAtLeast(0))
    val activePhoto = photos.getOrNull(safePage)

    // Precompute consecutive day groups so Up/Down swipe switches cleanly between days
    val dayGroups = remember(photos) {
        val groups = mutableListOf<DayGroupRange>()
        var idx = 0
        while (idx < photos.size) {
            val k = Triple(photos[idx].year, photos[idx].month, photos[idx].day)
            var end = idx + 1
            while (end < photos.size &&
                Triple(photos[end].year, photos[end].month, photos[end].day) == k
            ) {
                end++
            }
            groups.add(DayGroupRange(k, idx, end - idx))
            idx = end
        }
        groups
    }

    val activeDayGroupIndex = remember(pagerState.currentPage, dayGroups) {
        dayGroups.indexOfFirst { g ->
            pagerState.currentPage >= g.startIndex && pagerState.currentPage < g.startIndex + g.count
        }.coerceAtLeast(0)
    }

    var chromeVisible by remember { mutableStateOf(true) }
    var infoVisible by remember { mutableStateOf(false) }
    var currentPageZoomed by remember { mutableStateOf(false) }
    var verticalDragOffset by remember { mutableFloatStateOf(0f) }
    var groupSwitchBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activePhoto?.id) {
        if (activePhoto != null) {
            onPhotoVisible(activePhoto)
        }
    }

    LaunchedEffect(groupSwitchBanner) {
        if (groupSwitchBanner != null) {
            delay(1300)
            groupSwitchBanner = null
        }
    }

    // Sync Android immersive system bars with chrome visibility
    LaunchedEffect(chromeVisible) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window ?: return@onDispose
            WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun switchDayGroup(delta: Int) {
        val targetGroupIdx = (activeDayGroupIndex + delta).coerceIn(0, (dayGroups.size - 1).coerceAtLeast(0))
        if (targetGroupIdx == activeDayGroupIndex) {
            groupSwitchBanner = if (delta > 0) "已是最后一天" else "已是第一天"
            return
        }
        val target = dayGroups[targetGroupIdx]
        val firstPhoto = photos[target.startIndex]
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val dateStr = CalendarUtils.formatDateYmd(firstPhoto.takenAtMillis)
        val cityPart = firstPhoto.cityName?.let { " · $it" } ?: ""
        groupSwitchBanner = "$dateStr$cityPart（本日 ${target.count} 张）"
        scope.launch {
            pagerState.animateScrollToPage(target.startIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !currentPageZoomed,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = verticalDragOffset * 0.35f }
        ) { page ->
            val photo = photos[page]
            var scale by remember(photo.id) { mutableFloatStateOf(1f) }
            var offset by remember(photo.id) { mutableStateOf(Offset.Zero) }
            var containerSize by remember { mutableStateOf(IntSize.Zero) }

            LaunchedEffect(pagerState.currentPage, scale) {
                if (pagerState.currentPage == page) {
                    currentPageZoomed = scale > 1.03f
                }
            }

            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage != page && scale != 1f) {
                    scale = 1f
                    offset = Offset.Zero
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { containerSize = it }
                    .pointerInput(photo.id) {
                        detectTapGestures(
                            onTap = {
                                chromeVisible = !chromeVisible
                                if (!chromeVisible) infoVisible = false
                            },
                            onDoubleTap = { tapOffset ->
                                if (scale > 1.15f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.6f
                                    val cx = containerSize.width / 2f
                                    val cy = containerSize.height / 2f
                                    val maxX = (containerSize.width * (scale - 1f)) / 2f
                                    val maxY = (containerSize.height * (scale - 1f)) / 2f
                                    offset = Offset(
                                        x = ((cx - tapOffset.x) * (scale - 1f)).coerceIn(-maxX, maxX),
                                        y = ((cy - tapOffset.y) * (scale - 1f)).coerceIn(-maxY, maxY)
                                    )
                                }
                            }
                        )
                    }
                    // Non-greedy multi-touch pinch & zoomed pan: NEVER blocks 1-finger HorizontalPager swipe at 1x!
                    .pointerInput(photo.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2 || scale > 1.03f) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                                    if (nextScale > 1.03f) {
                                        val maxX = (containerSize.width * (nextScale - 1f)) / 2f
                                        val maxY = (containerSize.height * (nextScale - 1f)) / 2f
                                        offset = Offset(
                                            x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                            y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                        )
                                    } else {
                                        offset = Offset.Zero
                                    }
                                    scale = nextScale
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    // Vertical swipe at 1x zoom switches Day Groups (Up = Next Day, Down = Previous Day)
                    .pointerInput(photo.id, scale, dayGroups.size, activeDayGroupIndex) {
                        if (scale <= 1.03f) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    verticalDragOffset = (verticalDragOffset + dragAmount).coerceIn(-220f, 220f)
                                },
                                onDragEnd = {
                                    val total = verticalDragOffset
                                    verticalDragOffset = 0f
                                    if (total < -verticalGroupThresholdPx) {
                                        switchDayGroup(+1)
                                    } else if (total > verticalGroupThresholdPx) {
                                        switchDayGroup(-1)
                                    }
                                },
                                onDragCancel = { verticalDragOffset = 0f }
                            )
                        }
                    }
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photo.contentUri)
                        .apply {
                            if (photo.mediaType == MediaType.VIDEO) size(1080) else size(Size.ORIGINAL)
                        }
                        .crossfade(false)
                        .build(),
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )

                // Play button overlay for real device videos
                if (photo.mediaType == MediaType.VIDEO && !photo.isDemo) {
                    GlassCircleButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(photo.contentUri), "video/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            }
                        },
                        size = 64.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "播放视频",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }

        // Day-group switch transient banner
        AnimatedVisibility(
            visible = groupSwitchBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        ) {
            groupSwitchBanner?.let { text ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(DarkroomTokens.SurfaceLevel2.copy(alpha = 0.92f))
                        .border(1.dp, DarkroomTokens.GlassBorder, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(text = text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Top Floating Scrim + Controls
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xB3000000), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                GlassCircleButton(onClick = onClose, size = 48.dp) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭全屏", tint = Color.White, modifier = Modifier.size(22.dp))
                }

                if (activePhoto != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassCircleButton(onClick = { infoVisible = !infoVisible }, size = 48.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "照片详情",
                                tint = if (infoVisible) Color.White else DarkroomTokens.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        GlassCircleButton(onClick = { onToggleFavorite(activePhoto) }, size = 48.dp) {
                            Icon(
                                imageVector = if (activePhoto.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "收藏",
                                tint = if (activePhoto.isFavorite) DarkroomTokens.BestStarYellow else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        GlassCircleButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                SoundEngine.playSwipeDiscard()
                                onDeletePhoto(activePhoto)
                            },
                            size = 48.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除照片",
                                tint = DarkroomTokens.DangerRed,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Floating Scrim + Full Date / Time / City Metadata
        AnimatedVisibility(
            visible = chromeVisible && activePhoto != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            if (activePhoto != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC000000))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    if (infoVisible) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(DarkroomTokens.SurfaceLevel2.copy(alpha = 0.94f))
                                .border(1.dp, DarkroomTokens.HairlineBorder, RoundedCornerShape(16.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = activePhoto.displayName,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val dimText = if (activePhoto.width > 0 && activePhoto.height > 0) {
                                "${activePhoto.width} x ${activePhoto.height}"
                            } else "本地媒体"
                            val typeText = if (activePhoto.mediaType == MediaType.VIDEO) {
                                "视频 (${CalendarUtils.formatDurationMs(activePhoto.durationMs)})"
                            } else "照片"
                            Text(
                                text = "$typeText  |  $dimText  |  ${CalendarUtils.formatBytes(activePhoto.sizeBytes)}",
                                color = DarkroomTokens.TextSecondary,
                                fontSize = 12.sp
                            )
                            val cityLabel = activePhoto.cityName ?: "未记录拍摄城市"
                            Text(
                                text = "时间：${CalendarUtils.formatDateYmd(activePhoto.takenAtMillis)} ${CalendarUtils.formatTimeHm(activePhoto.takenAtMillis)}   地点：$cityLabel",
                                color = DarkroomTokens.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Primary Date + Time + City Line
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = DarkroomTokens.TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${CalendarUtils.formatDateYmd(activePhoto.takenAtMillis)} ${CalendarUtils.formatTimeHm(activePhoto.takenAtMillis)}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!activePhoto.cityName.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = DarkroomTokens.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = activePhoto.cityName,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    val dayHint = if (dayGroups.size > 1) {
                        " · 第 ${activeDayGroupIndex + 1}/${dayGroups.size} 天（上下滑切天）"
                    } else ""
                    Text(
                        text = "${CalendarUtils.formatBytes(activePhoto.sizeBytes)} · ${pagerState.currentPage + 1} / ${photos.size}$dayHint",
                        color = DarkroomTokens.TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
