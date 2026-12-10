package com.luna.autoedit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

object TacticalOverlayFactory {
    fun createBadgeOverlay(title: String, clipIndex: Int): Bitmap {
        val w = 1280; val h = 720
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 15, 23, 42) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f
            color = if (clipIndex % 2 == 0) Color.parseColor("#38BDF8") else Color.parseColor("#A855F7")
        }
        val box = RectF(44f, 40f, 440f, 118f)
        c.drawRoundRect(box, 20f, 20f, pillPaint)
        c.drawRoundRect(box, 20f, 20f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 34f; typeface = Typeface.DEFAULT_BOLD
        }
        c.drawText(title.take(18), 72f, 91f, textPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.parseColor("#38BDF8")
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.WHITE
            pathEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
        }
        val cx1 = if (clipIndex % 2 == 0) 470f else 820f
        val cy1 = 340f
        val cx2 = if (clipIndex % 2 == 0) 780f else 480f
        val cy2 = 420f
        c.drawLine(cx1, cy1, cx2, cy2, dashPaint)
        c.drawCircle(cx1, cy1, 46f, ringPaint)
        ringPaint.color = Color.parseColor("#F43F5E")
        c.drawCircle(cx2, cy2, 46f, ringPaint)
        return bmp
    }
}
