package com.photoclean.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.photoclean.app.data.model.CleanupDeckItem
import com.photoclean.app.data.model.CleanupSortMode
import com.photoclean.app.data.model.CustomBookSummary
import com.photoclean.app.data.model.MediaType
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.SpecialCleanupMode
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.components.GlassPillButton
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.ShakeDetector
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class UndoEntry(
    val itemIndex: Int,
    val addedTrashIds: List<Long>,
    val removedTrashIds: List<Long>,
    val hiddenKey: String? = null
)

/**
 * Screen 03: Hero-Focus Vertical Swipe Cleanup
 * - Center active photo occupies ~84% width x ~54% height for effortless visual inspection
 * - Full date (YYYY-MM-DD), time (HH:mm), offline city, and size/stack count shown cleanly above
 * - Prev & next cards peek subtly at top & bottom edges
 * - Horizontal right drag triggers crimson edge glow + discard; hardware Shake-to-Undo
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArcCleanupScreen(
    year: Int,
    month: Int,
    specialMode: SpecialCleanupMode? = null,
    deck: List<CleanupDeckItem>,
    customBooks: List<CustomBookSummary>,
    isLoading: Boolean,
    sortMode: CleanupSortMode,
    pendingTrashIds: Set<Long>,
    onUpdatePendingTrash: (Set<Long>) -> Unit,
    onChangeSort: (CleanupSortMode) -> Unit,
    onActivePhotoChanged: (PhotoItem) -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onArchiveToBook: (bookId: Long, bookTitle: String, photoId: Long) -> Unit,
    onQuickCreateBookAndArchive: (title: String, photoId: Long) -> Unit,
    onOpenFullscreen: (List<PhotoItem>, Int) -> Unit,
    onOpenStackCompare: (CleanupDeckItem) -> Unit,
    onCommitTrash: (List<PhotoItem>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var sortMenuOpen by remember { mutableStateOf(false) }
    var confirmSheetOpen by remember { mutableStateOf(false) }
    var newAlbumDialogOpen by remember { mutableStateOf(false) }
    var newAlbumTitle by remember { mutableStateOf("") }
    var dismissedKeys by remember(year, month, specialMode, sortMode) { mutableStateOf(emptySet<String>()) }
    var history by remember(year, month, specialMode, sortMode) { mutableStateOf(emptyList<UndoEntry>()) }

    val visibleItems = remember(deck, dismissedKeys, pendingTrashIds) {
        deck.filterNot { item ->
            dismissedKeys.contains(item.key) ||
                (!item.isStack && pendingTrashIds.contains(item.bestPhoto.id)) ||
                (item.isStack && item.photos.all { pendingTrashIds.contains(it.id) })
        }
    }

    val scrollPosition = remember(year, month, specialMode, sortMode) { Animatable(0f) }
    var lastHapticIdx by remember { mutableIntStateOf(0) }
    var activeDragX by remember { mutableFloatStateOf(0f) }
    var isDraggingHorizontal by remember { mutableStateOf(false) }

    LaunchedEffect(visibleItems.size) {
        if (visibleItems.isNotEmpty() && scrollPosition.value > visibleItems.lastIndex) {
            scrollPosition.animateTo(visibleItems.lastIndex.toFloat())
        }
    }

    val photoMap = remember(deck) {
        deck.flatMap { it.photos }.associateBy { it.id }
    }
    val pendingPhotos = remember(pendingTrashIds, photoMap) {
        pendingTrashIds.mapNotNull { photoMap[it] }
    }
    val pendingBytes = remember(pendingPhotos) {
        pendingPhotos.sumOf { it.sizeBytes }
    }

    fun performUndo() {
        val last = history.lastOrNull() ?: return
        SoundEngine.playUndo()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val nextPending = pendingTrashIds.toMutableSet().apply {
            removeAll(last.addedTrashIds.toSet())
            addAll(last.removedTrashIds)
        }
        onUpdatePendingTrash(nextPending)
        if (last.hiddenKey != null) {
            dismissedKeys = dismissedKeys - last.hiddenKey
        }
        history = history.dropLast(1)
        scope.launch {
            scrollPosition.animateTo(last.itemIndex.coerceAtLeast(0).toFloat())
        }
    }

    DisposableEffect(context, history.size, pendingTrashIds) {
        val detector = ShakeDetector(context) {
            if (history.isNotEmpty()) {
                performUndo()
            }
        }
        detector.start()
        onDispose { detector.stop() }
    }

    fun discardItem(item: CleanupDeckItem, idx: Int) {
        SoundEngine.playSwipeDiscard()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        activeDragX = 0f
        isDraggingHorizontal = false

        val remainingInStack = item.photos.filterNot { pendingTrashIds.contains(it.id) }
        val isActiveStack = item.isStack && remainingInStack.size > 1
        val toTrash = if (isActiveStack) {
            remainingInStack.filter { it.id != item.bestPhoto.id }.map { it.id }
        } else {
            listOf(item.bestPhoto.id)
        }

        onUpdatePendingTrash(pendingTrashIds + toTrash)

        if (!isActiveStack) {
            dismissedKeys = dismissedKeys + item.key
        } else {
            scope.launch {
                val next = (idx + 1).coerceAtMost((visibleItems.size - 1).coerceAtLeast(0))
                scrollPosition.animateTo(next.toFloat())
            }
        }

        history = history + UndoEntry(
            itemIndex = idx,
            addedTrashIds = toTrash,
            removedTrashIds = emptyList(),
            hiddenKey = if (isActiveStack) null else item.key
        )
    }

    val dragThresholdPx = with(density) { 105.dp.toPx() }
    val redGlowAlpha = if (isDraggingHorizontal) {
        (activeDragX / dragThresholdPx).coerceIn(0.28f, 1f)
    } else 0f

    val activeIdxNow = scrollPosition.value.roundToInt().coerceIn(0, (visibleItems.size - 1).coerceAtLeast(0))
    val activeItemNow = visibleItems.getOrNull(activeIdxNow)

    LaunchedEffect(activeItemNow?.bestPhoto?.id) {
        activeItemNow?.bestPhoto?.let(onActivePhotoChanged)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomTokens.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Right-Edge Crimson Delete Glow during right drag
        if (redGlowAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(126.dp)
                    .zIndex(25f)
                    .graphicsLayer { alpha = redGlowAlpha }
                    .background(Brush.horizontalGradient(DarkroomTokens.CrimsonGlowColors))
            )
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .zIndex(30f)
                    .size(30.dp)
                    .graphicsLayer {
                        val s = 0.85f + redGlowAlpha * 0.3f
                        scaleX = s
                        scaleY = s
                        alpha = redGlowAlpha
                    }
            )
        }

        // Top Bar: Back + Centered Active Photo Date/Time/City + Sort
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter)
                .zIndex(40f)
        ) {
            GlassPillButton(
                onClick = onBack,
                horizontalPadding = 14.dp,
                verticalPadding = 12.dp
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "返回",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = specialMode?.title ?: "${month}月",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (activeItemNow != null) {
                val p = activeItemNow.bestPhoto
                val remStack = activeItemNow.photos.count { !pendingTrashIds.contains(it.id) }
                val isStackNow = activeItemNow.isStack && remStack > 1
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${CalendarUtils.formatDateYmd(p.takenAtMillis)} ${CalendarUtils.formatTimeHm(p.takenAtMillis)}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (!p.cityName.isNullOrBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = DarkroomTokens.TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = p.cityName,
                                color = DarkroomTokens.TextSecondary,
                                fontSize = 11.sp
                            )
                            Text("·", color = DarkroomTokens.TextMuted, fontSize = 11.sp)
                        }
                        Text(
                            text = when {
                                isStackNow -> "$remStack 张相似"
                                p.mediaType == MediaType.VIDEO -> "${CalendarUtils.formatBytes(p.sizeBytes)} 视频"
                                p.isScreenshot -> "截图 · ${CalendarUtils.formatBytes(p.sizeBytes)}"
                                else -> CalendarUtils.formatBytes(p.sizeBytes)
                            },
                            color = if (p.mediaType == MediaType.VIDEO) DarkroomTokens.DangerRed else DarkroomTokens.TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "· ${activeIdxNow + 1}/${visibleItems.size}",
                            color = DarkroomTokens.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Box {
                GlassCircleButton(onClick = { sortMenuOpen = true }, size = 48.dp) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = "排序",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    modifier = Modifier.background(DarkroomTokens.SurfaceLevel2)
                ) {
                    CleanupSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.label,
                                    color = if (mode == sortMode) Color.White else DarkroomTokens.TextSecondary,
                                    fontWeight = if (mode == sortMode) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                sortMenuOpen = false
                                onChangeSort(mode)
                            }
                        )
                    }
                }
            }
        }

        // Main Hero-Focused Vertical Photo Stage (current photo takes ~84% width x ~54% height!)
        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.6f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            visibleItems.isEmpty() -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = if (specialMode != null) "${specialMode.title}已浏览完毕" else "${CalendarUtils.monthNameZh(month)}已浏览完毕",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (pendingPhotos.isNotEmpty()) {
                        GlassPillButton(
                            onClick = { confirmSheetOpen = true },
                            horizontalPadding = 26.dp,
                            verticalPadding = 12.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "删除 ${pendingPhotos.size} 张",
                                    color = DarkroomTokens.DangerRed,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = CalendarUtils.formatBytes(pendingBytes),
                                    color = DarkroomTokens.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    } else {
                        GlassPillButton(
                            onClick = { onCommitTrash(emptyList()) },
                            horizontalPadding = 26.dp,
                            verticalPadding = 12.dp
                        ) {
                            Text("完成整理", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            else -> {
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 62.dp, bottom = 128.dp)
                ) {
                    val cardW = (maxWidth * 0.86f).coerceIn(260.dp, 420.dp)
                    val cardH = (maxHeight * 0.80f).coerceIn(320.dp, 560.dp)
                    val stepDp = cardH + 26.dp
                    val stepPx = with(density) { stepDp.toPx() }
                    val verticalSnapThresholdPx = with(density) { 46.dp.toPx() }
                    var dragAxisLocked by remember { mutableIntStateOf(0) } // 0=none, 1=vertical, 2=horizontal
                    var dragStartIdx by remember { mutableIntStateOf(0) }
                    var totalDragY by remember { mutableFloatStateOf(0f) }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(visibleItems) {
                                val velocityTracker = VelocityTracker()
                                detectDragGestures(
                                    onDragStart = {
                                        dragAxisLocked = 0
                                        activeDragX = 0f
                                        totalDragY = 0f
                                        dragStartIdx = scrollPosition.value
                                            .roundToInt()
                                            .coerceIn(0, (visibleItems.size - 1).coerceAtLeast(0))
                                        isDraggingHorizontal = false
                                        velocityTracker.resetTracking()
                                    },
                                    onDrag = { change, dragAmount ->
                                        if (dragAxisLocked == 0) {
                                            if (dragAmount.x > 0f && abs(dragAmount.x) > abs(dragAmount.y) * 1.25f) {
                                                dragAxisLocked = 2
                                                isDraggingHorizontal = true
                                            } else if (abs(dragAmount.y) > 2f) {
                                                dragAxisLocked = 1
                                            }
                                        }
                                        change.consume()
                                        if (dragAxisLocked == 2) {
                                            activeDragX = (activeDragX + dragAmount.x).coerceAtLeast(0f)
                                        } else if (dragAxisLocked == 1) {
                                            totalDragY += dragAmount.y
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            scope.launch {
                                                // 1.18x travel factor so vertical drag feels effortless & immediate
                                                val next = (scrollPosition.value - (dragAmount.y * 1.18f) / stepPx)
                                                    .coerceIn(-0.22f, (visibleItems.lastIndex + 0.22f))
                                                scrollPosition.snapTo(next)
                                                val nearest = next.roundToInt().coerceIn(0, visibleItems.lastIndex)
                                                if (nearest != lastHapticIdx) {
                                                    lastHapticIdx = nearest
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        if (dragAxisLocked == 2) {
                                            val activeIdx = scrollPosition.value.roundToInt().coerceIn(0, visibleItems.lastIndex)
                                            if (activeDragX > dragThresholdPx) {
                                                discardItem(visibleItems[activeIdx], activeIdx)
                                            } else {
                                                activeDragX = 0f
                                                isDraggingHorizontal = false
                                            }
                                        } else if (dragAxisLocked == 1) {
                                            val vy = runCatching { velocityTracker.calculateVelocity().y }.getOrDefault(0f)
                                            val nearestNow = scrollPosition.value.roundToInt()
                                            val targetIdx = when {
                                                // Fast upward flick or modest drag up -> next photo
                                                vy < -260f || totalDragY < -verticalSnapThresholdPx -> {
                                                    maxOf(dragStartIdx + 1, nearestNow)
                                                }
                                                // Fast downward flick or modest drag down -> previous photo
                                                vy > 260f || totalDragY > verticalSnapThresholdPx -> {
                                                    minOf(dragStartIdx - 1, nearestNow)
                                                }
                                                else -> nearestNow
                                            }.coerceIn(0, (visibleItems.size - 1).coerceAtLeast(0))

                                            if (targetIdx != lastHapticIdx) {
                                                lastHapticIdx = targetIdx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            scope.launch {
                                                scrollPosition.animateTo(
                                                    targetIdx.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                        dragAxisLocked = 0
                                        totalDragY = 0f
                                    },
                                    onDragCancel = {
                                        activeDragX = 0f
                                        isDraggingHorizontal = false
                                        dragAxisLocked = 0
                                        totalDragY = 0f
                                    }
                                )
                            }
                    ) {
                        val pos = scrollPosition.value
                        // Render only active + immediate neighbors for 10x faster Compose layout!
                        val minIdx = (pos.roundToInt() - 1).coerceAtLeast(0)
                        val maxIdx = (pos.roundToInt() + 1).coerceAtMost(visibleItems.lastIndex)

                        for (idx in minIdx..maxIdx) {
                            val item = visibleItems[idx]
                            val rel = idx - pos
                            val isActive = abs(rel) < 0.35f
                            val absRel = abs(rel)
                            val remainingCount = item.photos.count { !pendingTrashIds.contains(it.id) }
                            val showAsStack = item.isStack && remainingCount > 1

                            val cardYPx = rel * stepPx
                            val cardXPx = if (isActive && isDraggingHorizontal) activeDragX else 0f
                            val cardAngle = rel * 4.5f + if (isActive && isDraggingHorizontal) activeDragX * 0.03f else 0f
                            val cardScale = (1f - absRel * 0.10f).coerceIn(0.84f, 1f)
                            val cardAlpha = (1f - absRel * 0.58f).coerceIn(0.32f, 1f)
                            val zOrder = if (isActive) 20f else 10f - absRel

                            Box(
                                modifier = Modifier
                                    .zIndex(zOrder)
                                    .offset {
                                        IntOffset(
                                            x = cardXPx.roundToInt(),
                                            y = cardYPx.roundToInt()
                                        )
                                    }
                                    .graphicsLayer {
                                        rotationZ = cardAngle
                                        scaleX = cardScale
                                        scaleY = cardScale
                                        alpha = cardAlpha
                                    }
                                    .size(width = cardW, height = cardH)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (!isActive) {
                                            scope.launch {
                                                scrollPosition.animateTo(idx.toFloat(), spring(stiffness = Spring.StiffnessMedium))
                                            }
                                        } else if (showAsStack) {
                                            onOpenStackCompare(item)
                                        } else {
                                            onOpenFullscreen(visibleItems.map { it.bestPhoto }, idx)
                                        }
                                    }
                            ) {
                                // Backing stack cards for similar bursts
                                if (showAsStack) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .offset(x = 10.dp, y = (-4).dp)
                                            .rotate(3.5f)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .offset(x = (-9).dp, y = 6.dp)
                                            .rotate(-3f)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                    )
                                }

                                // Hero Full-Bleed Rounded Photo Card
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(DarkroomTokens.SurfaceLevel1)
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(item.bestPhoto.contentUri)
                                            .size(1080)
                                            .precision(Precision.INEXACT)
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = item.bestPhoto.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    // Video Duration & Size Badges
                                    if (item.bestPhoto.mediaType == MediaType.VIDEO) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(12.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.7f))
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = CalendarUtils.formatDurationMs(item.bestPhoto.durationMs),
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(12.dp)
                                                .clip(CircleShape)
                                                .background(DarkroomTokens.DangerRed.copy(alpha = 0.9f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = CalendarUtils.formatBytes(item.bestPhoto.sizeBytes),
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Best Shot / Favorite Yellow Star Badge
                                    if (item.bestPhoto.mediaType != MediaType.VIDEO && (showAsStack || item.bestPhoto.isFavorite)) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(12.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.5f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = "最佳",
                                                tint = DarkroomTokens.BestStarYellow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // Stack Count Pill Bottom-Left
                                    if (showAsStack) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(12.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                                .clickable { onOpenStackCompare(item) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FilterNone,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "$remainingCount 张相似",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }

                                    // Fullscreen Preview Affordance Bottom-Right
                                    if (isActive) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(12.dp)
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f))
                                                .clickable {
                                                    if (showAsStack) {
                                                        onOpenFullscreen(item.photos, 0)
                                                    } else {
                                                        onOpenFullscreen(visibleItems.map { it.bestPhoto }, idx)
                                                    }
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Fullscreen,
                                                contentDescription = "全屏看图",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Compact Control Dock: Archive Capsule Rail + Undo + Delete Pill
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .zIndex(40f)
        ) {
            if (activeItemNow != null && !isLoading) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        GlassPillButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite(activeItemNow.bestPhoto)
                            },
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "精选",
                                tint = if (activeItemNow.bestPhoto.isFavorite) DarkroomTokens.BestStarYellow else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "精选",
                                color = if (activeItemNow.bestPhoto.isFavorite) DarkroomTokens.BestStarYellow else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    lazyItems(customBooks.take(6), key = { it.id }) { book ->
                        GlassPillButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onArchiveToBook(book.id, book.title, activeItemNow.bestPhoto.id)
                                scope.launch {
                                    val next = (activeIdxNow + 1).coerceAtMost((visibleItems.size - 1).coerceAtLeast(0))
                                    scrollPosition.animateTo(next.toFloat())
                                }
                            },
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = DarkroomTokens.TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = book.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    item {
                        GlassPillButton(
                            onClick = {
                                newAlbumTitle = ""
                                newAlbumDialogOpen = true
                            },
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("归档新建", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (history.isNotEmpty()) {
                    GlassPillButton(
                        onClick = { performUndo() },
                        horizontalPadding = 14.dp,
                        verticalPadding = 10.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = "撤销",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "摇一摇撤销",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Text(
                        text = "右滑待删 · 点击全屏 · 上下切换",
                        color = DarkroomTokens.TextMuted,
                        fontSize = 12.sp
                    )
                }

                if (pendingPhotos.isNotEmpty()) {
                    GlassPillButton(
                        onClick = { confirmSheetOpen = true },
                        horizontalPadding = 20.dp,
                        verticalPadding = 10.dp
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "删除 ${pendingPhotos.size} 项",
                                color = DarkroomTokens.DangerRed,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 17.sp
                            )
                            Text(
                                text = CalendarUtils.formatBytes(pendingBytes),
                                color = DarkroomTokens.TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                } else if (visibleItems.isNotEmpty() && activeIdxNow >= visibleItems.lastIndex) {
                    GlassPillButton(
                        onClick = { onCommitTrash(emptyList()) },
                        horizontalPadding = 18.dp,
                        verticalPadding = 11.dp
                    ) {
                        Text(
                            text = "完成本月",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Confirm Trash Bottom Sheet
    if (confirmSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { confirmSheetOpen = false },
            containerColor = DarkroomTokens.SurfaceLevel1,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = "移入系统回收站（${pendingPhotos.size} 项）",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "可释放 ${CalendarUtils.formatBytes(pendingBytes)} · 30 天内可在相册「最近删除」找回",
                    color = DarkroomTokens.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Spacer(Modifier.height(14.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    items(pendingPhotos, key = { it.id }) { photo ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdatePendingTrash(pendingTrashIds - photo.id)
                                }
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(photo.contentUri)
                                    .size(200)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "保留",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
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
                        .background(DarkroomTokens.DangerRed)
                        .clickable {
                            confirmSheetOpen = false
                            onCommitTrash(pendingPhotos)
                        }
                ) {
                    Text(
                        text = "移入系统回收站 (${CalendarUtils.formatBytes(pendingBytes)})",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (newAlbumDialogOpen && activeItemNow != null) {
        AlertDialog(
            onDismissRequest = { newAlbumDialogOpen = false },
            containerColor = DarkroomTokens.SurfaceLevel2,
            title = { Text("新建并归档到相册", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newAlbumTitle,
                    onValueChange = { newAlbumTitle = it },
                    singleLine = true,
                    placeholder = { Text("例如：旅行、美食、宠物") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newAlbumTitle.isNotBlank()) {
                            onQuickCreateBookAndArchive(newAlbumTitle.trim(), activeItemNow.bestPhoto.id)
                            scope.launch {
                                val next = (activeIdxNow + 1).coerceAtMost((visibleItems.size - 1).coerceAtLeast(0))
                                scrollPosition.animateTo(next.toFloat())
                            }
                        }
                        newAlbumDialogOpen = false
                    }
                ) {
                    Text("归档", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { newAlbumDialogOpen = false }) {
                    Text("取消", color = DarkroomTokens.TextSecondary)
                }
            }
        )
    }
}
