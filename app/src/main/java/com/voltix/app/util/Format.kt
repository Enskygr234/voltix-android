package com.voltix.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val TR: Locale = Locale.forLanguageTag("tr-TR")

fun fmt(value: Double, decimals: Int): String = String.format(TR, "%.${decimals}f", value)

fun formatMinutes(total: Long): String {
    val h = total / 60
    val m = total % 60
    return when {
        h >= 48 -> "${h / 24}g ${h % 24}sa"
        h > 0 -> "${h}sa ${m}dk"
        else -> "${m}dk"
    }
}

fun formatTime(ms: Long, pattern: String = "HH:mm"): String =
    SimpleDateFormat(pattern, TR).format(Date(ms))
