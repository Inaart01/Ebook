package com.pribadi.pdfreader.util

import android.graphics.Bitmap

object CropUtil {
    /** Cari kotak isi halaman pada versi kecil, lalu potong bitmap asli. */
    fun autoCrop(src: Bitmap, threshold: Int = 245, padPct: Float = 0.02f): Bitmap {
        val w = 200
        val h = (w.toFloat() / src.width * src.height).toInt().coerceAtLeast(1)
        val s = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h).also { s.getPixels(it, 0, w, 0, 0, w, h) }
        var l = w; var t = h; var r = -1; var b = -1
        for (y in 0 until h) for (x in 0 until w) {
            val c = px[y * w + x]
            val lum = (((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)) / 3
            if (lum < threshold) {
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > b) b = y
            }
        }
        if (r < 0) return src // halaman kosong
        val sx = src.width.toFloat() / w
        val sy = src.height.toFloat() / h
        val padX = (src.width * padPct).toInt()
        val padY = (src.height * padPct).toInt()
        val left = ((l * sx).toInt() - padX).coerceAtLeast(0)
        val top = ((t * sy).toInt() - padY).coerceAtLeast(0)
        val right = (((r + 1) * sx).toInt() + padX).coerceAtMost(src.width)
        val bottom = (((b + 1) * sy).toInt() + padY).coerceAtMost(src.height)
        if (right - left < 10 || bottom - top < 10) return src
        return Bitmap.createBitmap(src, left, top, right - left, bottom - top)
    }
}
