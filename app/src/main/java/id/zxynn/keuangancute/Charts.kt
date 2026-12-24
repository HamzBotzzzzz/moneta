package id.zxynn.keuangancute

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

private fun Context.dp(value: Float): Float = value * resources.displayMetrics.density

/** Satu bucket siap gambar: label sumbu + nilai masuk/keluar. */
data class ChartBucket(
    val label: String,
    val detailLabel: String,
    val income: Long,
    val expense: Long
)

private class ChartAnimator(
    private val enabled: Boolean,
    private val onUpdate: (Float) -> Unit
) {
    private var animator: ValueAnimator? = null

    fun start() {
        animator?.cancel()
        if (!enabled) {
            onUpdate(1f)
            return
        }
        onUpdate(0f)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
            addUpdateListener { onUpdate(it.animatedValue as Float) }
            start()
        }
    }

    fun cancel() {
        animator?.cancel()
        animator = null
    }
}

private fun Paint.textPaint(color: Int, sizePx: Float, bold: Boolean = false): Paint = apply {
    this.color = color
    textSize = sizePx
    typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    else Typeface.SANS_SERIF
}

/** Gambar kotak tooltip kecil yang selalu muat di dalam view. */
private fun drawTooltip(
    canvas: Canvas,
    context: Context,
    anchorX: Float,
    anchorY: Float,
    lines: List<String>,
    theme: MonetaTheme
) {
    if (lines.isEmpty()) return
    val padH = context.dp(10f)
    val padV = context.dp(7f)
    val lineH = context.dp(16f)
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        .textPaint(theme.balanceInk, context.dp(11.5f), bold = true)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        .textPaint(theme.balanceMuted, context.dp(11.5f))
    val textWidth = lines.mapIndexed { i, line ->
        (if (i == 0) titlePaint else bodyPaint).measureText(line)
    }.maxOrNull() ?: 0f
    val boxW = textWidth + padH * 2
    val boxH = lineH * lines.size + padV * 2 - context.dp(3f)
    val left = (anchorX - boxW / 2f).coerceIn(context.dp(2f), max(context.dp(2f), canvas.width - boxW - context.dp(2f)))
    val top = (anchorY - boxH - context.dp(10f)).coerceAtLeast(context.dp(2f))
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.balanceBg }
    canvas.drawRoundRect(
        RectF(left, top, left + boxW, top + boxH),
        context.dp(10f), context.dp(10f), bgPaint
    )
    lines.forEachIndexed { i, line ->
        val paint = if (i == 0) titlePaint else bodyPaint
        canvas.drawText(
            line, left + padH,
            top + padV + lineH * i + context.dp(11f), paint
        )
    }
}

/**
 * Donut distribusi pengeluaran per kategori (custom Canvas, theme-aware).
 * Ketuk slice untuk memilih; callback menerima slice terpilih.
 */
class DonutChartView(
    context: Context,
    private val theme: MonetaTheme,
    animate: Boolean
) : View(context) {

    data class Slice(val label: String, val value: Long, val color: Int)

    private val arcRect = RectF()
    private var slices: List<Slice> = emptyList()
    private var centerTop: String = ""
    private var centerBottom: String = ""
    private var progress: Float = if (animate) 0f else 1f
    private var selectedIndex: Int = -1
    var onSliceSelected: ((Slice, Int) -> Unit)? = null

    private val chartAnimator = ChartAnimator(animate) {
        progress = it
        invalidate()
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = theme.surfaceAlt
    }
    private val centerTopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.ink
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val centerBottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.muted
        typeface = Typeface.SANS_SERIF
        textAlign = Paint.Align.CENTER
    }

    fun setData(newSlices: List<Slice>, top: String, bottom: String) {
        slices = newSlices
        centerTop = top
        centerBottom = bottom
        selectedIndex = -1
        chartAnimator.start()
    }

    override fun onDetachedFromWindow() {
        chartAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && slices.isNotEmpty()) {
            val total = slices.sumOf { it.value }.toFloat()
            if (total > 0f) {
                var angle = Math.toDegrees(
                    atan2(
                        (event.y - height / 2f).toDouble(),
                        (event.x - width / 2f).toDouble()
                    )
                ).toFloat() + 90f
                if (angle < 0f) angle += 360f
                var start = 0f
                slices.forEachIndexed { index, slice ->
                    val sweep = slice.value / total * 360f
                    if (angle >= start && angle < start + sweep) {
                        selectedIndex = index
                        val percent = (slice.value * 100 / total).toInt()
                        onSliceSelected?.invoke(slice, percent)
                        invalidate()
                        performClick()
                        return true
                    }
                    start += sweep
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        val stroke = context.dp(26f)
        val inset = stroke / 2f + context.dp(6f)
        val rect = arcRect.apply {
            set(
                (width - size) / 2f + inset,
                (height - size) / 2f + inset,
                (width + size) / 2f - inset,
                (height + size) / 2f - inset
            )
        }

        trackPaint.strokeWidth = stroke
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        val total = slices.sumOf { it.value }.toFloat()
        if (total > 0f) {
            var startAngle = -90f
            val gap = if (slices.size > 1) 2.5f else 0f
            slices.forEachIndexed { index, slice ->
                val sweepFull = slice.value / total * 360f
                val sweep = max(0f, sweepFull - gap) * progress
                if (sweep > 0.5f) {
                    arcPaint.strokeWidth =
                        if (index == selectedIndex) stroke + context.dp(5f) else stroke
                    arcPaint.color = slice.color
                    canvas.drawArc(rect, startAngle + gap / 2f, sweep, false, arcPaint)
                }
                startAngle += sweepFull
            }
        }

        val topPaint = centerTopPaint.apply { textSize = context.dp(16f) }
        val bottomPaint = centerBottomPaint.apply { textSize = context.dp(11f) }
        val cx = width / 2f
        val cy = height / 2f
        // Kecilkan font tengah bila nominalnya panjang supaya tidak keluar donut.
        val maxTextWidth = size - stroke * 2 - context.dp(14f)
        val measured = topPaint.measureText(centerTop)
        if (measured > maxTextWidth && measured > 0f) {
            topPaint.textSize = topPaint.textSize * maxTextWidth / measured
        }
        canvas.drawText(centerTop, cx, cy - context.dp(1f), topPaint)
        canvas.drawText(centerBottom, cx, cy + context.dp(16f), bottomPaint)
    }
}

/**
 * Bar chart pemasukan vs pengeluaran per bucket (hari/bulan), theme-aware,
 * label sumbu nilai maksimum, ketuk bar untuk tooltip.
 */
class IncomeExpenseBarChartView(
    context: Context,
    private val theme: MonetaTheme,
    animate: Boolean,
    private val formatMoney: (Long) -> String,
    private val formatAxis: (Long) -> String
) : View(context) {

    private val barRect = RectF()
    private var buckets: List<ChartBucket> = emptyList()
    private var progress: Float = if (animate) 0f else 1f
    private var selectedIndex: Int = -1

    private val chartAnimator = ChartAnimator(animate) {
        progress = it
        invalidate()
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.chartGrid
    }
    private val incomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.income }
    private val expensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.expense }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.primarySoft
    }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.muted
        typeface = Typeface.SANS_SERIF
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.muted
        typeface = Typeface.SANS_SERIF
        textAlign = Paint.Align.CENTER
    }
    private val selectedLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.ink
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val highlightRect = RectF()

    fun setData(newBuckets: List<ChartBucket>) {
        buckets = newBuckets
        selectedIndex = -1
        chartAnimator.start()
    }

    override fun onDetachedFromWindow() {
        chartAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && buckets.isNotEmpty()) {
            val slotWidth = width.toFloat() / buckets.size
            val index = (event.x / slotWidth).toInt().coerceIn(0, buckets.size - 1)
            selectedIndex = if (selectedIndex == index) -1 else index
            invalidate()
            performClick()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (buckets.isEmpty()) return

        val labelHeight = context.dp(22f)
        val topPad = context.dp(24f)
        val chartBottom = height - labelHeight
        val chartHeight = chartBottom - topPad
        if (chartHeight <= 0f) return

        gridPaint.strokeWidth = context.dp(1f)
        for (i in 0..3) {
            val y = topPad + chartHeight * i / 3f
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        }

        val maxValue = max(1L, buckets.maxOf { max(it.income, it.expense) })
        axisPaint.textSize = context.dp(10.5f)
        canvas.drawText(formatAxis(maxValue), 0f, context.dp(13f), axisPaint)
        val zeroLabel = formatAxis(0)
        canvas.drawText(
            zeroLabel, width - axisPaint.measureText(zeroLabel),
            context.dp(13f), axisPaint
        )

        labelPaint.textSize = context.dp(10.5f)
        selectedLabelPaint.textSize = context.dp(10.5f)

        val slotWidth = width.toFloat() / buckets.size
        val barWidth = min(context.dp(11f), slotWidth * 0.30f)
        val gap = context.dp(3f)
        val radius = barWidth / 2f
        // Label jarang-jarang untuk bucket banyak supaya tidak bertumpuk.
        val labelStep = when {
            buckets.size <= 12 -> 1
            buckets.size <= 31 -> 5
            else -> 3
        }

        buckets.forEachIndexed { index, bucket ->
            val centerX = slotWidth * index + slotWidth / 2f
            if (index == selectedIndex) {
                highlightRect.set(
                    slotWidth * index + context.dp(1f), topPad - context.dp(6f),
                    slotWidth * (index + 1) - context.dp(1f), chartBottom
                )
                canvas.drawRoundRect(
                    highlightRect,
                    context.dp(8f), context.dp(8f), highlightPaint
                )
            }
            val incomeH = bucket.income.toFloat() / maxValue * chartHeight * progress
            val expenseH = bucket.expense.toFloat() / maxValue * chartHeight * progress
            if (incomeH > 1f) {
                barRect.set(
                    centerX - gap / 2f - barWidth, chartBottom - incomeH,
                    centerX - gap / 2f, chartBottom
                )
                canvas.drawRoundRect(barRect, radius, radius, incomePaint)
            } else {
                canvas.drawCircle(
                    centerX - gap / 2f - barWidth / 2f, chartBottom - context.dp(2f),
                    context.dp(2f), gridPaint
                )
            }
            if (expenseH > 1f) {
                barRect.set(
                    centerX + gap / 2f, chartBottom - expenseH,
                    centerX + gap / 2f + barWidth, chartBottom
                )
                canvas.drawRoundRect(barRect, radius, radius, expensePaint)
            } else {
                canvas.drawCircle(
                    centerX + gap / 2f + barWidth / 2f, chartBottom - context.dp(2f),
                    context.dp(2f), gridPaint
                )
            }
            if (index % labelStep == 0 || index == buckets.size - 1 || index == selectedIndex) {
                canvas.drawText(
                    bucket.label, centerX, height - context.dp(4f),
                    if (index == selectedIndex) selectedLabelPaint else labelPaint
                )
            }
        }

        if (selectedIndex in buckets.indices) {
            val bucket = buckets[selectedIndex]
            val centerX = slotWidth * selectedIndex + slotWidth / 2f
            val topY = chartBottom -
                max(bucket.income, bucket.expense).toFloat() / maxValue * chartHeight
            drawTooltip(
                canvas, context, centerX, max(topY, context.dp(56f)),
                listOf(
                    bucket.detailLabel,
                    "Masuk  ${formatMoney(bucket.income)}",
                    "Keluar  ${formatMoney(bucket.expense)}"
                ),
                theme
            )
        }
    }
}

/**
 * Line/area chart tren saldo kumulatif: kurva halus, gradient fill tipis,
 * animasi menggambar, ketuk titik untuk tooltip.
 */
class CashFlowLineChartView(
    context: Context,
    private val theme: MonetaTheme,
    animate: Boolean,
    private val formatMoney: (Long) -> String,
    private val formatAxis: (Long) -> String
) : View(context) {

    private var points: List<Long> = emptyList()
    private var labels: List<String> = emptyList()
    private var detailLabels: List<String> = emptyList()
    private var progress: Float = if (animate) 0f else 1f
    private var selectedIndex: Int = -1

    private val chartAnimator = ChartAnimator(animate) {
        progress = it
        invalidate()
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.chartGrid
    }
    private val zeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.faint
    }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.muted
        typeface = Typeface.SANS_SERIF
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.muted
        typeface = Typeface.SANS_SERIF
        textAlign = Paint.Align.CENTER
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.primary
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedShaderHeight: Int = -1
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.primary }
    private val dotRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.surface
    }

    fun setData(
        newPoints: List<Long>,
        newLabels: List<String>,
        newDetailLabels: List<String>
    ) {
        points = newPoints
        labels = newLabels
        detailLabels = newDetailLabels
        selectedIndex = -1
        chartAnimator.start()
    }

    override fun onDetachedFromWindow() {
        chartAnimator.cancel()
        super.onDetachedFromWindow()
    }

    private fun xFor(index: Int, left: Float, plotWidth: Float): Float =
        if (points.size <= 1) left + plotWidth / 2f
        else left + plotWidth * index / (points.size - 1)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && points.isNotEmpty()) {
            val left = context.dp(6f)
            val plotWidth = width - left * 2
            var nearest = 0
            var nearestDistance = Float.MAX_VALUE
            points.indices.forEach { index ->
                val distance = abs(event.x - xFor(index, left, plotWidth))
                if (distance < nearestDistance) {
                    nearestDistance = distance
                    nearest = index
                }
            }
            selectedIndex = if (selectedIndex == nearest) -1 else nearest
            invalidate()
            performClick()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (points.isEmpty()) return

        val labelHeight = context.dp(22f)
        val topPad = context.dp(26f)
        val chartBottom = height - labelHeight
        val chartHeight = chartBottom - topPad
        if (chartHeight <= 0f) return
        val left = context.dp(6f)
        val plotWidth = width - left * 2

        var minValue = points.min()
        var maxValue = points.max()
        if (minValue == maxValue) {
            minValue -= 1
            maxValue += 1
        }
        val rangePad = ((maxValue - minValue) * 0.12).toLong().coerceAtLeast(1)
        val yMin = minValue - rangePad
        val yMax = maxValue + rangePad

        fun yFor(value: Long): Float =
            chartBottom - (value - yMin).toFloat() / (yMax - yMin) * chartHeight

        gridPaint.strokeWidth = context.dp(1f)
        for (i in 0..3) {
            val y = topPad + chartHeight * i / 3f
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        }
        // Garis nol bila rentang melewati nol.
        if (yMin < 0 && yMax > 0) {
            zeroPaint.strokeWidth = context.dp(1f)
            canvas.drawLine(0f, yFor(0), width.toFloat(), yFor(0), zeroPaint)
        }

        axisPaint.textSize = context.dp(10.5f)
        canvas.drawText(formatAxis(maxValue), 0f, context.dp(13f), axisPaint)
        val minLabel = formatAxis(minValue)
        canvas.drawText(
            minLabel, width - axisPaint.measureText(minLabel),
            context.dp(13f), axisPaint
        )

        val coords = points.mapIndexed { index, value ->
            xFor(index, left, plotWidth) to yFor(value)
        }
        // Animasi menggambar: hanya segmen sampai progress yang ditampilkan.
        val visibleCount = max(
            1, (coords.size * progress).toInt().coerceAtMost(coords.size)
        )
        val visible = coords.take(visibleCount)

        fun smoothPath(pts: List<Pair<Float, Float>>): Path {
            val path = Path()
            if (pts.isEmpty()) return path
            path.moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val current = pts[i]
                val controlX = (prev.first + current.first) / 2f
                path.cubicTo(
                    controlX, prev.second,
                    controlX, current.second,
                    current.first, current.second
                )
            }
            return path
        }

        if (visible.size > 1) {
            val areaPath = smoothPath(visible).apply {
                lineTo(visible.last().first, chartBottom)
                lineTo(visible.first().first, chartBottom)
                close()
            }
            if (cachedShaderHeight != height) {
                cachedShaderHeight = height
                fillPaint.shader = LinearGradient(
                    0f, topPad, 0f, chartBottom,
                    (theme.primary and 0x00FFFFFF) or 0x55000000,
                    (theme.primary and 0x00FFFFFF) or 0x05000000,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(areaPath, fillPaint)

            linePaint.strokeWidth = context.dp(2.5f)
            canvas.drawPath(smoothPath(visible), linePaint)
        }

        // Titik terakhir + titik terpilih.
        val lastVisible = visible.last()
        canvas.drawCircle(lastVisible.first, lastVisible.second, context.dp(5f), dotRingPaint)
        canvas.drawCircle(lastVisible.first, lastVisible.second, context.dp(3.5f), dotPaint)

        labelPaint.textSize = context.dp(10.5f)
        val labelStep = when {
            labels.size <= 12 -> 1
            labels.size <= 31 -> 5
            else -> 3
        }
        labels.forEachIndexed { index, label ->
            if (index % labelStep == 0 || index == labels.size - 1) {
                val x = xFor(index, left, plotWidth)
                    .coerceIn(context.dp(16f), width - context.dp(16f))
                canvas.drawText(label, x, height - context.dp(4f), labelPaint)
            }
        }

        if (selectedIndex in points.indices) {
            val (x, y) = coords[selectedIndex]
            canvas.drawCircle(x, y, context.dp(6.5f), dotRingPaint)
            canvas.drawCircle(x, y, context.dp(4.5f), dotPaint)
            drawTooltip(
                canvas, context, x, max(y, context.dp(48f)),
                listOf(
                    detailLabels.getOrElse(selectedIndex) { labels.getOrElse(selectedIndex) { "" } },
                    "Saldo  ${formatMoney(points[selectedIndex])}"
                ),
                theme
            )
        }
    }
}
