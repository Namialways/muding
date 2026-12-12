package com.muding.android.feature.pin.runtime

import android.graphics.Bitmap

data class PinOverlaySnapshot(
    val id: String,
    val title: String,
    val bitmap: Bitmap,
    val visible: Boolean,
    val opacity: Float = PinOverlayRuntimeState.MAX_OPACITY,
    val locked: Boolean = false
)
