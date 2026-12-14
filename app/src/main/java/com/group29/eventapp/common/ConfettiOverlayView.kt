package com.group29.eventapp.common

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight 60fps Canvas confetti celebration overlay.
 * Non-interactive (pass-through touches), auto-cleans up on completion, honors Reduce Motion.
 */
class ConfettiOverlayView(context: Context) : View(context) {

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var rotation: Float,
        var vRot: Float,
        val size: Float,
        val isCircle: Boolean,
        val color: Int
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val particles = mutableListOf<Particle>()
    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        isClickable = false
        isFocusable = false
    }

    private fun startBurst(widthPx: Int, heightPx: Int) {
        val palette = intArrayOf(
            Color.parseColor("#6750E8"),
            Color.parseColor("#0F9488"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#EC4899"),
            Color.parseColor("#16A34A"),
            Color.parseColor("#38BDF8")
        )
        val density = resources.displayMetrics.density
        val originX = widthPx * 0.5f
        val originY = heightPx * 0.28f

        particles.clear()
        repeat(56) {
            val angle = Random.nextDouble(-Math.PI * 0.92, -Math.PI * 0.08)
            val speed = (Random.nextFloat() * 11f + 5f) * density
            particles.add(
                Particle(
                    x = originX + (Random.nextFloat() - 0.5f) * 60f * density,
                    y = originY,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat(),
                    rotation = Random.nextFloat() * 360f,
                    vRot = (Random.nextFloat() - 0.5f) * 14f,
                    size = (Random.nextFloat() * 6f + 5f) * density,
                    isCircle = Random.nextFloat() < 0.35f,
                    color = palette[Random.nextInt(palette.size)]
                )
            )
        }

        val gravity = 0.42f * density
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1550L
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                progress = anim.animatedValue as Float
                for (p in particles) {
                    p.x += p.vx
                    p.y += p.vy
                    p.vy += gravity
                    p.vx *= 0.985f
                    p.rotation += p.vRot
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    (parent as? ViewGroup)?.removeView(this@ConfettiOverlayView)
                }
            })
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val alphaFactor = if (progress > 0.65f) {
            ((1f - progress) / 0.35f).coerceIn(0f, 1f)
        } else 1f
        val alphaInt = (alphaFactor * 255).toInt()

        for (p in particles) {
            paint.color = p.color
            paint.alpha = alphaInt
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rotation)
            if (p.isCircle) {
                canvas.drawCircle(0f, 0f, p.size * 0.5f, paint)
            } else {
                rect.set(-p.size * 0.65f, -p.size * 0.32f, p.size * 0.65f, p.size * 0.32f)
                canvas.drawRoundRect(rect, p.size * 0.15f, p.size * 0.15f, paint)
            }
            canvas.restore()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    companion object {
        fun burst(hostView: View?) {
            if (hostView == null || MotionHelper.isReduceMotion()) return
            val rootGroup = (hostView.rootView as? ViewGroup) ?: (hostView as? ViewGroup) ?: return
            val overlay = ConfettiOverlayView(hostView.context)
            overlay.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            rootGroup.addView(overlay)
            overlay.post {
                val w = if (overlay.width > 0) overlay.width else rootGroup.width
                val h = if (overlay.height > 0) overlay.height else rootGroup.height
                if (w > 0 && h > 0) {
                    overlay.startBurst(w, h)
                } else {
                    rootGroup.removeView(overlay)
                }
            }
        }
    }
}
