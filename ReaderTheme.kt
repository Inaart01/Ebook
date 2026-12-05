package com.pribadi.pdfreader.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

enum class ReaderTheme(
    val label: String, val bg: Color, val fg: Color, val pageFilter: ColorFilter?
) {
    LIGHT("Terang", Color.White, Color(0xFF1B1B1B), null),

    // kertas hangat: kanal hijau dan biru diredam
    SEPIA(
        "Sepia", Color(0xFFF1E4C8), Color(0xFF4A3A22),
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.945f, 0f, 0f, 0f, 0f,
            0f, 0.894f, 0f, 0f, 0f,
            0f, 0f, 0.784f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )))
    ),

    // invert + putar hue 180 derajat: halaman putih jadi hitam pekat,
    // warna gambar tetap mendekati aslinya; teks menjadi abu terang.
    AMOLED(
        "AMOLED", Color.Black, Color(0xFFD9D9D9),
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.488f, -1.216f, -0.122f, 0f, 217f,
            -0.362f, -0.366f, -0.122f, 0f, 217f,
            -0.362f, -1.216f, 0.728f, 0f, 217f,
            0f, 0f, 0f, 1f, 0f
        )))
    )
}

val HighlightColors = listOf(Color(0xFFFFE27A), Color(0xFFA8E6A1), Color(0xFFA9D4FF))
