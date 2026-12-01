package com.ascii.livewallpaper.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import java.nio.ByteBuffer

/**
 * Generates an 8x8 glyph texture atlas (512x512 RGBA8888) for any ASCII/Unicode ramp.
 * Supports built-in presets, Block dithers, Braille dot matrices, and arbitrary user customChars.
 */
object GlyphAtlas {

    const val GRID_COLS = 8
    const val GRID_ROWS = 8
    const val CELL_PX = 64
    const val ATLAS_SIZE = GRID_COLS * CELL_PX // 512x512
    const val MAX_CHARS = GRID_COLS * GRID_ROWS // 64

    data class AtlasBitmap(
        val width: Int,
        val height: Int,
        val charCount: Int,
        val pixels: ByteBuffer,
    )

    fun buildAtlas(rampGlyphs: List<String>): AtlasBitmap {
        val effective = rampGlyphs.ifEmpty { listOf(" ", ".", ":", "-", "=", "+", "*", "#", "%", "@") }
            .take(MAX_CHARS)
        val bitmap = createBitmap(ATLAS_SIZE, ATLAS_SIZE)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = 1.4f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = CELL_PX * 0.84f
            textAlign = Paint.Align.CENTER
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val bounds = Rect()

        for (i in effective.indices) {
            val glyph = effective[i]
            val col = i % GRID_COLS
            val row = i / GRID_COLS
            val left = col * CELL_PX.toFloat()
            val top = row * CELL_PX.toFloat()

            val singleChar = if (glyph.length == 1) glyph[0] else null
            when {
                glyph == " " -> { /* Keep empty black */ }
                glyph == "░" -> drawBlockDither(canvas, left, top, 1, fillPaint)
                glyph == "▒" -> drawBlockDither(canvas, left, top, 2, fillPaint)
                glyph == "▓" -> drawBlockDither(canvas, left, top, 3, fillPaint)
                glyph == "█" -> drawBlockDither(canvas, left, top, 4, fillPaint)
                singleChar != null && singleChar in '\u2800'..'\u28FF' ->
                    drawBrailleGlyph(canvas, left, top, singleChar, fillPaint)
                else -> {
                    paint.getTextBounds(glyph, 0, glyph.length, bounds)
                    val cx = left + CELL_PX * 0.5f
                    val cy = top + CELL_PX * 0.5f - bounds.exactCenterY()
                    canvas.drawText(glyph, cx, cy, paint)
                }
            }
        }

        val buf = ByteBuffer.allocateDirect(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(buf)
        buf.position(0)
        bitmap.recycle()

        return AtlasBitmap(
            width = ATLAS_SIZE,
            height = ATLAS_SIZE,
            charCount = effective.size,
            pixels = buf,
        )
    }

    private fun drawBlockDither(
        canvas: Canvas,
        left: Float,
        top: Float,
        level: Int,
        paint: Paint,
    ) {
        val pad = 4f
        val size = CELL_PX - pad * 2f
        if (level >= 4) {
            canvas.drawRect(left + pad, top + pad, left + pad + size, top + pad + size, paint)
            return
        }
        val grid = 4
        val step = size / grid
        for (y in 0 until grid) {
            for (x in 0 until grid) {
                val draw = when (level) {
                    1 -> (x + y * 2) % 4 == 0
                    2 -> (x + y) % 2 == 0
                    3 -> (x + y * 2) % 4 != 0
                    else -> false
                }
                if (draw) {
                    val rx = left + pad + x * step
                    val ry = top + pad + y * step
                    canvas.drawRect(rx, ry, rx + step * 0.88f, ry + step * 0.88f, paint)
                }
            }
        }
    }

    private fun drawBrailleGlyph(
        canvas: Canvas,
        left: Float,
        top: Float,
        ch: Char,
        paint: Paint,
    ) {
        val bits = ch.code - 0x2800
        val positions = arrayOf(
            0 to 0, 0 to 1, 0 to 2,
            1 to 0, 1 to 1, 1 to 2,
            0 to 3, 1 to 3,
        )
        val padX = CELL_PX * 0.24f
        val padY = CELL_PX * 0.14f
        val colStep = (CELL_PX - 2 * padX)
        val rowStep = (CELL_PX - 2 * padY) / 3f
        val radius = CELL_PX * 0.085f

        for (bit in 0 until 8) {
            if ((bits and (1 shl bit)) != 0) {
                val (c, r) = positions[bit]
                val cx = left + padX + c * colStep
                val cy = top + padY + r * rowStep
                canvas.drawCircle(cx, cy, radius, paint)
            }
        }
    }
}
