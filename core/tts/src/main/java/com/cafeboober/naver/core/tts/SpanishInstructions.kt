package com.cafeboober.naver.core.tts

/** Formato de distancias "a la mexicana": metros redondeados, kilómetros con un decimal. */
object SpanishDistance {
    fun spoken(m: Double): String = when {
        m >= 1500 -> {
            val km = Math.round(m / 100.0) / 10.0
            if (km % 1.0 == 0.0) "${km.toInt()} kilómetros" else "${km.toString()} kilómetros"
        }
        m >= 950 -> "1 kilómetro"
        m >= 100 -> "${(Math.round(m / 50.0) * 50)} metros"
        else -> "${(Math.round(m / 10.0) * 10).coerceAtLeast(10)} metros"
    }

    fun short(m: Double): String = when {
        m >= 10_000 -> "${(m / 1000).toInt()} km"
        m >= 1000 -> "%.1f km".format(m / 1000)
        m >= 100 -> "${(Math.round(m / 10.0) * 10)} m"
        else -> "${(Math.round(m / 5.0) * 5)} m"
    }
}
