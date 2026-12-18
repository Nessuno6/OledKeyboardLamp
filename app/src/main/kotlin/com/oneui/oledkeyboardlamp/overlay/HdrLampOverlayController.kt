package com.oneui.oledkeyboardlamp.overlay

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import com.oneui.oledkeyboardlamp.data.LampSettings
import com.oneui.oledkeyboardlamp.data.LampTransparencyMode
import com.oneui.oledkeyboardlamp.hdr.HdrGainmapRenderer

/**
 * Manages the touch-passthrough Super HDR overlay window anchored over the One UI physical
 * keyboard suggestion toolbar at the bottom of the screen.
 *
 * Uses a full-screen transparent HDR window (`MATCH_PARENT x MATCH_PARENT`) so the HDR surface
 * satisfies Samsung One UI's `minimumHdrPercentOfScreen` (50%) threshold in
 * `HighBrightnessModeController` to unlock full Super HDR OLED headroom, while rendering ONLY
 * the bottom toolbar strip (leaving the rest of the screen 100% transparent and dim).
 */
class HdrLampOverlayController(
    private val serviceContext: Context,
) {
    private val windowManager: WindowManager =
        serviceContext.getSystemService(WindowManager::class.java)

    private var rootContainer: FrameLayout? = null
    private var stripView: ImageView? = null
    private var currentBitmap: Bitmap? = null
    private var lastWarmWhite: Boolean? = null
    private var lastHeadroom: Float = -1f
    private var lastAlpha: Float = -1f
    private var lastTransparencyMode: LampTransparencyMode? = null
    private var isAttached: Boolean = false

    data class DisplayHdrCapabilities(
        val isHdrSupported: Boolean,
        val maxHdrHeadroom: Float,
    )

    fun queryDisplayHdrCapabilities(): DisplayHdrCapabilities {
        val display: Display? = runCatching { serviceContext.display }.getOrNull()
        val isHdr = display?.isHdr ?: true
        val rawMax = display?.highestHdrSdrRatio ?: 5.0f
        // Allow pushing up to 16.0x headroom so SurfaceFlinger grants every nit available at low SDR brightness.
        val maxHeadroom = rawMax.coerceAtLeast(16.0f).coerceAtMost(24.0f)
        return DisplayHdrCapabilities(isHdrSupported = isHdr, maxHdrHeadroom = maxHeadroom)
    }

    /**
     * Shows or updates the HDR lamp strip. Returns the applied HDR headroom.
     */
    fun showOrUpdate(
        settings: LampSettings,
        imeBoundsPx: Rect?,
        maxDisplayHeadroom: Float,
        adaptiveIntensity: Float = 1.0f,
    ): Float {
        val intensity = adaptiveIntensity.coerceIn(0.0f, 1.0f)
        val peakHeadroom = settings.hdrHeadroom.coerceIn(1.0f, maxDisplayHeadroom.coerceAtLeast(16.0f))
        val effectiveHeadroom = 1.0f + (peakHeadroom - 1.0f) * intensity
        val baseAlpha = when (settings.transparencyMode) {
            LampTransparencyMode.SOLID -> 1.0f
            LampTransparencyMode.TRANSLUCENT,
            LampTransparencyMode.CLEAR_CENTER,
            -> settings.opacity.coerceIn(0.10f, 1.0f)
        }
        val effectiveAlpha = (baseAlpha * intensity).coerceIn(0.04f, 1.0f)

        val container = rootContainer ?: createOverlayHierarchy().also { rootContainer = it }
        val strip = stripView ?: return 1.0f

        updateStripLayoutParams(strip, settings, imeBoundsPx)
        strip.alpha = effectiveAlpha

        // Regenerate Ultra HDR Gainmap bitmap only when optics change meaningfully.
        if (lastWarmWhite != settings.warmWhite ||
            kotlin.math.abs(lastHeadroom - effectiveHeadroom) > 0.15f ||
            kotlin.math.abs(lastAlpha - effectiveAlpha) > 0.04f ||
            lastTransparencyMode != settings.transparencyMode
        ) {
            val newBitmap = HdrGainmapRenderer.createHdrLampBitmap(
                warmWhite = settings.warmWhite,
                desiredHeadroom = effectiveHeadroom,
                transparencyMode = settings.transparencyMode,
                effectiveAlpha = effectiveAlpha,
            )
            strip.setImageBitmap(newBitmap)
            currentBitmap?.recycle()
            currentBitmap = newBitmap
            lastWarmWhite = settings.warmWhite
            lastHeadroom = effectiveHeadroom
            lastAlpha = effectiveAlpha
            lastTransparencyMode = settings.transparencyMode
        }

        val windowParams = buildWindowLayoutParams(settings, effectiveHeadroom)

        if (!isAttached) {
            runCatching {
                windowManager.addView(container, windowParams)
                isAttached = true
            }
        } else {
            runCatching {
                windowManager.updateViewLayout(container, windowParams)
            }
        }

        return effectiveHeadroom
    }

    fun hide() {
        val container = rootContainer ?: return
        if (isAttached) {
            runCatching { windowManager.removeViewImmediate(container) }
            isAttached = false
        }
    }

    fun release() {
        hide()
        stripView?.setImageDrawable(null)
        stripView = null
        rootContainer = null
        currentBitmap?.recycle()
        currentBitmap = null
        lastWarmWhite = null
        lastHeadroom = -1f
        lastAlpha = -1f
        lastTransparencyMode = null
    }

    private fun createOverlayHierarchy(): FrameLayout {
        val strip = ImageView(serviceContext).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            // Hardware rendering is required for Gainmap Ultra HDR composition in SurfaceFlinger.
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        stripView = strip

        return FrameLayout(serviceContext).apply {
            setBackgroundColor(Color.TRANSPARENT)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(strip)
        }
    }

    private fun updateStripLayoutParams(
        strip: ImageView,
        settings: LampSettings,
        imeBoundsPx: Rect?,
    ) {
        val screenBounds = windowManager.currentWindowMetrics.bounds
        val screenHeight = screenBounds.height()

        val configuredHeightPx = dpToPx(settings.barHeightDp)
        val configuredBottomMarginPx = dpToPx(settings.bottomMarginDp)

        val useImeBounds = !settings.showTestBar &&
            settings.useDynamicImeBounds &&
            imeBoundsPx != null &&
            imeBoundsPx.height() in dpToPx(24f)..dpToPx(132f) &&
            imeBoundsPx.width() > screenBounds.width() / 2

        val stripWidth: Int
        val stripHeight: Int
        val bottomOffsetY: Int
        val startOffsetX: Int

        if (useImeBounds && imeBoundsPx != null) {
            stripWidth = imeBoundsPx.width()
            stripHeight = imeBoundsPx.height()
            startOffsetX = imeBoundsPx.left.coerceAtLeast(0)
            bottomOffsetY = (screenHeight - imeBoundsPx.bottom).coerceAtLeast(0)
        } else {
            stripWidth = FrameLayout.LayoutParams.MATCH_PARENT
            stripHeight = configuredHeightPx
            startOffsetX = 0
            bottomOffsetY = configuredBottomMarginPx
        }

        val lp = (strip.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(stripWidth, stripHeight)
        lp.width = stripWidth
        lp.height = stripHeight
        lp.gravity = Gravity.BOTTOM or Gravity.START
        lp.leftMargin = startOffsetX
        lp.bottomMargin = bottomOffsetY
        strip.layoutParams = lp
    }

    private fun buildWindowLayoutParams(
        settings: LampSettings,
        desiredHeadroom: Float,
    ): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.RGBA_F16,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            title = "OledKeyboardLampHdrStrip"
            colorMode = ActivityInfo.COLOR_MODE_HDR
            // Keep window alpha at 1.0f so SurfaceFlinger registers full HDR layer coverage
            // (100% >= 50% minimumHdrPercentOfScreen for Samsung Super HDR boost);
            // translucency is applied cleanly to the child strip view only.
            alpha = 1.0f

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                desiredHdrHeadroom = desiredHeadroom
            }

            // Never override global screen brightness unless the user explicitly enables the fallback.
            screenBrightness = if (settings.allowScreenBrightnessFallback) {
                1.0f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            serviceContext.resources.displayMetrics,
        ).toInt().coerceAtLeast(1)
    }
}
