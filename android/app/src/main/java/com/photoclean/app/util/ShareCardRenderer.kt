package com.photoclean.app.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.DrawableCompat
import com.photoclean.app.R
import com.photoclean.app.data.model.AnnualReportData
import com.photoclean.app.data.model.PhotoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a crisp 1080x1440 FlipYear-style OLED Stamp Share Card PNG (3:4 Xiaohongshu portrait ratio)
 * and supports saving to device gallery or sharing via Android ShareSheet.
 */
object ShareCardRenderer {

    suspend fun renderStampCardBitmap(
        context: Context,
        year: Int,
        month: Int,
        deletedCount: Int,
        freedBytes: Long,
        keptPhotos: List<PhotoItem>,
        clearedDays: Set<Int>
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val theme = CalendarUtils.themeForMonth(month)

        // Pure OLED black backdrop
        canvas.drawColor(Color.BLACK)

        // Outer metallic dark glass card
        val cardRect = RectF(56f, 72f, width - 56f, height - 72f)
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(0xFF2D2D32.toInt(), 0xFF151519.toInt(), 0xFF0B0B0D.toInt()),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, 64f, 64f, cardBgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0x26FFFFFF
        }
        canvas.drawRoundRect(cardRect, 64f, 64f, borderPaint)

        // Brand stamp header inside card
        val badgeRect = RectF(108f, 118f, 162f, 172f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBg)
        canvas.drawRoundRect(badgeRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x44FFFFFF
        })
        val badgeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(year.toString().takeLast(2), badgeRect.centerX(), badgeRect.centerY() + 8f, badgeTxt)

        val brandTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("PhotoClean", 180f, 158f, brandTxt)

        // White mini calendar card
        val calRect = RectF(104f, 206f, width - 104f, 804f)
        canvas.drawRoundRect(calRect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val monthName = CalendarUtils.monthNameZh(month)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentArgb
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(monthName, calRect.left + 38f, calRect.top + 74f, accentPaint)

        val yearSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA1A1AA.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val monthNameWidth = accentPaint.measureText(monthName)
        canvas.drawText(year.toString(), calRect.left + 52f + monthNameWidth, calRect.top + 74f, yearSubPaint)

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentArgb
            textSize = 54f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(String.format("%02d", month), calRect.right - 38f, calRect.top + 74f, numPaint)

        // Weekday header pills
        val gridLeft = calRect.left + 32f
        val gridRight = calRect.right - 32f
        val colWidth = (gridRight - gridLeft) / 7f
        val pillTop = calRect.top + 96f
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.pillBgArgb }
        val pillTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentArgb
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        CalendarUtils.WEEK_LABELS_ZH.forEachIndexed { idx, label ->
            val r = RectF(gridLeft + idx * colWidth + 5f, pillTop, gridLeft + (idx + 1) * colWidth - 5f, pillTop + 34f)
            canvas.drawRoundRect(r, 17f, 17f, pillPaint)
            canvas.drawText(label, r.centerX(), r.centerY() + 8f, pillTxtPaint)
        }

        // Calendar grid
        val cells = CalendarUtils.getMonthCalendarCells(year, month)
        val rows = cells.size / 7
        val gridTop = pillTop + 48f
        val gridBottom = calRect.bottom - 28f
        val cellHeight = (gridBottom - gridTop) / rows.coerceAtLeast(5)
        val dayPhotoMap = keptPhotos.associateBy { it.day }

        val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0xFFEFEFEF.toInt()
        }
        val dayTextDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8E8E93.toInt()
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }
        val dayTextWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
            setShadowLayer(4f, 0f, 1f, 0xCC000000.toInt())
        }

        cells.forEachIndexed { idx, day ->
            val row = idx / 7
            val col = idx % 7
            val cellRect = RectF(
                gridLeft + col * colWidth,
                gridTop + row * cellHeight,
                gridLeft + (col + 1) * colWidth,
                gridTop + (row + 1) * cellHeight
            )
            if (day != null) {
                val photo = dayPhotoMap[day]
                if (photo != null) {
                    val thumb = loadScaledBitmap(context, photo, 180)
                    if (thumb != null) {
                        drawCenterCropped(canvas, thumb, cellRect)
                        thumb.recycle()
                    }
                    canvas.drawText(day.toString(), cellRect.right - 8f, cellRect.top + 24f, dayTextWhite)
                } else {
                    canvas.drawText(day.toString(), cellRect.right - 8f, cellRect.top + 24f, dayTextDark)
                    if (clearedDays.contains(day)) {
                        drawVectorIcon(
                            context = context,
                            canvas = canvas,
                            drawableRes = R.drawable.ic_material_star,
                            tintArgb = theme.accentArgb,
                            cx = cellRect.centerX(),
                            cy = cellRect.centerY(),
                            sizePx = 28f
                        )
                    }
                }
            }
            canvas.drawRect(cellRect, gridLinePaint)
        }

        // Rotated double-ring circular stamp (no center fold shadow over calendar)
        canvas.save()
        val stampCx = calRect.right - 122f
        val stampCy = calRect.bottom - 108f
        canvas.rotate(-12f, stampCx, stampCy)
        canvas.drawCircle(stampCx, stampCy, 86f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD8FFFFFF.toInt() })
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.accentArgb
            strokeWidth = 5f
        }
        canvas.drawCircle(stampCx, stampCy, 84f, ringPaint)
        ringPaint.strokeWidth = 2.5f
        canvas.drawCircle(stampCx, stampCy, 74f, ringPaint)
        val stampTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentArgb
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(monthName, stampCx, stampCy - 4f, stampTitle)
        stampTitle.textSize = 26f
        canvas.drawText("已清理", stampCx, stampCy + 30f, stampTitle)
        canvas.restore()

        // Center Hero Stats
        val titleStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${monthName}已清理", width / 2f, 898f, titleStatPaint)

        val freedText = CalendarUtils.formatBytes(freedBytes)
        val heroStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 112f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(freedText, width / 2f, 1018f, heroStatPaint)

        val eqCount = CalendarUtils.equivalentPhotosCount(freedBytes).coerceAtLeast(deletedCount)
        val subStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x80FFFFFF.toInt()
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("相当于又能多拍 $eqCount 张照片", width / 2f, 1074f, subStatPaint)

        // 5 Fanned Kept Photos along bottom
        val fanPhotos = keptPhotos.take(5)
        if (fanPhotos.isNotEmpty()) {
            val photoW = 166f
            val photoH = 204f
            val centerIndex = (fanPhotos.size - 1) / 2f
            val baseY = 1234f
            fanPhotos.forEachIndexed { idx, photo ->
                val offset = idx - centerIndex
                val cx = width / 2f + offset * 126f
                val cy = baseY + kotlin.math.abs(offset) * 14f
                val angle = offset * 5.5f
                canvas.save()
                canvas.rotate(angle, cx, cy)
                val r = RectF(cx - photoW / 2f, cy - photoH / 2f, cx + photoW / 2f, cy + photoH / 2f)
                val clipPath = Path().apply { addRoundRect(r, 28f, 28f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clipPath)
                val thumb = loadScaledBitmap(context, photo, 260)
                if (thumb != null) {
                    drawCenterCropped(canvas, thumb, r)
                    thumb.recycle()
                } else {
                    canvas.drawRect(r, Paint().apply { color = 0xFF1F1F24.toInt() })
                }
                canvas.restore()
                canvas.drawRoundRect(r, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = 0x33FFFFFF
                })
                canvas.restore()
            }
        }

        bitmap
    }

    /**
     * Renders a crisp 1080x1440 (3:4 Xiaohongshu Portrait Poster) Annual Cleanup Report Bitmap.
     */
    suspend fun renderAnnualReportBitmap(
        context: Context,
        report: AnnualReportData
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(Color.BLACK)

        val cardRect = RectF(48f, 52f, width - 48f, height - 52f)
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(0xFF28282E.toInt(), 0xFF141418.toInt(), 0xFF09090C.toInt()),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardBgPaint)
        canvas.drawRoundRect(cardRect, 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0x26FFFFFF
        })

        // Brand row
        val badgeRect = RectF(96f, 102f, 148f, 154f)
        canvas.drawRoundRect(badgeRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK })
        canvas.drawRoundRect(badgeRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x44FFFFFF
        })
        canvas.drawText(
            report.year.toString().takeLast(2),
            badgeRect.centerX(),
            badgeRect.centerY() + 8f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            "PhotoClean",
            166f,
            139f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xD2FFFFFF.toInt()
                textSize = 32f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
        )
        canvas.drawText(
            "3:4 年度战报",
            width - 96f,
            138f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x73FFFFFF
                textSize = 24f
                textAlign = Paint.Align.RIGHT
            }
        )

        // Hero stats
        canvas.drawText(
            "${report.year} 年度相册清理战报",
            width / 2f,
            232f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB8FFFFFF.toInt()
                textSize = 36f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            CalendarUtils.formatBytes(report.freedBytes),
            width / 2f,
            368f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 122f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        val eq = CalendarUtils.equivalentPhotosCount(report.freedBytes).coerceAtLeast(report.deletedCount)
        canvas.drawText(
            "累计清理 ${report.deletedCount} 项 · 相当于又能多拍 $eq 张照片",
            width / 2f,
            428f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x85FFFFFF.toInt()
                textSize = 28f
                textAlign = Paint.Align.CENTER
            }
        )

        // 12-Month Stamp Wall
        val wallRect = RectF(96f, 482f, width - 96f, 760f)
        canvas.drawRoundRect(wallRect, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0CFFFFFF })
        canvas.drawRoundRect(wallRect, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x18FFFFFF
        })
        canvas.drawText(
            "年度 12 月盖章墙",
            wallRect.left + 32f,
            wallRect.top + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x8CFFFFFF.toInt()
                textSize = 24f
            }
        )
        canvas.drawText(
            "已点亮 ${report.cleanedMonthsCount} / 12 月",
            wallRect.right - 32f,
            wallRect.top + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE9D5FF.toInt()
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.RIGHT
            }
        )

        val cols = 6
        val gapX = 16f
        val gapY = 18f
        val pillW = (wallRect.width() - 64f - gapX * (cols - 1)) / cols
        val pillH = 74f
        report.months.forEachIndexed { idx, m ->
            val col = idx % cols
            val row = idx / cols
            val px = wallRect.left + 32f + col * (pillW + gapX)
            val py = wallRect.top + 82f + row * (pillH + gapY)
            val r = RectF(px, py, px + pillW, py + pillH)
            val mTheme = CalendarUtils.themeForMonth(m.month)
            if (m.cleaned) {
                val fillCol = (0x45 shl 24) or (mTheme.accentArgb and 0x00FFFFFF)
                canvas.drawRoundRect(r, 37f, 37f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol })
                canvas.drawRoundRect(r, 37f, 37f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = mTheme.accentArgb
                })
            } else {
                canvas.drawRoundRect(r, 37f, 37f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0AFFFFFF })
                canvas.drawRoundRect(r, 37f, 37f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                    color = 0x29FFFFFF
                })
            }
            if (m.cleaned) {
                canvas.drawText(
                    "${m.month}月",
                    r.centerX() - 12f,
                    r.centerY() + 9f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 23f
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                    }
                )
                drawVectorIcon(
                    context = context,
                    canvas = canvas,
                    drawableRes = R.drawable.ic_material_check,
                    tintArgb = Color.WHITE,
                    cx = r.centerX() + 26f,
                    cy = r.centerY(),
                    sizePx = 22f
                )
            } else {
                canvas.drawText(
                    "${m.month}月",
                    r.centerX(),
                    r.centerY() + 9f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0x57FFFFFF
                        textSize = 23f
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                    }
                )
            }
        }

        // 6 Highlight Moments 3x2 Grid
        val gridY = 816f
        canvas.drawText(
            "年度保留的高光瞬间 · 共 ${report.keptCount} 项",
            96f,
            gridY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x85FFFFFF.toInt()
                textSize = 24f
            }
        )
        val cellGap = 18f
        val cellW = (width - 192f - cellGap * 2) / 3f
        val cellH = 226f
        for (i in 0 until 6) {
            val col = i % 3
            val row = i / 3
            val cx = 96f + col * (cellW + cellGap)
            val cy = gridY + 26f + row * (cellH + cellGap)
            val cellRect = RectF(cx, cy, cx + cellW, cy + cellH)
            val clipPath = Path().apply { addRoundRect(cellRect, 24f, 24f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            val photo = report.highlightPhotos.getOrNull(i)
            val thumb = photo?.let { loadScaledBitmap(context, it, 360) }
            if (thumb != null) {
                drawCenterCropped(canvas, thumb, cellRect)
                thumb.recycle()
            } else {
                canvas.drawRect(cellRect, Paint().apply { color = 0x10FFFFFF })
            }
            canvas.restore()
            canvas.drawRoundRect(cellRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = 0x22FFFFFF
            })
        }

        canvas.drawText(
            "100% 本地离线整理 · PhotoClean 3D 翻页书",
            width / 2f,
            height - 84f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x5CFFFFFF
                textSize = 22f
                textAlign = Paint.Align.CENTER
            }
        )

        bitmap
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$fileName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PhotoClean")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ) {
        val uri: Uri = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
            val file = File(dir, "$fileName.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享月度清理邮票"))
    }

    private fun loadScaledBitmap(context: Context, photo: PhotoItem, maxDim: Int): Bitmap? {
        return runCatching {
            val streamProvider: () -> java.io.InputStream? = {
                val uriStr = photo.contentUri
                if (uriStr.startsWith("file:///android_asset/")) {
                    context.assets.open(uriStr.removePrefix("file:///android_asset/"))
                } else {
                    context.contentResolver.openInputStream(Uri.parse(uriStr))
                }
            }
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            streamProvider()?.use { BitmapFactory.decodeStream(it, null, opts) }
            val maxSide = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
            val sample = (maxSide / maxDim).coerceAtLeast(1)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            streamProvider()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }.getOrNull()
    }

    private fun drawCenterCropped(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val dstRatio = dst.width() / dst.height()
        val bmpRatio = bw / bh
        val srcRect = if (bmpRatio > dstRatio) {
            val newW = bh * dstRatio
            val left = ((bw - newW) / 2f).toInt()
            Rect(left, 0, (left + newW).toInt(), bmp.height)
        } else {
            val newH = bw / dstRatio
            val top = ((bh - newH) / 2f).toInt()
            Rect(0, top, bmp.width, (top + newH).toInt())
        }
        canvas.drawBitmap(bmp, srcRect, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawVectorIcon(
        context: Context,
        canvas: Canvas,
        drawableRes: Int,
        tintArgb: Int,
        cx: Float,
        cy: Float,
        sizePx: Float
    ) {
        val raw = ContextCompat.getDrawable(context, drawableRes) ?: return
        val wrapped = DrawableCompat.wrap(raw.mutate())
        DrawableCompat.setTint(wrapped, tintArgb)
        val half = (sizePx / 2f).toInt()
        wrapped.setBounds(
            (cx - half).toInt(),
            (cy - half).toInt(),
            (cx + half).toInt(),
            (cy + half).toInt()
        )
        wrapped.draw(canvas)
    }
}
