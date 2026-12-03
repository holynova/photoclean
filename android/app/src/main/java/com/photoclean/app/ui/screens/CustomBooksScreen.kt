package com.photoclean.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.photoclean.app.data.model.CustomBookSummary
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.ui.components.CenterFoldCrease
import com.photoclean.app.ui.components.GlassCircleButton
import com.photoclean.app.ui.components.Yearbook3DCover
import com.photoclean.app.ui.theme.DarkroomTokens
import com.photoclean.app.util.CalendarUtils
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomBooksScreen(
    books: List<CustomBookSummary>,
    allPhotos: List<PhotoItem>,
    onCreateBook: (title: String, accentHex: String, photoIds: List<Long>) -> Unit,
    onDeleteBook: (Long) -> Unit,
    onOpenLightbox: (List<PhotoItem>, Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var readingBook by remember { mutableStateOf<CustomBookSummary?>(null) }
    var createSheetOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomTokens.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (readingBook != null) {
            val book = readingBook!!
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    GlassCircleButton(onClick = { readingBook = null }, size = 48.dp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "返回",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = book.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    GlassCircleButton(
                        onClick = {
                            onDeleteBook(book.id)
                            readingBook = null
                        },
                        size = 48.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "删除主题书",
                            tint = DarkroomTokens.DangerRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (book.photos.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无照片", color = DarkroomTokens.TextSecondary)
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { book.photos.size })
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 48.dp)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 28.dp),
                            pageSpacing = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) { page ->
                            val photo = book.photos[page]
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .graphicsLayer {
                                        cameraDistance = 16f * density
                                        rotationY = (pageOffset * -20f).coerceIn(-28f, 28f)
                                        val s = 1f - absOffset * 0.08f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { onOpenLightbox(book.photos, page) }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(photo.contentUri)
                                        .size(1100)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                CenterFoldCrease(modifier = Modifier.align(Alignment.Center))
                                Text(
                                    text = "${page + 1} / ${book.photos.size}",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    GlassCircleButton(onClick = onBack, size = 48.dp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "返回",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = "自定义主题书",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    GlassCircleButton(onClick = { createSheetOpen = true }, size = 48.dp) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "新建主题书",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (books.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("还没有自定义翻页书", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text("点击右上角 + 装订旅行、宠物或聚会专属纪念册", color = DarkroomTokens.TextSecondary, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(books, key = { it.id }) { book ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable { readingBook = book }
                            ) {
                                Yearbook3DCover(
                                    yearLabel = book.title.take(4),
                                    coverPhoto = book.coverPhoto,
                                    bandColor = CalendarUtils.getYearBandColor(book.id.toInt(), book.accentHex),
                                    width = 136.dp,
                                    height = 162.dp
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(book.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("${book.photos.size} 张照片", color = DarkroomTokens.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (createSheetOpen) {
        var title by remember { mutableStateOf("") }
        var selectedIds by remember { mutableStateOf(setOf<Long>()) }
        val accentChoices = listOf("#F7C600", "#1AA3C4", "#F5342A", "#2EB85C", "#9B6BFF")
        var selectedAccent by remember { mutableStateOf(accentChoices.first()) }

        ModalBottomSheet(
            onDismissRequest = { createSheetOpen = false },
            containerColor = Color(0xFF141418),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                Text("装订新主题书", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    placeholder = { Text("例如：京都秋日、毛孩子成长录") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    accentChoices.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (hex == selectedAccent) 2.5.dp else 0.dp,
                                    color = Color.White,
                                    shape = CircleShape
                                )
                                .clickable { selectedAccent = hex }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("选择照片（已选 ${selectedIds.size} 张）", color = DarkroomTokens.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    items(allPhotos.take(40), key = { it.id }) { photo ->
                        val picked = selectedIds.contains(photo.id)
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (picked) 2.dp else 0.dp,
                                    color = if (picked) Color.White else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedIds = if (picked) selectedIds - photo.id else selectedIds + photo.id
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
                            if (picked) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(DarkroomTokens.SelectBlue)
                                ) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(if (title.isNotBlank() && selectedIds.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.25f))
                        .clickable(enabled = title.isNotBlank() && selectedIds.isNotEmpty()) {
                            onCreateBook(title.trim(), selectedAccent, selectedIds.toList())
                            createSheetOpen = false
                        }
                ) {
                    Text("完成装订", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
