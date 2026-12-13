package com.cafeboober.naver.core.media

import android.graphics.Bitmap

data class MediaState(
    val appPackage: String,
    val appLabel: String,
    val title: String?,
    val artist: String?,
    val art: Bitmap?,          // ya reducida a ≤ 160 px para no gastar RAM
    val isPlaying: Boolean,
    val volume: Int,
    val maxVolume: Int,
)
