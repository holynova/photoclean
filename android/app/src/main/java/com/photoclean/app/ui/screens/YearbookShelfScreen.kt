package com.photoclean.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.photoclean.app.data.model.DiagnosticsSummary
import com.photoclean.app.data.model.RecommendedCleanup
import com.photoclean.app.data.model.YearbookSummary
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.components.GlassPillButton
import com.photoclean.app.ui.components.Yearbook3DCover
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Screen 01: 年鉴弧形转盘 (Prototype A · OLED Pure Dark)
 */
@Composable
fun YearbookShelfScreen(
    yearbooks: List<YearbookSummary>,
    recommendedCleanup: RecommendedCleanup?,
    diagnostics: DiagnosticsSummary?,
    isLoading: Boolean,
    hasPermission: Boolean,
    useDemoMode: Boolean,
    onRequestPermission: () -> Unit,
    onEnableDemoMode: () -> Unit,
    onOpenYearbook: (Int) -> Unit,
    onStartCleanup: (Int, Int) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onStartRandomBlindBox: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val ordered = remember(yearbooks) { yearbooks.sortedBy { it.year } }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Default to middle/recent year like Prototype A (e.g. 2025 active when 2024/2025/2026 exist)
    val initialIndex = remember(ordered.size) {
        if (ordered.size >= 3) ordered.size - 2 else (ordered.size - 1).coerceAtLeast(0)
    }
    val scrollPosition = remember { Animatable(initialIndex.toFloat()) }
    var lastHapticIndex by remember { mutableIntStateOf(initialIndex) }

    LaunchedEffect(ordered.size) {
        if (ordered.isNotEmpty()) {
            val target = scrollPosition.value.coerceIn(0f, ordered.lastIndex.toFloat())
            scrollPosition.snapTo(if (ordered.size >= 3 && scrollPosition.value == 0f) (ordered.size - 2).toFloat() else target)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomTokens.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top-right Profile Circle Button (48dp touch target)
        GlassCircleButton(
            onClick = onOpenProfile,
            size = 48.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 16.dp)
                .zIndex(40f)
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "相册与设置",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.6f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            ordered.isEmpty() -> {
                EmptyPermissionOnboarding(
                    hasPermission = hasPermission,
                    onRequestPermission = onRequestPermission,
                    onEnableDemoMode = onEnableDemoMode,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> {
                val dragStepPx = with(density) { 210.dp.toPx() }

                // Curved Yearbook Spatial Arc Wheel
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(ordered.size) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        val next = (scrollPosition.value - dragAmount / dragStepPx)
                                            .coerceIn(-0.25f, (ordered.lastIndex + 0.25f))
                                        scrollPosition.snapTo(next)
                                        val nearest = next.roundToInt().coerceIn(0, ordered.lastIndex)
                                        if (nearest != lastHapticIndex) {
                                            lastHapticIndex = nearest
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        val target = scrollPosition.value
                                            .roundToInt()
                                            .coerceIn(0, ordered.lastIndex)
                                            .toFloat()
                                        scrollPosition.animateTo(
                                            target,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    val pos = scrollPosition.value
                    ordered.forEachIndexed { idx, yb ->
                        val rel = idx - pos
                        if (abs(rel) > 2.4f) return@forEachIndexed

                        val isActive = abs(rel) < 0.35f
                        val absRel = abs(rel)

                        // Exact Prototype A curved spatial geometry
                        val bookYDp = rel * 218f
                        val bookXDp = 54f - (absRel * absRel) * 20f
                        val bookAngle = rel * 13.5f
                        val bookScale = (1f - absRel * 0.11f).coerceIn(0.76f, 1f)
                        val bookAlpha = (1f - absRel * 0.34f).coerceIn(0.28f, 1f)

                        val labelYDp = rel * 202f
                        val labelXDp = -126f + (absRel * absRel) * 12f
                        val labelAngle = rel * 13f
                        val labelAlpha = (1f - absRel * 0.38f).coerceIn(0.26f, 1f)

                        val bandColor = CalendarUtils.getYearBandColor(yb.year, yb.customAccentHex)
                        val zOrder = 20f - absRel

                        // Left Curved Serif Year Label
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .zIndex(zOrder)
                                .offset {
                                    IntOffset(
                                        x = (labelXDp * density.density).roundToInt(),
                                        y = (labelYDp * density.density).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    rotationZ = labelAngle
                                    alpha = labelAlpha
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    scope.launch {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scrollPosition.animateTo(idx.toFloat(), spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                        ) {
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = yb.year.toString(),
                                fontFamily = DarkroomTokens.SerifFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isActive) 30.sp else 22.sp,
                                color = Color.White
                            )
                        }

                        // Right Curved 3D Flipbook Cover
                        Box(
                            modifier = Modifier
                                .zIndex(zOrder)
                                .offset {
                                    IntOffset(
                                        x = (bookXDp * density.density).roundToInt(),
                                        y = (bookYDp * density.density).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    rotationZ = bookAngle
                                    scaleX = bookScale
                                    scaleY = bookScale
                                    alpha = bookAlpha
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (isActive) {
                                        SoundEngine.playPaperFlip()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenYearbook(yb.year)
                                    } else {
                                        scope.launch {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            scrollPosition.animateTo(idx.toFloat(), spring(stiffness = Spring.StiffnessMediumLow))
                                        }
                                    }
                                }
                        ) {
                            Yearbook3DCover(
                                yearLabel = yb.year.toString(),
                                coverPhoto = yb.coverPhoto,
                                bandColor = bandColor,
                                width = 166.dp,
                                height = 194.dp
                            )
                        }
                    }
                }

                // Bottom-left Compact Diagnostics & Random Blind-Box Pills (monochrome darkroom, Material Icons)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 22.dp)
                        .zIndex(40f)
                ) {
                    GlassPillButton(
                        onClick = onOpenDiagnostics,
                        horizontalPadding = 14.dp,
                        verticalPadding = 12.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = "空间诊断",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (diagnostics != null && diagnostics.totalReclaimableBytes > 0L) {
                                "可释 ${CalendarUtils.formatBytes(diagnostics.totalReclaimableBytes)}"
                            } else "诊断",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    GlassPillButton(
                        onClick = {
                            SoundEngine.playPaperFlip()
                            onStartRandomBlindBox()
                        },
                        horizontalPadding = 14.dp,
                        verticalPadding = 12.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "随机盲盒",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "盲盒",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Bottom-right Clean Glass Pill
                if (recommendedCleanup != null) {
                    GlassPillButton(
                        onClick = {
                            SoundEngine.playPaperFlip()
                            onStartCleanup(recommendedCleanup.year, recommendedCleanup.month)
                        },
                        horizontalPadding = 18.dp,
                        verticalPadding = 12.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 22.dp)
                            .zIndex(40f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "清理",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPermissionOnboarding(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onEnableDemoMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 32.dp)
    ) {
        Text(
            text = "PhotoClean",
            fontFamily = DarkroomTokens.SerifFamily,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (hasPermission) "暂未检测到本地照片" else "纯本地离线整理相册 · 零上传零订阅",
            fontSize = 13.sp,
            color = DarkroomTokens.TextSecondary
        )
        Spacer(Modifier.height(28.dp))

        if (!hasPermission) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onRequestPermission)
                    .padding(horizontal = 26.dp, vertical = 13.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "授权读取系统相册",
                    color = Color.Black,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        GlassPillButton(
            onClick = onEnableDemoMode,
            horizontalPadding = 24.dp,
            verticalPadding = 13.dp
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "体验演示相册",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
