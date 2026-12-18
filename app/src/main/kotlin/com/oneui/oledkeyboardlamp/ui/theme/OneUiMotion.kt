package com.oneui.oledkeyboardlamp.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

object OneUiEasing {
    val Default: Easing = CubicBezierEasing(0.22f, 0.25f, 0f, 1f)
    val Push: Easing = CubicBezierEasing(0.22f, 0.5f, 0f, 1f)
    val Exit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
}

object OneUiDuration {
    const val RecoilPress = 100
    const val RecoilRelease = 350
    const val Switch = 250
    const val Default = 220
}
