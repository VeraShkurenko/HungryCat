package com.example.hungrycat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.min
import kotlin.math.sin

/** Кіт, намальований на Canvas: хитає хвостом, кліпає, відкриває рота, коли нявчить. */
class CatView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var cat = Cat.MURZYK
    var mood = Mood.HUNGRY

    private var meowUntil = 0L
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    fun meow() {
        meowUntil = SystemClock.uptimeMillis() + 900
    }

    override fun onDraw(canvas: Canvas) {
        val time = SystemClock.uptimeMillis()
        val scale = min(width, height) / 200f
        canvas.save()
        canvas.translate((width - 200 * scale) / 2, (height - 200 * scale) / 2)
        canvas.scale(scale, scale)
        drawCat(canvas, time)
        canvas.restore()
        if (mood != Mood.DEAD) postInvalidateOnAnimation()
    }

    private fun drawCat(c: Canvas, time: Long) {
        val fur = if (cat == Cat.MURZYK) 0xFFF59A4A.toInt() else 0xFF8D99AE.toInt()
        val dark = if (cat == Cat.MURZYK) 0xFFD9752B.toInt() else 0xFF5F6B80.toInt()
        val light = if (cat == Cat.MURZYK) 0xFFFFE3C4.toInt() else 0xFFE4E9F1.toInt()

        // Хвіст: голодний кіт хитає ним нервово
        val sway = if (mood == Mood.DEAD) 0f else sin(time / if (mood == Mood.HUNGRY) 160.0 else 500.0).toFloat() * 12
        path.reset()
        path.moveTo(140f, 178f)
        path.cubicTo(195f, 185f, 185f + sway, 130f, 172f + sway, 108f)
        stroke(c, dark, 14f)

        oval(c, 100f, 158f, 46f, 38f, fur)
        oval(c, 100f, 166f, 26f, 28f, light)
        oval(c, 80f, 192f, 15f, 8f, light)
        oval(c, 120f, 192f, 15f, 8f, light)

        for (side in intArrayOf(-1, 1)) {
            triangle(c, 100f + side * 56, 72f, 100f + side * 52, 14f, 100f + side * 16, 46f, fur)
            triangle(c, 100f + side * 49, 60f, 100f + side * 47, 29f, 100f + side * 27, 47f, 0xFFF7A8B8.toInt())
        }
        oval(c, 100f, 86f, 60f, 50f, fur)
        for (x in intArrayOf(-14, 0, 14)) {
            path.reset()
            path.moveTo(100f + x, 40f)
            path.lineTo(100f + x * 0.8f, if (x == 0) 60f else 54f)
            stroke(c, dark, 5f)
        }
        oval(c, 100f, 108f, 27f, 20f, light)

        drawEyes(c, time)
        triangle(c, 93f, 95f, 107f, 95f, 100f, 103f, 0xFFE26D7F.toInt())
        drawMouth(c, time)

        for (side in intArrayOf(-1, 1)) for (i in -1..1) {
            path.reset()
            path.moveTo(100f + side * 32, 104f + i * 5)
            path.lineTo(100f + side * 72, 102f + i * 11)
            stroke(c, 0x99FFFFFF.toInt(), 2.5f)
        }
        if (mood == Mood.VEGAN) drawLeaf(c)
    }

    private fun drawEyes(c: Canvas, time: Long) {
        for (side in intArrayOf(-1, 1)) {
            val x = 100f + side * 25
            path.reset()
            when {
                mood == Mood.DEAD -> {
                    path.moveTo(x - 8, 72f); path.lineTo(x + 8, 88f)
                    path.moveTo(x + 8, 72f); path.lineTo(x - 8, 88f)
                    stroke(c, INK, 4.5f)
                }
                mood == Mood.HAPPY -> {
                    path.moveTo(x - 11, 84f); path.quadTo(x, 68f, x + 11, 84f)
                    stroke(c, INK, 4.5f)
                    oval(c, x + side * 12, 98f, 8f, 5f, 0x66F2607A)
                }
                time % 3200 < 130 -> {
                    path.moveTo(x - 11, 80f); path.lineTo(x + 11, 80f)
                    stroke(c, INK, 4f)
                }
                else -> {
                    oval(c, x, 80f, 14f, 15f, Color.WHITE)
                    oval(c, x, 82f, 10f, 12f, INK)
                    oval(c, x + 4, 76f, 4f, 4f, Color.WHITE)
                    oval(c, x - 4, 87f, 2.2f, 2.2f, Color.WHITE)
                    if (mood == Mood.VEGAN) { // ображений погляд: брови насуплені
                        path.moveTo(x - side * 14, 70f); path.lineTo(x + side * 14, 60f)
                        stroke(c, INK, 5f)
                    }
                }
            }
        }
    }

    private fun drawMouth(c: Canvas, time: Long) {
        path.reset()
        if (time < meowUntil && mood == Mood.HUNGRY) {
            oval(c, 100f, 116f, 10f, 11f, 0xFF7A2233.toInt())
            oval(c, 100f, 121f, 6f, 5f, 0xFFF28CA0.toInt())
            return
        }
        if (mood == Mood.VEGAN) {
            path.moveTo(88f, 116f); path.quadTo(100f, 107f, 112f, 116f)
        } else {
            path.moveTo(87f, 107f); path.quadTo(94f, 117f, 100f, 107f); path.quadTo(106f, 117f, 113f, 107f)
        }
        stroke(c, INK, 3.5f)
    }

    private fun drawLeaf(c: Canvas) {
        path.reset()
        path.moveTo(108f, 114f)
        path.quadTo(124f, 98f, 146f, 112f)
        path.quadTo(126f, 130f, 108f, 114f)
        fill.color = 0xFF4CAF50.toInt()
        c.drawPath(path, fill)
        path.reset()
        path.moveTo(108f, 114f); path.lineTo(138f, 113f)
        stroke(c, 0xFF2E7D32.toInt(), 2f)
    }

    private fun oval(c: Canvas, x: Float, y: Float, rx: Float, ry: Float, color: Int) {
        fill.color = color
        c.drawOval(x - rx, y - ry, x + rx, y + ry, fill)
    }

    private fun triangle(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Int) {
        path.reset()
        path.moveTo(x1, y1); path.lineTo(x2, y2); path.lineTo(x3, y3); path.close()
        fill.color = color
        c.drawPath(path, fill)
        stroke(c, color, 5f) // заокруглює кути
    }

    private fun stroke(c: Canvas, color: Int, width: Float) {
        line.color = color
        line.strokeWidth = width
        c.drawPath(path, line)
    }

    private companion object {
        const val INK = 0xFF2B2233.toInt()
    }
}
