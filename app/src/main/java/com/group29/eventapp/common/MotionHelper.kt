package com.group29.eventapp.common

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.children

/**
 * Hệ thống Motion, Hiệu ứng 3D & Micro-interactions thống nhất cho Smart Event Hub 2026.
 * Tuân thủ nguyên tắc: mượt 60fps, không jank, giải phóng animator theo vòng đời, tôn trọng Reduce Motion.
 */
object MotionHelper {

    // Motion Duration Guidelines
    const val DURATION_MICRO = 150L
    const val DURATION_FEEDBACK = 180L
    const val DURATION_SECTION = 260L
    const val DURATION_REVEAL = 400L
    const val DURATION_COUNT = 700L

    // Material 3 Interpolators
    val FAST_OUT_SLOW_IN = AccelerateDecelerateInterpolator()
    val DECELERATE = DecelerateInterpolator(1.5f)
    val OVERSHOOT = OvershootInterpolator(1.2f)

    fun isReduceMotion(): Boolean = SessionManager.reduceMotion.value

    /**
     * Hiệu ứng 3D Perspective Floating Tilt nhẹ (2-3.5 độ) khi chạm vào thẻ quan trọng
     * (Featured Event, Secret Mission, Time Capsule, Ticket). Tự đàn hồi về trạng thái phẳng khi nhả tay.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun apply3DTilt(view: View, maxTiltDegree: Float = 3.0f, elevationDelta: Float = 8f) {
        val originalElevation = view.elevation
        val originalTranslationZ = view.translationZ

        view.setOnTouchListener { v, event ->
            if (isReduceMotion()) {
                return@setOnTouchListener false
            }

            // Đặt cameraDistance để hiệu ứng 3D phối cảnh nhìn tự nhiên
            val density = v.resources.displayMetrics.density
            v.cameraDistance = density * 8000f

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .translationZ(elevationDelta)
                        .scaleX(0.99f)
                        .scaleY(0.99f)
                        .setDuration(DURATION_MICRO)
                        .setInterpolator(FAST_OUT_SLOW_IN)
                        .start()
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                MotionEvent.ACTION_MOVE -> {
                    val width = v.width.toFloat()
                    val height = v.height.toFloat()
                    if (width > 0 && height > 0) {
                        val touchX = event.x.coerceIn(0f, width)
                        val touchY = event.y.coerceIn(0f, height)

                        // Tính góc nghiêng theo tọa độ chạm: tâm = 0 độ
                        val percentX = (touchX - width / 2f) / (width / 2f)
                        val percentY = (touchY - height / 2f) / (height / 2f)

                        val rotX = -percentY * maxTiltDegree
                        val rotY = percentX * maxTiltDegree

                        v.rotationX = rotX
                        v.rotationY = rotY
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .rotationX(0f)
                        .rotationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationZ(originalTranslationZ)
                        .setDuration(DURATION_FEEDBACK)
                        .setInterpolator(OVERSHOOT)
                        .start()
                }
            }
            false
        }
    }

    /**
     * Phản hồi chạm tương tác (Press Feedback): scale 0.98f khi bấm, spring về 1.0f khi nhả.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun applyPressFeedback(view: View, pressedScale: Float = 0.975f) {
        view.setOnTouchListener { v, event ->
            if (isReduceMotion()) return@setOnTouchListener false

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(DURATION_MICRO)
                        .setInterpolator(FAST_OUT_SLOW_IN)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(DURATION_FEEDBACK)
                        .setInterpolator(OVERSHOOT)
                        .start()
                }
            }
            false
        }
    }

    /**
     * Đếm số tăng dần mượt (Count-up animation) cho thẻ KPI, EXP hoặc số liệu thống kê.
     */
    fun animateCountUp(
        textView: TextView,
        from: Int,
        to: Int,
        prefix: String = "",
        suffix: String = "",
        duration: Long = DURATION_COUNT
    ): ValueAnimator {
        if (isReduceMotion() || from == to) {
            textView.text = "$prefix$to$suffix"
            return ValueAnimator.ofInt(to, to)
        }

        val animator = ValueAnimator.ofInt(from, to).apply {
            this.duration = duration
            interpolator = DECELERATE
            addUpdateListener { anim ->
                val current = anim.animatedValue as Int
                textView.text = "$prefix$current$suffix"
            }
        }
        animator.start()
        return animator
    }

    /**
     * Hiệu ứng thanh tiến độ chuyển động mượt từ giá trị hiện tại đến target.
     */
    fun animateProgress(
        progressBar: ProgressBar,
        targetProgress: Int,
        duration: Long = 500L
    ): ValueAnimator {
        val start = progressBar.progress
        if (isReduceMotion() || start == targetProgress) {
            progressBar.progress = targetProgress
            return ValueAnimator.ofInt(targetProgress, targetProgress)
        }

        val animator = ValueAnimator.ofInt(start, targetProgress).apply {
            this.duration = duration
            interpolator = FAST_OUT_SLOW_IN
            addUpdateListener { anim ->
                progressBar.progress = anim.animatedValue as Int
            }
        }
        animator.start()
        return animator
    }

    /**
     * Xuất hiện lần lượt các thành phần giao diện (Staggered Fade-in) khi tải dữ liệu thành công.
     */
    fun fadeInStaggered(views: List<View>, baseDelay: Long = 45L) {
        if (isReduceMotion()) {
            views.forEach { v ->
                v.alpha = 1f
                v.translationY = 0f
            }
            return
        }

        views.forEachIndexed { index, view ->
            view.alpha = 0f
            view.translationY = 24f
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * baseDelay)
                .setDuration(DURATION_SECTION)
                .setInterpolator(DECELERATE)
                .start()
        }
    }

    /**
     * Hiệu ứng hào quang thở nhẹ (Soft Breathing Glow/Pulse) cho Mystery Card hoặc Locked Capsule.
     */
    fun startSoftGlowPulse(view: View, minAlpha: Float = 0.65f, maxAlpha: Float = 1.0f): ObjectAnimator? {
        if (isReduceMotion()) {
            view.alpha = 1f
            return null
        }

        return ObjectAnimator.ofFloat(view, "alpha", minAlpha, maxAlpha).apply {
            duration = 1100L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = FAST_OUT_SLOW_IN
            start()
        }
    }

    /**
     * Hiệu ứng Skeleton Shimmer quét alpha nhẹ trên các khối placeholder.
     */
    fun startSkeletonShimmer(rootView: ViewGroup): ValueAnimator? {
        if (isReduceMotion()) return null

        val skeletonViews = mutableListOf<View>()
        fun collectViews(group: ViewGroup) {
            for (child in group.children) {
                if (child is ViewGroup) {
                    collectViews(child)
                } else if (child.tag == "skeleton") {
                    skeletonViews.add(child)
                }
            }
        }
        collectViews(rootView)

        if (skeletonViews.isEmpty()) return null

        return ValueAnimator.ofFloat(0.4f, 0.9f).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = FAST_OUT_SLOW_IN
            addUpdateListener { anim ->
                val alphaVal = anim.animatedValue as Float
                skeletonViews.forEach { it.alpha = alphaVal }
            }
            start()
        }
    }

    /**
     * Hiệu ứng pop phóng to nhẹ rồi thu về khi nhận thưởng (XP/Badge Reward).
     */
    fun popCelebration(view: View) {
        if (isReduceMotion()) return

        view.scaleX = 0.7f
        view.scaleY = 0.7f
        view.alpha = 0f
        view.animate()
            .scaleX(1.12f)
            .scaleY(1.12f)
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(FAST_OUT_SLOW_IN)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(160L)
                    .setInterpolator(OVERSHOOT)
                    .start()
            }
            .start()
    }
}
