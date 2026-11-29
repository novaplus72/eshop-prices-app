package com.example.webview

import android.animation.ValueAnimator
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.webkit.WebView
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native FrameLayout container hosting the eShop [WebView] with smooth, finger-locked
 * auto-hiding header mechanics (wide-screen mode).
 *
 * Why this eliminates stutter and slow-scroll feedback loops:
 * - This container stays at a fixed position (`y = 0`), while the child [WebView] keeps a constant
 *   `MATCH_PARENT` size (zero Chromium CSS/layout reflows) and shifts only via `translationY`.
 * - Touch deltas are measured in the stationary container's coordinate space (`ev.getY()`), so
 *   moving `webView.translationY` 1:1 with the finger keeps the WebView's local touch Y constant
 *   during header collapse/expansion — eliminating the sign-reversal feedback loop that causes
 *   slow scrolling to bounce or get stuck.
 * - Once the header finishes collapsing or expanding, the very same finger gesture continues
 *   scrolling the WebView seamlessly with zero pause, zero `ACTION_CANCEL` interruption, and
 *   full fling momentum.
 */
class EShopCollapsibleWebViewContainer(context: Context) : FrameLayout(context) {

    private enum class DragAxis { NONE, VERTICAL, HORIZONTAL }

    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val minFlingVelocity: Float =
        ViewConfiguration.get(context).scaledMinimumFlingVelocity.toFloat()
    private val maxFlingVelocity: Float =
        ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()

    private var attachedWebView: WebView? = null
    private var headerHeightPx: Float = 0f
    private var collapseOffsetPx: Float = 0f
    private var isHeaderLockedVisible: Boolean = false
    private var onCollapseOffsetChanged: ((Float) -> Unit)? = null
    private var snapAnimator: ValueAnimator? = null

    private var velocityTracker: VelocityTracker? = null
    private var isFingerDown: Boolean = false
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var lastY: Float = 0f
    private var lastDragDy: Float = 0f
    private var dragAxis: DragAxis = DragAxis.NONE
    private var headerMovedDuringGesture: Boolean = false
    private var webViewDownLocalY: Float = 0f
    private var webViewMovedPastSlop: Boolean = false

    fun attachWebView(webView: WebView) {
        if (attachedWebView === webView && webView.parent === this) {
            applyCollapseOffset(collapseOffsetPx)
            return
        }
        removeAllViews()
        (webView.parent as? ViewGroup)?.removeView(webView)
        addView(
            webView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        attachedWebView = webView
        applyCollapseOffset(collapseOffsetPx)
    }

    fun setOnCollapseOffsetChangedListener(listener: (Float) -> Unit) {
        onCollapseOffsetChanged = listener
        listener(collapseOffsetPx)
    }

    fun updateHeaderHeight(heightPx: Int) {
        if (heightPx <= 0) return
        val newHeight = heightPx.toFloat()
        if (abs(newHeight - headerHeightPx) < 0.5f) return

        val wasFullyHidden = headerHeightPx > 0f && collapseOffsetPx >= headerHeightPx - 2f
        headerHeightPx = newHeight
        val targetOffset = when {
            isHeaderLockedVisible -> 0f
            wasFullyHidden -> newHeight
            else -> collapseOffsetPx.coerceIn(0f, newHeight)
        }
        applyCollapseOffset(targetOffset)
    }

    fun setHeaderLockedVisible(locked: Boolean) {
        if (isHeaderLockedVisible == locked) return
        isHeaderLockedVisible = locked
        if (locked && collapseOffsetPx > 0f) {
            animateTo(0f)
        }
    }

    fun revealHeaderAnimated() {
        animateTo(0f)
    }

    /**
     * Called when the hosted WebView scrolls (for example, coasting to the top during an upward fling).
     * Never fires while a finger is down so it can never fight an active drag gesture.
     */
    fun onWebViewScrollChanged(scrollY: Int, oldScrollY: Int) {
        if (!isFingerDown &&
            scrollY <= 8 &&
            oldScrollY > scrollY &&
            collapseOffsetPx > 0f &&
            snapAnimator?.isRunning != true
        ) {
            animateTo(0f)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val webView = attachedWebView
        if (webView == null || webView.visibility != View.VISIBLE || headerHeightPx <= 0f) {
            return super.dispatchTouchEvent(ev)
        }

        // Let multi-touch gestures (e.g., pinch-to-zoom) pass directly to WebView untouched.
        if (ev.pointerCount > 1) {
            isFingerDown = false
            dragAxis = DragAxis.NONE
            recycleVelocityTracker()
            return super.dispatchTouchEvent(ev)
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                snapAnimator?.cancel()
                isFingerDown = true
                activePointerId = ev.getPointerId(0)
                downX = ev.getX(0)
                downY = ev.getY(0)
                lastY = downY
                lastDragDy = 0f
                dragAxis = DragAxis.NONE
                headerMovedDuringGesture = false
                webViewMovedPastSlop = false
                webViewDownLocalY = downY - webView.translationY

                recycleVelocityTracker()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
                return super.dispatchTouchEvent(ev)
            }

            MotionEvent.ACTION_MOVE -> {
                if (isHeaderLockedVisible) {
                    return super.dispatchTouchEvent(ev)
                }
                val pointerIndex = ev.findPointerIndex(activePointerId)
                if (pointerIndex < 0) {
                    return super.dispatchTouchEvent(ev)
                }
                velocityTracker?.addMovement(ev)

                val currentX = ev.getX(pointerIndex)
                val currentY = ev.getY(pointerIndex)
                val totalDx = currentX - downX
                val totalDy = currentY - downY
                val dy = currentY - lastY
                lastY = currentY

                if (dragAxis == DragAxis.NONE) {
                    val absTotalDy = abs(totalDy)
                    val absTotalDx = abs(totalDx)
                    if (absTotalDy > touchSlop && absTotalDy > absTotalDx * 1.15f) {
                        dragAxis = DragAxis.VERTICAL
                    } else if (absTotalDx > touchSlop) {
                        dragAxis = DragAxis.HORIZONTAL
                    }
                }

                if (dragAxis == DragAxis.VERTICAL && dy != 0f) {
                    lastDragDy = dy
                    val canScrollDown = webView.canScrollVertically(1) || webView.scrollY > 0
                    if (dy < 0f && collapseOffsetPx < headerHeightPx && canScrollDown) {
                        // Finger dragging UP (scrolling page down) -> collapse header 1:1 with finger.
                        val consumed = min(-dy, headerHeightPx - collapseOffsetPx)
                        if (consumed > 0f) {
                            applyCollapseOffset(collapseOffsetPx + consumed)
                            headerMovedDuringGesture = true
                        }
                    } else if (dy > 0f && collapseOffsetPx > 0f) {
                        // Finger dragging DOWN (scrolling page up) -> reveal header 1:1 with finger.
                        val consumed = min(dy, collapseOffsetPx)
                        if (consumed > 0f) {
                            applyCollapseOffset(collapseOffsetPx - consumed)
                            headerMovedDuringGesture = true
                        }
                    }
                }

                val localY = currentY - webView.translationY
                if (abs(localY - webViewDownLocalY) > touchSlop) {
                    webViewMovedPastSlop = true
                }
                return super.dispatchTouchEvent(ev)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val isUp = ev.actionMasked == MotionEvent.ACTION_UP
                isFingerDown = false
                activePointerId = MotionEvent.INVALID_POINTER_ID

                val velocityY = if (isUp) {
                    velocityTracker?.let { vt ->
                        vt.addMovement(ev)
                        vt.computeCurrentVelocity(1000, maxFlingVelocity)
                        vt.yVelocity
                    } ?: 0f
                } else {
                    0f
                }
                recycleVelocityTracker()

                if (collapseOffsetPx > 0f && collapseOffsetPx < headerHeightPx) {
                    val canScrollDown = webView.canScrollVertically(1) || webView.scrollY > 0
                    val shouldHide = !isHeaderLockedVisible && canScrollDown && when {
                        velocityY < -minFlingVelocity -> true
                        velocityY > minFlingVelocity -> false
                        lastDragDy < -1.5f -> collapseOffsetPx > headerHeightPx * 0.22f
                        lastDragDy > 1.5f -> collapseOffsetPx > headerHeightPx * 0.78f
                        else -> collapseOffsetPx > headerHeightPx * 0.5f
                    }
                    animateTo(if (shouldHide) headerHeightPx else 0f)
                }

                // If the gesture only slid the header without scrolling the WebView past touchSlop,
                // cancel the pending press in WebView so dragging the bar never triggers an accidental
                // link click, and forward any fling velocity cleanly to WebView.
                if (isUp && headerMovedDuringGesture && !webViewMovedPastSlop) {
                    val cancelEvent = MotionEvent.obtain(ev).apply {
                        action = MotionEvent.ACTION_CANCEL
                    }
                    super.dispatchTouchEvent(cancelEvent)
                    cancelEvent.recycle()

                    if (abs(velocityY) > minFlingVelocity) {
                        webView.flingScroll(0, (-velocityY).roundToInt())
                    }
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
        }

        return super.dispatchTouchEvent(ev)
    }

    override fun onDetachedFromWindow() {
        snapAnimator?.cancel()
        recycleVelocityTracker()
        super.onDetachedFromWindow()
    }

    private fun animateTo(targetPx: Float) {
        val clampedTarget = if (isHeaderLockedVisible || headerHeightPx <= 0f) {
            0f
        } else {
            targetPx.coerceIn(0f, headerHeightPx)
        }
        snapAnimator?.cancel()
        if (abs(clampedTarget - collapseOffsetPx) < 0.5f) {
            applyCollapseOffset(clampedTarget)
            return
        }
        val fraction = (abs(clampedTarget - collapseOffsetPx) / headerHeightPx.coerceAtLeast(1f))
            .coerceIn(0.25f, 1f)
        snapAnimator = ValueAnimator.ofFloat(collapseOffsetPx, clampedTarget).apply {
            duration = (190L * fraction).toLong().coerceIn(90L, 210L)
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { animator ->
                applyCollapseOffset(animator.animatedValue as Float)
            }
            start()
        }
    }

    private fun applyCollapseOffset(offsetPx: Float) {
        val clamped = if (isHeaderLockedVisible || headerHeightPx <= 0f) {
            0f
        } else {
            offsetPx.coerceIn(0f, headerHeightPx)
        }
        collapseOffsetPx = clamped
        attachedWebView?.translationY = (headerHeightPx - clamped).coerceAtLeast(0f)
        onCollapseOffsetChanged?.invoke(clamped)
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }
}
