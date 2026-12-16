package com.tvhome.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable

/** Finds the most vivid main color in an app's logo tile. Runs off the main thread. */
object ColorExtractor {
    fun dominant(source: Drawable): Int? {
        val d = source.constantState?.newDrawable()?.mutate() ?: return null
        val w = 64
        val h = 36
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        d.setBounds(0, 0, w, h)
        d.draw(canvas)
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        bmp.recycle()

        val bins = 18
        val weight = FloatArray(bins)
        val r = FloatArray(bins)
        val g = FloatArray(bins)
        val b = FloatArray(bins)
        val hsv = FloatArray(3)
        for (p in px) {
            if (Color.alpha(p) < 128) continue
            Color.colorToHSV(p, hsv)
            val s = hsv[1]
            val v = hsv[2]
            if (s < 0.25f || v < 0.2f) continue
            val bin = ((hsv[0] / 360f) * bins).toInt().coerceIn(0, bins - 1)
            val wt = s * v
            weight[bin] += wt
            r[bin] += Color.red(p) * wt
            g[bin] += Color.green(p) * wt
            b[bin] += Color.blue(p) * wt
        }
        var best = -1
        var bestWeight = 0f
        for (i in 0 until bins) {
            if (weight[i] > bestWeight) {
                bestWeight = weight[i]
                best = i
            }
        }
        if (best < 0 || bestWeight < 2f) return null
        return Color.rgb(
            (r[best] / bestWeight).toInt().coerceIn(0, 255),
            (g[best] / bestWeight).toInt().coerceIn(0, 255),
            (b[best] / bestWeight).toInt().coerceIn(0, 255)
        )
    }
}
