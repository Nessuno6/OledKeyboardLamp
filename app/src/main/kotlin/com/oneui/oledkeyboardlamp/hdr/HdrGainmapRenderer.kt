package com.oneui.oledkeyboardlamp.hdr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Gainmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.oneui.oledkeyboardlamp.data.LampTransparencyMode

/**
 * Generates an Ultra HDR Gainmap Bitmap whose luminance is pushed well above SDR white (1.0f).
 *
 * When rendered in a window configured with [android.content.pm.ActivityInfo.COLOR_MODE_HDR] and
 * [android.view.WindowManager.LayoutParams.setDesiredHdrHeadroom], SurfaceFlinger boosts ONLY
 * this overlay surface's pixels into HDR headroom while leaving the rest of the screen at SDR.
 */
object HdrGainmapRenderer {

    private const val TEXTURE_WIDTH = 16
    private const val TEXTURE_HEIGHT = 64

    // Warm white (~3800K) reduces harsh blue glare and eye strain while illuminating physical keys.
    private const val WARM_R = 255
    private const val WARM_G = 236
    private const val WARM_B = 208

    fun createHdrLampBitmap(
        warmWhite: Boolean,
        desiredHeadroom: Float,
        transparencyMode: LampTransparencyMode,
        effectiveAlpha: Float = 1.0f,
    ): Bitmap {
        val r = if (warmWhite) WARM_R else 255
        val g = if (warmWhite) WARM_G else 255
        val b = if (warmWhite) WARM_B else 255

        val baseBitmap = Bitmap.createBitmap(TEXTURE_WIDTH, TEXTURE_HEIGHT, Bitmap.Config.ARGB_8888)
        baseBitmap.setHasAlpha(transparencyMode == LampTransparencyMode.CLEAR_CENTER)

        if (transparencyMode == LampTransparencyMode.CLEAR_CENTER) {
            // Keep peak HDR luminance along the top and bottom rails of the toolbar while
            // dipping the center band to low alpha so < and F1–F4 text remain crisp and readable.
            val solidColor = Color.argb(255, r, g, b)
            val centerVeilColor = Color.argb(38, r, g, b) // ~15% veil in the text zone
            val shader = LinearGradient(
                0f,
                0f,
                0f,
                TEXTURE_HEIGHT.toFloat(),
                intArrayOf(solidColor, solidColor, centerVeilColor, centerVeilColor, solidColor, solidColor),
                floatArrayOf(0.0f, 0.16f, 0.30f, 0.70f, 0.84f, 1.0f),
                Shader.TileMode.CLAMP,
            )
            val canvas = Canvas(baseBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawRect(0f, 0f, TEXTURE_WIDTH.toFloat(), TEXTURE_HEIGHT.toFloat(), paint)
        } else {
            // Uniform opaque HDR buffer; overall translucency in TRANSLUCENT mode is applied
            // cleanly by SurfaceFlinger via WindowManager.LayoutParams.alpha after Gainmap decode.
            baseBitmap.eraseColor(Color.rgb(r, g, b))
        }

        val gainmapContents = Bitmap.createBitmap(TEXTURE_WIDTH, TEXTURE_HEIGHT, Bitmap.Config.ALPHA_8)
        // Full alpha (0xFF) instructs the compositor to apply 100% of ratioMax across the strip.
        gainmapContents.eraseColor(Color.argb(255, 255, 255, 255))

        // Alpha-compensate ratioMax so semi-transparent overlays still hit peak hardware OLED headroom.
        val compensatedRatio = (desiredHeadroom / effectiveAlpha.coerceAtLeast(0.15f))
            .coerceIn(1.01f, 32.0f)
        val gainmap = Gainmap(gainmapContents).apply {
            setRatioMin(1.0f, 1.0f, 1.0f)
            setRatioMax(compensatedRatio, compensatedRatio, compensatedRatio)
            setGamma(1.0f, 1.0f, 1.0f)
            setEpsilonSdr(0.0f, 0.0f, 0.0f)
            setEpsilonHdr(0.0f, 0.0f, 0.0f)
            setMinDisplayRatioForHdrTransition(1.0f)
            setDisplayRatioForFullHdr(compensatedRatio)
        }

        baseBitmap.gainmap = gainmap
        return baseBitmap
    }
}
