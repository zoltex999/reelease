package dev.zoltex.reelease.service

import android.accessibilityservice.AccessibilityService
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.Display
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.updateLayoutParams
import dev.zoltex.reelease.R
import dev.zoltex.reelease.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val BASE_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
private const val HIDDEN_FLAGS = BASE_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

private fun overlayParams(width: Int, height: Int) = WindowManager.LayoutParams(
    width,
    height,
    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
    HIDDEN_FLAGS,
    PixelFormat.TRANSLUCENT,
).apply {
    gravity = Gravity.TOP or Gravity.START
    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    fitInsetsTypes = 0
}

data class OverlayTexts(val streak: CharSequence, val count: CharSequence, val quote: CharSequence, val resume: CharSequence)

class BlockOverlay(service: AccessibilityService, onDismiss: () -> Unit) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val root: View = LayoutInflater.from(service).inflate(R.layout.overlay_block, null)
    private val flower: ImageView = root.findViewById(R.id.flower)
    private val streak: TextView = root.findViewById(R.id.streak)
    private val count: TextView = root.findViewById(R.id.count)
    private val quote: TextView = root.findViewById(R.id.quote)
    private val resume: TextView = root.findViewById(R.id.resume)
    private val params = overlayParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    private val sway = ObjectAnimator.ofFloat(flower, View.ROTATION, -4f, 4f).apply {
        duration = 3000
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = AccelerateDecelerateInterpolator()
    }

    private val fadeIn = DecelerateInterpolator(2f)
    private val baseMargin = (resume.layoutParams as FrameLayout.LayoutParams).bottomMargin

    var isShowing = false
        private set

    val isVisible: Boolean
        get() = root.visibility == View.VISIBLE

    init {
        root.visibility = View.INVISIBLE
        root.alpha = 0f
        resume.setOnClickListener {
            hide(animated = true)
            onDismiss()
        }
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            resume.updateLayoutParams<FrameLayout.LayoutParams> { bottomMargin = baseMargin + bottom }
            insets
        }
        windowManager.addView(root, params)
    }

    fun show(texts: OverlayTexts) {
        streak.text = texts.streak
        count.text = texts.count
        quote.text = texts.quote
        resume.text = texts.resume
        isShowing = true
        root.animate().cancel()
        root.alpha = 0f
        root.visibility = View.VISIBLE
        root.animate().alpha(1f).setDuration(120).setInterpolator(fadeIn).start()
        params.flags = BASE_FLAGS
        windowManager.updateViewLayout(root, params)
        flower.rotation = -4f
        sway.start()
    }

    fun hide(animated: Boolean) {
        if (!isShowing) return
        isShowing = false
        root.animate().cancel()
        if (animated) {
            root.animate().alpha(0f).setDuration(200).withEndAction(::release).start()
        } else {
            release()
        }
    }

    fun remove() {
        root.animate().cancel()
        sway.cancel()
        windowManager.removeView(root)
    }

    private fun release() {
        sway.cancel()
        root.visibility = View.INVISIBLE
        root.alpha = 0f
        params.flags = HIDDEN_FLAGS
        windowManager.updateViewLayout(root, params)
    }
}

@SuppressLint("ClickableViewAccessibility")
class Cover(service: AccessibilityService, withLogo: Boolean, onPull: () -> Unit = {}, onTap: () -> Unit) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val view = FrameLayout(service)
    private val logo = if (withLogo) ImageView(service).apply { setImageResource(R.drawable.flower) } else null
    private val params = overlayParams(1, 1)
    private val shown = Rect()
    private val pullPx = 48 * service.resources.displayMetrics.density
    private var color = 0
    private var downY = 0f

    var isVisible = false
        private set

    init {
        view.visibility = View.INVISIBLE
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        logo?.let { view.addView(it, FrameLayout.LayoutParams(0, 0, Gravity.CENTER)) }
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> downY = event.rawY
                MotionEvent.ACTION_UP -> if (event.rawY - downY > pullPx) onPull() else onTap()
            }
            true
        }
        windowManager.addView(view, params)
    }

    fun show(bounds: Rect, newColor: Int) {
        setColor(newColor)
        if (isVisible && bounds == shown) return
        shown.set(bounds)
        params.x = bounds.left
        params.y = bounds.top
        params.width = bounds.width()
        params.height = bounds.height()
        params.flags = BASE_FLAGS
        logo?.updateLayoutParams<FrameLayout.LayoutParams> {
            val size = (minOf(bounds.width(), bounds.height()) * 0.38f).toInt()
            width = size
            height = size
        }
        windowManager.updateViewLayout(view, params)
        view.visibility = View.VISIBLE
        isVisible = true
    }

    fun shift(dy: Int, limits: Rect) {
        if (!isVisible || dy == 0) return
        shown.offset(0, -dy)
        if (!limits.contains(shown)) {
            hide()
            return
        }
        params.y = shown.top
        windowManager.updateViewLayout(view, params)
    }

    fun setColor(newColor: Int) {
        if (newColor == color) return
        color = newColor
        view.setBackgroundColor(newColor)
    }

    fun hide() {
        if (!isVisible) return
        isVisible = false
        view.visibility = View.INVISIBLE
        params.flags = HIDDEN_FLAGS
        windowManager.updateViewLayout(view, params)
    }

    fun remove() = windowManager.removeView(view)
}

class BarColors(
    private val service: AccessibilityService,
    private val store: SettingsStore,
    private val scope: CoroutineScope,
) {
    private val cache = mutableMapOf<String, Int>()
    private val attemptedAt = mutableMapOf<String, Long>()
    private var lastShotAt = 0L

    suspend fun load() {
        cache.putAll(store.barColors())
    }

    fun key(packageName: String, night: Boolean) = "$packageName:${if (night) "dark" else "light"}"

    fun cached(key: String): Int? = cache[key]

    fun refresh(key: String, bounds: Rect, window: AccessibilityWindowInfo, force: Boolean, onColor: (Int) -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (key in cache && !force) return
        if (attemptedAt[key]?.let { now - it < RETRY_INTERVAL_MS } == true) return
        if (now - lastShotAt < SHOT_INTERVAL_MS) return
        lastShotAt = now
        attemptedAt[key] = now
        val target = Rect(bounds)
        val callback = object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                val color = sample(result) { bitmap -> pickColor(bitmap, target, window) } ?: return
                if (cache[key] != color) {
                    cache[key] = color
                    scope.launch { store.saveBarColor(key, color) }
                }
                onColor(color)
            }

            override fun onFailure(errorCode: Int) = Unit
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            service.takeScreenshotOfWindow(window.id, service.mainExecutor, callback)
        } else {
            service.takeScreenshot(Display.DEFAULT_DISPLAY, service.mainExecutor, callback)
        }
    }

    private fun pickColor(bitmap: Bitmap, bounds: Rect, window: AccessibilityWindowInfo): Int? {
        val points = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val origin = Rect().apply(window::getBoundsInScreen)
            val inner = Rect(bounds).apply { offset(-origin.left, -origin.top) }
            listOf(
                inner.left + 6 to inner.top + 6,
                inner.right - 7 to inner.top + 6,
                inner.left + 6 to inner.bottom - 7,
                inner.right - 7 to inner.bottom - 7,
            )
        } else {
            val y = bounds.centerY()
            listOf(bounds.left - 4 to y, bounds.left - 8 to y, bounds.right + 3 to y, bounds.right + 7 to y)
        }
        val pixels = points
            .filter { (x, y) -> x in 0 until bitmap.width && y in 0 until bitmap.height }
            .map { (x, y) -> bitmap.getPixel(x, y) }
        val needed = minOf(MIN_AGREEING_POINTS, pixels.size).coerceAtLeast(2)
        return pixels
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.takeIf { it.value >= needed }
            ?.key
    }

    private fun sample(result: AccessibilityService.ScreenshotResult, pick: (Bitmap) -> Int?): Int? {
        val buffer = result.hardwareBuffer
        val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
        val bitmap = hardware?.copy(Bitmap.Config.ARGB_8888, false)
        hardware?.recycle()
        buffer.close()
        if (bitmap == null) return null
        val color = pick(bitmap)
        bitmap.recycle()
        return color
    }

    private companion object {
        const val SHOT_INTERVAL_MS = 1000L
        const val RETRY_INTERVAL_MS = 5000L
        const val MIN_AGREEING_POINTS = 3
    }
}
