package com.group29.eventapp.presentation.map

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.data.model.MapMarkerModel
import kotlin.math.hypot
import kotlin.math.min

/**
 * Interactive 2D Architectural Venue Floor Plan View rendered smoothly on Canvas.
 * Draws building walls, rooms, corridors, stage, booths, compass, "You are here" pulsing dot,
 * animated walking route to selected destination, and color-coded interactive pins with non-clipping labels.
 */
class VenueFloorPlanView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private var venueTitle: String = "SƠ ĐỒ MẶT BẰNG SỰ KIỆN"
    private var markers: List<MapMarkerModel> = emptyList()
    private var activeCategoryFilter: String? = null
    private var selectedMarkerId: String? = null
    private var onMarkerSelectedListener: ((MapMarkerModel) -> Unit)? = null
    private var onFloorTapListener: ((Double, Double) -> Unit)? = null
    private var downX = 0f
    private var downY = 0f

    private data class RenderedPin(
        val marker: MapMarkerModel,
        val cx: Float,
        val cy: Float,
        val radius: Float
    )

    private val renderedPins = mutableListOf<RenderedPin>()

    // Animation state for pulsing "You are here" + animated dashed route
    private var pulsePhase = 0f
    private var dashPhase = 0f
    private var pulseAnimator: ValueAnimator? = null

    // Reusable Paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = dp(0.7f) }
    private val corridorPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
        strokeJoin = Paint.Join.ROUND
    }
    private val innerWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.2f)
    }
    private val zoneFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val zoneStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.2f)
    }
    private val zoneTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp(9.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp(11f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    private val pinShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(45, 15, 23, 42)
    }
    private val pinFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pinStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        color = Color.WHITE
    }
    private val pinGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = sp(11f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp(9.8f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#4F46E5")
    }
    private val routeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(7f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(42, 79, 70, 229)
    }
    private val userDotHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val userDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
    }

    private val tempRect = RectF()
    private val routePath = Path()

    private fun isDarkMode(): Boolean {
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    fun setVenueTitle(title: String) {
        venueTitle = title.uppercase()
        invalidate()
    }

    fun setMarkers(list: List<MapMarkerModel>) {
        markers = list
        if (selectedMarkerId != null && list.none { it.id == selectedMarkerId }) {
            selectedMarkerId = null
        }
        invalidate()
    }

    fun setCategoryFilter(categoryKey: String?) {
        activeCategoryFilter = categoryKey
        invalidate()
    }

    fun selectMarker(markerId: String?) {
        selectedMarkerId = markerId
        invalidate()
    }

    fun setOnMarkerSelectedListener(listener: (MapMarkerModel) -> Unit) {
        onMarkerSelectedListener = listener
    }

    fun setOnFloorTapListener(listener: (Double, Double) -> Unit) {
        onFloorTapListener = listener
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!MotionHelper.isReduceMotion() && pulseAnimator == null) {
            pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 2000L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    val frac = anim.animatedValue as Float
                    pulsePhase = frac
                    dashPhase = frac * dp(28f)
                    invalidate()
                }
                start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val dark = isDarkMode()

        // 1. Background + Blueprint Grid
        bgPaint.color = if (dark) Color.parseColor("#0F172A") else Color.parseColor("#F5F7FF")
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        gridPaint.color = if (dark) Color.argb(26, 148, 163, 184) else Color.argb(32, 99, 102, 241)
        val step = dp(22f)
        var gx = step
        while (gx < w) {
            canvas.drawLine(gx, 0f, gx, h, gridPaint)
            gx += step
        }
        var gy = step
        while (gy < h) {
            canvas.drawLine(0f, gy, w, gy, gridPaint)
            gy += step
        }

        // Map interior safe frame (leaves header + compass room at top)
        val mapLeft = dp(14f)
        val mapTop = dp(42f)
        val mapRight = w - dp(14f)
        val mapBottom = h - dp(14f)
        val mapW = mapRight - mapLeft
        val mapH = mapBottom - mapTop

        // Header title + Compass Rose
        headerPaint.color = if (dark) Color.parseColor("#E2E8F0") else Color.parseColor("#334155")
        canvas.drawText(venueTitle, mapLeft + dp(2f), dp(26f), headerPaint)
        drawCompass(canvas, mapRight - dp(16f), dp(22f), dp(12f), dark)

        // 2. Building Shell & Corridors
        val shellRect = RectF(mapLeft, mapTop, mapRight, mapBottom)
        corridorPaint.color = if (dark) Color.parseColor("#1E293B") else Color.parseColor("#FFFFFF")
        canvas.drawRoundRect(shellRect, dp(16f), dp(16f), corridorPaint)

        // Walkways (cross corridors connecting zones)
        val walkwayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.parseColor("#162032") else Color.parseColor("#EEF2FF")
        }
        // Central vertical spine walkway
        canvas.drawRect(
            mapLeft + mapW * 0.39f,
            mapTop + mapH * 0.28f,
            mapLeft + mapW * 0.61f,
            mapTop + mapH * 0.94f,
            walkwayPaint
        )
        // Horizontal mid walkway
        canvas.drawRect(
            mapLeft + mapW * 0.05f,
            mapTop + mapH * 0.56f,
            mapLeft + mapW * 0.95f,
            mapTop + mapH * 0.64f,
            walkwayPaint
        )
        // Horizontal lower walkway to exits
        canvas.drawRect(
            mapLeft + mapW * 0.04f,
            mapTop + mapH * 0.80f,
            mapLeft + mapW * 0.96f,
            mapTop + mapH * 0.92f,
            walkwayPaint
        )

        // 3. Architectural Zones (Rooms, Stage, Booths, Cafe, WC, Support)
        drawArchitecturalZones(canvas, mapLeft, mapTop, mapW, mapH, dark)

        // Outer architectural building wall
        wallPaint.color = if (dark) Color.parseColor("#475569") else Color.parseColor("#64748B")
        canvas.drawRoundRect(shellRect, dp(16f), dp(16f), wallPaint)

        // Entrance opening notch at bottom center
        val doorLeft = mapLeft + mapW * 0.43f
        val doorRight = mapLeft + mapW * 0.57f
        val doorBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.parseColor("#162032") else Color.parseColor("#EEF2FF")
            strokeWidth = dp(4f)
        }
        canvas.drawLine(doorLeft, mapBottom, doorRight, mapBottom, doorBgPaint)

        // 4. Walking Route (if a marker is selected)
        val lobbyX = mapLeft + mapW * 0.50f
        val lobbyY = mapTop + mapH * 0.92f

        val selectedMarker = markers.firstOrNull { it.id == selectedMarkerId }
        if (selectedMarker != null) {
            val dstX = mapLeft + selectedMarker.xPercent.coerceIn(0.08f, 0.92f) * mapW
            val dstY = mapTop + selectedMarker.yPercent.coerceIn(0.12f, 0.90f) * mapH
            val spineX = mapLeft + mapW * 0.50f

            routePath.reset()
            routePath.moveTo(lobbyX, lobbyY)
            // Route along central corridor then turn neatly toward destination
            val midY = if (dstY < mapTop + mapH * 0.36f) {
                mapTop + mapH * 0.33f
            } else if (dstY < mapTop + mapH * 0.65f) {
                mapTop + mapH * 0.60f
            } else {
                mapTop + mapH * 0.85f
            }
            routePath.lineTo(spineX, midY)
            routePath.lineTo(dstX, midY)
            routePath.lineTo(dstX, dstY)

            canvas.drawPath(routePath, routeGlowPaint)
            routePaint.pathEffect = DashPathEffect(floatArrayOf(dp(8f), dp(6f)), -dashPhase)
            canvas.drawPath(routePath, routePaint)
        }

        // 5. Pulsing "You are here" dot at Main Entrance
        val haloRadius = dp(7f) + pulsePhase * dp(11f)
        val haloAlpha = ((1f - pulsePhase) * 110).toInt().coerceIn(0, 110)
        userDotHaloPaint.color = Color.argb(haloAlpha, 37, 99, 235)
        canvas.drawCircle(lobbyX, lobbyY, haloRadius, userDotHaloPaint)
        canvas.drawCircle(lobbyX, lobbyY, dp(5.5f), pinStrokePaint)
        canvas.drawCircle(lobbyX, lobbyY, dp(4f), userDotPaint)

        // 6. Interactive Marker Pins (draw unselected first, selected on top)
        renderedPins.clear()
        val sortedMarkers = markers.sortedBy { it.id == selectedMarkerId }
        for (marker in sortedMarkers) {
            val cx = mapLeft + marker.xPercent.coerceIn(0.08f, 0.92f) * mapW
            val cy = mapTop + marker.yPercent.coerceIn(0.14f, 0.89f) * mapH
            val isSelected = marker.id == selectedMarkerId
            val matchesFilter = activeCategoryFilter == null ||
                normalizeType(marker.category) == activeCategoryFilter

            val alpha = if (matchesFilter) 255 else 70
            val pinColor = colorForType(marker.category)
            val radius = if (isSelected) dp(15f) else dp(12.5f)

            renderedPins.add(RenderedPin(marker, cx, cy, dp(22f)))

            // Selection glow ring
            if (isSelected) {
                val selHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, Color.red(pinColor), Color.green(pinColor), Color.blue(pinColor))
                }
                canvas.drawCircle(cx, cy, radius + dp(7f) + pulsePhase * dp(4f), selHalo)
            }

            // Pin shadow + colored circle + crisp white border
            pinShadowPaint.alpha = if (matchesFilter) 45 else 15
            canvas.drawCircle(cx, cy + dp(2f), radius, pinShadowPaint)

            pinFillPaint.color = pinColor
            pinFillPaint.alpha = alpha
            canvas.drawCircle(cx, cy, radius, pinFillPaint)

            pinStrokePaint.alpha = alpha
            canvas.drawCircle(cx, cy, radius, pinStrokePaint)

            // Icon glyph inside circle
            pinGlyphPaint.alpha = alpha
            val glyph = glyphForType(marker.category)
            val textY = cy - (pinGlyphPaint.descent() + pinGlyphPaint.ascent()) / 2f
            canvas.drawText(glyph, cx, textY, pinGlyphPaint)

            // Non-clipping pill label below pin
            val shortLabel = buildShortLabel(marker)
            val labelW = labelTextPaint.measureText(shortLabel) + dp(12f)
            val labelH = dp(18f)
            val halfW = labelW / 2f
            val clampedX = cx.coerceIn(mapLeft + dp(6f) + halfW, mapRight - dp(6f) - halfW)
            val labelTop = (cy + radius + dp(3f)).coerceAtMost(mapBottom - labelH - dp(4f))

            tempRect.set(clampedX - halfW, labelTop, clampedX + halfW, labelTop + labelH)
            labelBgPaint.color = if (isSelected) {
                pinColor
            } else if (dark) {
                Color.argb(if (matchesFilter) 235 else 110, 30, 41, 59)
            } else {
                Color.argb(if (matchesFilter) 242 else 115, 255, 255, 255)
            }
            canvas.drawRoundRect(tempRect, dp(9f), dp(9f), labelBgPaint)

            labelStrokePaint.color = if (isSelected) Color.WHITE else pinColor
            labelStrokePaint.alpha = if (matchesFilter) 180 else 60
            canvas.drawRoundRect(tempRect, dp(9f), dp(9f), labelStrokePaint)

            labelTextPaint.color = if (isSelected) {
                Color.WHITE
            } else if (dark) {
                Color.parseColor("#F1F5F9")
            } else {
                Color.parseColor("#1E293B")
            }
            labelTextPaint.alpha = alpha
            val labelBaseY = tempRect.centerY() - (labelTextPaint.descent() + labelTextPaint.ascent()) / 2f
            canvas.drawText(shortLabel, clampedX, labelBaseY, labelTextPaint)
        }
    }

    private fun drawArchitecturalZones(
        canvas: Canvas,
        left: Float,
        top: Float,
        w: Float,
        h: Float,
        dark: Boolean
    ) {
        // 1. Main Stage / Grand Ballroom (Top Center)
        drawZoneBox(
            canvas,
            left + w * 0.16f, top + h * 0.04f,
            left + w * 0.84f, top + h * 0.30f,
            fillColor = if (dark) Color.argb(55, 99, 102, 241) else Color.parseColor("#EEF2FF"),
            strokeColor = if (dark) Color.parseColor("#6366F1") else Color.parseColor("#A5B4FC"),
            label = "KHU SÂN KHẤU CHÍNH",
            labelYRatio = 0.28f,
            dark = dark
        )
        // Semicircle stage platform curve inside Grand Ballroom
        val stageArcRect = RectF(left + w * 0.36f, top + h * 0.01f, left + w * 0.64f, top + h * 0.10f)
        zoneStrokePaint.color = if (dark) Color.parseColor("#818CF8") else Color.parseColor("#6366F1")
        canvas.drawArc(stageArcRect, 0f, 180f, false, zoneStrokePaint)

        // 2. West Conference Room (Mid Left)
        drawZoneBox(
            canvas,
            left + w * 0.04f, top + h * 0.34f,
            left + w * 0.37f, top + h * 0.55f,
            fillColor = if (dark) Color.argb(50, 59, 130, 246) else Color.parseColor("#EFF6FF"),
            strokeColor = if (dark) Color.parseColor("#3B82F6") else Color.parseColor("#93C5FD"),
            label = "PHÒNG HỘI THẢO TÂY",
            labelYRatio = 0.20f,
            dark = dark
        )

        // 3. East Conference Room (Mid Right)
        drawZoneBox(
            canvas,
            left + w * 0.63f, top + h * 0.34f,
            left + w * 0.96f, top + h * 0.55f,
            fillColor = if (dark) Color.argb(50, 59, 130, 246) else Color.parseColor("#EFF6FF"),
            strokeColor = if (dark) Color.parseColor("#3B82F6") else Color.parseColor("#93C5FD"),
            label = "PHÒNG HỘI THẢO ĐÔNG",
            labelYRatio = 0.20f,
            dark = dark
        )

        // 4. Central Exhibition / Booth Hall
        drawZoneBox(
            canvas,
            left + w * 0.39f, top + h * 0.42f,
            left + w * 0.61f, top + h * 0.63f,
            fillColor = if (dark) Color.argb(50, 20, 184, 166) else Color.parseColor("#F0FDFA"),
            strokeColor = if (dark) Color.parseColor("#14B8A6") else Color.parseColor("#5EEAD4"),
            label = "TRIỂN LÃM",
            labelYRatio = 0.18f,
            dark = dark
        )

        // 5. Coffee / Tea-break Lounge (Bottom Left)
        drawZoneBox(
            canvas,
            left + w * 0.04f, top + h * 0.64f,
            left + w * 0.35f, top + h * 0.80f,
            fillColor = if (dark) Color.argb(50, 245, 158, 11) else Color.parseColor("#FFFBEB"),
            strokeColor = if (dark) Color.parseColor("#F59E0B") else Color.parseColor("#FCD34D"),
            label = "TEA-BREAK & CÀ PHÊ",
            labelYRatio = 0.24f,
            dark = dark
        )

        // 6. WC & Elevators (Bottom Right)
        drawZoneBox(
            canvas,
            left + w * 0.68f, top + h * 0.64f,
            left + w * 0.96f, top + h * 0.80f,
            fillColor = if (dark) Color.argb(50, 6, 182, 212) else Color.parseColor("#ECFEFF"),
            strokeColor = if (dark) Color.parseColor("#06B6D4") else Color.parseColor("#67E8F9"),
            label = "WC & THANG MÁY",
            labelYRatio = 0.24f,
            dark = dark
        )

        // 7. Reception / Check-in Lobby (Bottom Center)
        drawZoneBox(
            canvas,
            left + w * 0.30f, top + h * 0.77f,
            left + w * 0.70f, top + h * 0.96f,
            fillColor = if (dark) Color.argb(45, 244, 63, 94) else Color.parseColor("#FFF1F2"),
            strokeColor = if (dark) Color.parseColor("#F43F5E") else Color.parseColor("#FDA4AF"),
            label = "SẢNH LỄ TÂN & CHECK-IN",
            labelYRatio = 0.14f,
            dark = dark
        )
    }

    private fun drawZoneBox(
        canvas: Canvas,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        fillColor: Int,
        strokeColor: Int,
        label: String,
        labelYRatio: Float,
        dark: Boolean
    ) {
        tempRect.set(l, t, r, b)
        zoneFillPaint.color = fillColor
        zoneStrokePaint.color = strokeColor
        canvas.drawRoundRect(tempRect, dp(10f), dp(10f), zoneFillPaint)
        canvas.drawRoundRect(tempRect, dp(10f), dp(10f), zoneStrokePaint)

        zoneTitlePaint.color = if (dark) Color.argb(180, 226, 232, 240) else Color.argb(170, 71, 85, 105)
        canvas.drawText(label, (l + r) / 2f, t + (b - t) * labelYRatio + dp(4f), zoneTitlePaint)
    }

    private fun drawCompass(canvas: Canvas, cx: Float, cy: Float, r: Float, dark: Boolean) {
        innerWallPaint.color = if (dark) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        canvas.drawCircle(cx, cy, r, innerWallPaint)
        val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EF4444")
            textSize = sp(9f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val baseY = cy - (nPaint.descent() + nPaint.ascent()) / 2f
        canvas.drawText("N", cx, baseY, nPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val touchX = event.x
                val touchY = event.y
                if (hypot(touchX - downX, touchY - downY) > dp(16f)) {
                    return false
                }
                var bestPin: RenderedPin? = null
                var bestDist = Float.MAX_VALUE
                for (pin in renderedPins) {
                    val dist = hypot(touchX - pin.cx, touchY - pin.cy)
                    if (dist <= dp(34f) && dist < bestDist) {
                        bestDist = dist
                        bestPin = pin
                    }
                }
                if (bestPin != null) {
                    MotionHelper.performLightHaptic(this)
                    selectedMarkerId = bestPin.marker.id
                    invalidate()
                    onMarkerSelectedListener?.invoke(bestPin.marker)
                    performClick()
                    return true
                }
                onFloorTapListener?.let { tapListener ->
                    val mapLeft = dp(14f)
                    val mapTop = dp(42f)
                    val mapW = (width.toFloat() - dp(28f)).coerceAtLeast(1f)
                    val mapH = (height.toFloat() - dp(56f)).coerceAtLeast(1f)
                    if (touchX in mapLeft..(mapLeft + mapW) && touchY in mapTop..(mapTop + mapH)) {
                        val xPct = ((touchX - mapLeft) / mapW).toDouble().coerceIn(0.08, 0.92)
                        val yPct = ((touchY - mapTop) / mapH).toDouble().coerceIn(0.10, 0.90)
                        MotionHelper.performLightHaptic(this)
                        tapListener.invoke(xPct, yPct)
                        performClick()
                        return true
                    }
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    companion object {
        fun normalizeType(raw: String): String {
            val u = raw.trim().uppercase()
            return when {
                u.contains("STAGE") || u.contains("SANKHAU") || u.contains("SÂN KHẤU") -> "STAGE"
                u.contains("ROOM") || u.contains("PHONG") || u.contains("PHÒNG") -> "ROOM"
                u.contains("BOOTH") || u.contains("GIAN") || u.contains("TRIỂN LÃM") -> "BOOTH"
                u.contains("FOOD") || u.contains("ANUONG") || u.contains("CÀ PHÊ") || u.contains("ĂN") -> "FOOD"
                u.contains("WC") || u.contains("VESINH") || u.contains("VỆ SINH") -> "WC"
                u.contains("SUPPORT") || u.contains("HOTRO") || u.contains("HỖ TRỢ") -> "SUPPORT"
                u.contains("EXIT") || u.contains("THOAT") || u.contains("THOÁT") -> "EXIT"
                else -> u
            }
        }

        fun colorForType(raw: String): Int = when (normalizeType(raw)) {
            "STAGE" -> Color.parseColor("#4F46E5")
            "ROOM" -> Color.parseColor("#2563EB")
            "BOOTH" -> Color.parseColor("#0D9488")
            "FOOD" -> Color.parseColor("#D97706")
            "WC" -> Color.parseColor("#0891B2")
            "SUPPORT" -> Color.parseColor("#E11D48")
            "EXIT" -> Color.parseColor("#16A34A")
            else -> Color.parseColor("#6366F1")
        }

        fun glyphForType(raw: String): String = when (normalizeType(raw)) {
            "STAGE" -> "★"
            "ROOM" -> "R"
            "BOOTH" -> "B"
            "FOOD" -> "☕"
            "WC" -> "WC"
            "SUPPORT" -> "+"
            "EXIT" -> "→"
            else -> "•"
        }

        fun vietnameseCategoryLabel(raw: String): String = when (normalizeType(raw)) {
            "STAGE" -> "Sân khấu chính"
            "ROOM" -> "Phòng hội thảo"
            "BOOTH" -> "Khu triển lãm"
            "FOOD" -> "Ăn uống & Cà phê"
            "WC" -> "Phòng vệ sinh"
            "SUPPORT" -> "Hỗ trợ & Lễ tân"
            "EXIT" -> "Lối thoát hiểm"
            else -> raw
        }

        fun buildShortLabel(marker: MapMarkerModel): String {
            val title = marker.title.trim()
            return when {
                title.contains("Grand Ballroom", ignoreCase = true) -> "Grand Ballroom"
                title.contains("A1", ignoreCase = true) -> "Phòng A1"
                title.contains("B2", ignoreCase = true) -> "Phòng B2"
                title.contains("Triển lãm", ignoreCase = true) -> "Triển lãm"
                title.contains("Cà phê", ignoreCase = true) || title.contains("Tea-break", ignoreCase = true) -> "Cà phê"
                title.contains("Vệ sinh", ignoreCase = true) || title.contains("WC", ignoreCase = true) -> "WC"
                title.contains("Hỗ trợ", ignoreCase = true) || title.contains("Lễ tân", ignoreCase = true) || title.contains("Check-in", ignoreCase = true) -> "Hỗ trợ"
                title.contains("Thoát hiểm số 1", ignoreCase = true) -> "Lối thoát 1"
                title.contains("Thoát hiểm số 2", ignoreCase = true) -> "Lối thoát 2"
                title.contains("Thoát hiểm", ignoreCase = true) -> "Lối thoát"
                title.length <= 16 -> title
                else -> title.take(15).trimEnd() + "…"
            }
        }
    }
}
