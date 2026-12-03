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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoclean.app.data.model.CleanupDeckItem
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils

/**
 * Screen 04: Similar Burst Compare (OLED Darkroom, tap hero for immersive fullscreen zoom).
 */
@Composable
fun StackCompareScreen(
    item: CleanupDeckItem,
    initialPendingTrashIds: Set<Long>,
    onPhotoFocused: (PhotoItem) -> Unit,
    onOpenFullscreen: (List<PhotoItem>, Int) -> Unit,
    onApplyDecision: (keepIds: List<Long>, trashIds: List<Long>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val photos = item.photos

    // By default keep only bestPhoto (or respect existing pending selection)
    var keptIds by remember(item.key) {
        val preKept = photos.filterNot { initialPendingTrashIds.contains(it.id) }.map { it.id }.toSet()
        val initial = if (preKept.size == photos.size) setOf(item.bestPhoto.id) else preKept
        mutableStateOf(initial.ifEmpty { setOf(item.bestPhoto.id) })
    }
    var focusedIndex by remember(item.key) { mutableIntStateOf(0) }

    val focusedPhoto = photos.getOrElse(focusedIndex) { photos.first() }
    val isFocusedKept = keptIds.contains(focusedPhoto.id)
    val isFocusedBest = focusedPhoto.id == item.bestPhoto.id

    LaunchedEffect(focusedPhoto.id) {
        onPhotoFocused(focusedPhoto)
    }

    fun toggleKeep(photoId: Long) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        keptIds = if (keptIds.contains(photoId)) keptIds - photoId else keptIds + photoId
    }

    fun commit() {
        val keepList = photos.filter { keptIds.contains(it.id) }.map { it.id }
        val trashList = photos.filterNot { keptIds.contains(it.id) }.map { it.id }
        onApplyDecision(keepList, trashList)
    }

    val keepCount = keptIds.size
    val deleteCount = (photos.size - keepCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomTokens.DeepDarkroom)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // Top Bar (48dp touch targets)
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "${photos.size} 张相似",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = CalendarUtils.formatDateTimeCity(focusedPhoto.takenAtMillis, focusedPhoto.cityName),
                    color = DarkroomTokens.TextSecondary,
                    fontSize = 11.sp
                )
            }

            GlassCircleButton(
                onClick = { commit() },
                size = 48.dp,
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "确认",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Hero Preview Card — tap opens immersive fullscreen zoom; tap check circle toggles keep/delete
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(26.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(22.dp))
                .border(
                    width = if (isFocusedKept) 2.dp else 1.dp,
                    color = if (isFocusedKept) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable { onOpenFullscreen(photos, focusedIndex) }
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(focusedPhoto.contentUri)
                    .size(1200)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isFocusedKept) 1f else 0.55f)
            )

            // Top-Left Best Shot Pill
            if (isFocusedBest) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = DarkroomTokens.BestStarYellow,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "最佳 · 最清晰",
                        color = DarkroomTokens.BestStarYellow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Top-Right Selection Toggle Circle (48dp touch area)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .clickable { toggleKeep(focusedPhoto.id) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isFocusedKept) DarkroomTokens.SelectBlue else Color.Black.copy(alpha = 0.4f))
                        .border(2.dp, Color.White, CircleShape)
                ) {
                    if (isFocusedKept) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "已选保留",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Bottom-Left Fullscreen Hint Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "全屏看图",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "全屏",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Bottom-Right Size Pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = CalendarUtils.formatBytes(focusedPhoto.sizeBytes),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Burst Filmstrip Selector Row (3-column equal grid for <= 3 photos, scrollable for 4+)
        if (photos.size <= 3) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                photos.forEachIndexed { idx, photo ->
                    BurstThumbnailTile(
                        photo = photo,
                        isBest = photo.id == item.bestPhoto.id,
                        isKept = keptIds.contains(photo.id),
                        isFocused = idx == focusedIndex,
                        onSelectFocus = { focusedIndex = idx },
                        onToggleKeep = {
                            focusedIndex = idx
                            toggleKeep(photo.id)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(photos, key = { _, p -> p.id }) { idx, photo ->
                    BurstThumbnailTile(
                        photo = photo,
                        isBest = photo.id == item.bestPhoto.id,
                        isKept = keptIds.contains(photo.id),
                        isFocused = idx == focusedIndex,
                        onSelectFocus = { focusedIndex = idx },
                        onToggleKeep = {
                            focusedIndex = idx
                            toggleKeep(photo.id)
                        },
                        modifier = Modifier.size(width = 98.dp, height = 130.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Bottom Wide Solid White CTA Pill: "保留 X 张 · 删除 Y 张"
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable { commit() }
        ) {
            Text(
                text = "保留 $keepCount 张 · 删除 $deleteCount 张",
                color = Color.Black,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun BurstThumbnailTile(
    photo: com.photoclean.app.data.model.PhotoItem,
    isBest: Boolean,
    isKept: Boolean,
    isFocused: Boolean,
    onSelectFocus: () -> Unit,
    onToggleKeep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .aspectRatio(0.75f)
            .clip(RoundedCornerShape(16.dp))
            .alpha(if (isKept || isFocused) 1f else 0.48f)
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = if (isFocused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onSelectFocus() }
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(photo.contentUri)
                .size(320)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (isBest) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = DarkroomTokens.BestStarYellow,
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (isKept) DarkroomTokens.SelectBlue else Color.Black.copy(alpha = 0.25f))
                .border(1.5.dp, Color.White.copy(alpha = if (isKept) 1f else 0.8f), CircleShape)
                .clickable { onToggleKeep() }
        ) {
            if (isKept) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = CalendarUtils.formatBytes(photo.sizeBytes),
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
