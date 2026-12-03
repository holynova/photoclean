package com.photoclean.app.ui.screens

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoclean.app.data.model.OnThisDayGroup
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.ui.components.CenterFoldCrease
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.components.GlassPillButton
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

/**
 * Screen 06: 那年今日 · 3D 翻页书 (Prototype A · Deep Twilight Navy Darkroom)
 */
@Composable
fun OnThisDayScreen(
    month: Int,
    day: Int,
    groups: List<OnThisDayGroup>,
    onShiftDay: (Long) -> Unit,
    onOpenLightbox: (List<PhotoItem>, Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val flatPhotos = remember(groups) { groups.flatMap { it.photos } }
    val yearCount = remember(groups) { groups.map { it.year }.distinct().size }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1C273A), Color(0xFF090A0F), Color(0xFF050507)),
                    center = Offset(280f, 320f),
                    radius = 1280f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar: (<) left, date stepper right
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCircleButton(onClick = { onShiftDay(-1) }, size = 48.dp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "前一天",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                GlassCircleButton(onClick = { onShiftDay(1) }, size = 48.dp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "后一天",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Center Full-Bleed Folded 3D Photo Spread
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 84.dp)
        ) {
            Text(
                text = "$month 月 $day 日",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(34.dp))

            if (flatPhotos.isEmpty()) {
                Text(
                    text = "这一天暂无往年照片，点右上角翻看前后日期",
                    color = DarkroomTokens.TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                val pagerState = rememberPagerState(
                    initialPage = (flatPhotos.lastIndex).coerceAtLeast(0),
                    pageCount = { flatPhotos.size }
                )

                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage }
                        .distinctUntilChanged()
                        .drop(1)
                        .collect {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            SoundEngine.playPaperFlip()
                        }
                }

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    pageSpacing = 12.dp,
                    beyondViewportPageCount = 2,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val photo = flatPhotos[page]
                    val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(268.dp)
                            .graphicsLayer {
                                cameraDistance = 16f * density
                                rotationY = (pageOffset * -20f).coerceIn(-28f, 28f)
                                val s = 1f - absOffset * 0.08f
                                scaleX = s
                                scaleY = s
                                alpha = 1f - absOffset * 0.22f
                            }
                            .shadow(28.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF141416))
                            .clickable { onOpenLightbox(flatPhotos, page) }
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(photo.contentUri)
                                .size(1100)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        CenterFoldCrease(modifier = Modifier.align(Alignment.Center))

                        // Giant Bold Serif Year Overlay Top-Left
                        Text(
                            text = photo.year.toString(),
                            style = TextStyle(
                                fontFamily = DarkroomTokens.SerifFamily,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                shadow = Shadow(
                                    color = Color(0xA6000000),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 10f
                                )
                            ),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 16.dp, top = 12.dp)
                        )

                        // Bottom Page Numbers (Left & Right Spread Pagination)
                        Text(
                            text = "${page * 2 + 1}",
                            style = TextStyle(
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                shadow = Shadow(Color.Black, Offset(0f, 1f), 4f)
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 16.dp, bottom = 10.dp)
                        )
                        Text(
                            text = "${page * 2 + 2}",
                            style = TextStyle(
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                shadow = Shadow(Color.Black, Offset(0f, 1f), 4f)
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 10.dp)
                        )
                    }
                }
            }
        }

        // Bottom Pill: "那年今日 · 共 N 年回忆"
        GlassPillButton(
            onClick = {},
            horizontalPadding = 20.dp,
            verticalPadding = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = if (yearCount > 0) "那年今日 · 共 $yearCount 年回忆" else "那年今日 · 往年瞬间",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
