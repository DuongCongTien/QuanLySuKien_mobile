package com.group29.eventapp.common

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.children
import androidx.core.widget.NestedScrollView
import androidx.navigation.NavOptions
import com.group29.eventapp.R
import kotlin.math.sin

/**
 * Unified 60fps Motion, Haptics, 3D Tilt, Parallax, Shimmer & Celebration system for Smart Event Hub.
 * Lifecycle-safe (auto-cancels infinite animators on detach) and respects Reduce Motion.
 */
object MotionHelper {

    const val DURATION_MICRO = 140L
    const val DURATION_FEEDBACK = 180L
    const val DURATION_SECTION = 260L
    const val DURATION_REVEAL = 400L
    const val DURATION_COUNT = 700L

    val FAST_OUT_SLOW_IN = AccelerateDecelerateInterpolator()
    val DECELERATE = DecelerateInterpolator(1.5f)
    val OVERSHOOT = OvershootInterpolator(1.2f)

    fun isReduceMotion(): Boolean = SessionManager.reduceMotion.value

    fun performLightHaptic(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun performConfirmHaptic(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    fun performRejectHaptic(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    /**
     * Smooth Material horizontal slide NavOptions that honor the Reduce Motion setting.
     */
    fun slideNavOptions(): NavOptions {
        val builder = NavOptions.Builder()
        if (!isReduceMotion()) {
            builder
                .setEnterAnim(R.anim.slide_in_right)
                .setExitAnim(R.anim.slide_out_left)
                .setPopEnterAnim(R.anim.slide_in_left)
                .setPopExitAnim(R.anim.slide_out_right)
        }
        return builder.build()
    }

    private fun autoCancelOnDetach(view: View, animator: ValueAnimator) {
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                animator.cancel()
                v.removeOnAttachStateChangeListener(this)
            }
        })
    }

    /**
     * 3D Perspective Floating Tilt (2–3.5 degrees) on touch for hero/featured/ticket cards.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun apply3DTilt(view: View, maxTiltDegree: Float = 3.0f, elevationDelta: Float = 8f) {
        val originalTranslationZ = view.translationZ

        view.setOnTouchListener { v, event ->
            if (isReduceMotion()) return@setOnTouchListener false

            val density = v.resources.displayMetrics.density
            v.cameraDistance = density * 8000f

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    performLightHaptic(v)
                    v.animate().cancel()
                    v.animate()
                        .translationZ(elevationDelta)
                        .scaleX(0.985f)
                        .scaleY(0.985f)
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
                        val percentX = (touchX - width / 2f) / (width / 2f)
                        val percentY = (touchY - height / 2f) / (height / 2f)
                        v.rotationX = -percentY * maxTiltDegree
                        v.rotationY = percentX * maxTiltDegree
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
     * Tactile press feedback with spring rebound + subtle haptic click.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun applyPressFeedback(view: View, pressedScale: Float = 0.965f, withHaptic: Boolean = true) {
        view.setOnTouchListener { v, event ->
            if (isReduceMotion()) return@setOnTouchListener false

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (withHaptic) performLightHaptic(v)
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
     * Crisp horizontal shake + reject haptic feedback for form/input validation errors.
     */
    fun shakeError(view: View) {
        performRejectHaptic(view)
        if (isReduceMotion()) return
        val density = view.resources.displayMetrics.density
        val d = 8f * density
        ObjectAnimator.ofFloat(view, "translationX", 0f, -d, d, -d * 0.7f, d * 0.7f, -d * 0.35f, d * 0.35f, 0f).apply {
            duration = 380L
            interpolator = FAST_OUT_SLOW_IN
            start()
        }
    }

    /**
     * Gentle infinite vertical floating motion for onboarding art / hero emblems.
     */
    fun startGentleFloat(view: View, amplitudeDp: Float = 6f, durationMs: Long = 2000L): ObjectAnimator? {
        if (isReduceMotion()) {
            view.translationY = 0f
            return null
        }
        val ampPx = amplitudeDp * view.resources.displayMetrics.density
        val anim = ObjectAnimator.ofFloat(view, "translationY", -ampPx, ampPx).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = FAST_OUT_SLOW_IN
            start()
        }
        autoCancelOnDetach(view, anim)
        return anim
    }

    /**
     * Smooth neon laser beam sweep inside a QR scanner frame.
     */
    fun startLaserSweep(laserView: View, frameView: View, durationMs: Long = 1750L) {
        if (isReduceMotion()) {
            laserView.visibility = View.GONE
            return
        }
        laserView.visibility = View.VISIBLE
        frameView.post {
            val travel = (frameView.height - laserView.height - 24).coerceAtLeast(80).toFloat()
            val anim = ObjectAnimator.ofFloat(laserView, "translationY", 12f, travel).apply {
                duration = durationMs
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = FAST_OUT_SLOW_IN
                start()
            }
            autoCancelOnDetach(laserView, anim)
        }
    }

    /**
     * Smooth 60fps Hero Cover parallax + subtle zoom while scrolling a NestedScrollView.
     */
    fun attachHeroParallax(scrollView: NestedScrollView, heroCoverView: View) {
        scrollView.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            if (isReduceMotion()) return@OnScrollChangeListener
            val clamped = scrollY.coerceIn(0, 420).toFloat()
            heroCoverView.translationY = clamped * 0.38f
            val zoom = 1f + (clamped / 420f) * 0.08f
            heroCoverView.scaleX = zoom
            heroCoverView.scaleY = zoom
        })
    }

    /**
     * Smooth count-up animation for KPIs, EXP, and profile bento stats.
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
        autoCancelOnDetach(textView, animator)
        animator.start()
        return animator
    }

    /**
     * Smooth animated progress bar fill.
     */
    fun animateProgress(
        progressBar: ProgressBar,
        targetProgress: Int,
        duration: Long = 520L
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
        autoCancelOnDetach(progressBar, animator)
        animator.start()
        return animator
    }

    /**
     * Staggered fade + slide reveal for sections, cards, and quick-action tiles.
     */
    fun fadeInStaggered(views: List<View>, baseDelay: Long = 50L) {
        if (isReduceMotion()) {
            views.forEach { v ->
                v.alpha = 1f
                v.translationY = 0f
                v.scaleX = 1f
                v.scaleY = 1f
            }
            return
        }

        views.forEachIndexed { index, view ->
            view.animate().cancel()
            view.alpha = 0f
            view.translationY = 26f
            view.scaleX = 0.97f
            view.scaleY = 0.97f
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(index * baseDelay)
                .setDuration(DURATION_SECTION)
                .setInterpolator(DECELERATE)
                .start()
        }
    }

    /**
     * Soft breathing glow pulse for locked capsules, reward chips, and active badges.
     */
    fun startSoftGlowPulse(view: View, minAlpha: Float = 0.65f, maxAlpha: Float = 1.0f): ObjectAnimator? {
        if (isReduceMotion()) {
            view.alpha = 1f
            return null
        }

        val anim = ObjectAnimator.ofFloat(view, "alpha", minAlpha, maxAlpha).apply {
            duration = 1100L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = FAST_OUT_SLOW_IN
            start()
        }
        autoCancelOnDetach(view, anim)
        return anim
    }

    /**
     * Staggered wave shimmer across skeleton placeholders (lifecycle-safe).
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

        val anim = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
            duration = 1200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { a ->
                if (rootView.visibility != View.VISIBLE) return@addUpdateListener
                val phase = a.animatedValue as Float
                skeletonViews.forEachIndexed { idx, v ->
                    val wave = ((sin((phase - idx * 0.45f).toDouble()) + 1.0) * 0.5).toFloat()
                    v.alpha = 0.35f + wave * 0.6f
                }
            }
            start()
        }
        autoCancelOnDetach(rootView, anim)
        return anim
    }

    /**
     * Celebratory overshoot pop + haptic confirmation.
     */
    fun popCelebration(view: View) {
        performConfirmHaptic(view)
        if (isReduceMotion()) return

        view.scaleX = 0.72f
        view.scaleY = 0.72f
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
                    .setDuration(170L)
                    .setInterpolator(OVERSHOOT)
                    .start()
            }
            .start()
    }

    /**
     * Launch a full-screen non-blocking confetti burst + confirm haptic on major milestones
     * (Check-in VALID, Event Registered, Quest Completed, Mission Reward Claimed, Capsule Unlocked).
     */
    fun triggerCelebration(hostView: View?) {
        if (hostView == null) return
        performConfirmHaptic(hostView)
        ConfettiOverlayView.burst(hostView)
    }
}
