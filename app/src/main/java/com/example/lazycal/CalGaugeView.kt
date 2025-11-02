package com.example.lazycal

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.withStyledAttributes
import com.example.lazycal.R
import kotlin.math.min

class CalGaugeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private var maxValue = 2300f
    private var value = 0f

    // geometry
    private var startAngle = 180f
    private var sweepAngle = 180f
    private var strokePx = dp(16f)           // base stroke; will auto-scale with width

    // colors
    private var bgColor = Color.parseColor("#E0E0E0")
    private var fgColor = Color.parseColor("#2EAF6F")
    private var textColor = Color.parseColor("#222222")

    // paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    init {
        context.withStyledAttributes(attrs, R.styleable.CalGaugeView) {
            maxValue   = getFloat(R.styleable.CalGaugeView_gaugeMax, maxValue)
            value      = getFloat(R.styleable.CalGaugeView_gaugeValue, value)
            startAngle = getFloat(R.styleable.CalGaugeView_gaugeStartAngle, startAngle)
            sweepAngle = getFloat(R.styleable.CalGaugeView_gaugeSweepAngle, sweepAngle)
            strokePx   = getDimension(R.styleable.CalGaugeView_gaugeStrokeWidth, strokePx)
            bgColor    = getColor(R.styleable.CalGaugeView_gaugeBgColor, bgColor)
            fgColor    = getColor(R.styleable.CalGaugeView_gaugeProgressColor, fgColor)
            textColor  = getColor(R.styleable.CalGaugeView_gaugeTextColor, textColor)
        }
        bgPaint.color = bgColor
        fgPaint.color = fgColor
        textPaint.color = textColor
    }

    fun setMax(v: Int) {
        maxValue = v.coerceAtLeast(1).toFloat()
        invalidate()
    }
    fun setValue(v: Int) {
        value = v.toFloat().coerceIn(0f, maxValue)   // value = remaining
        invalidate()
    }

    /** Make height auto based on width so the semi-circle always fits */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val hp = paddingLeft + paddingRight
        val vp = paddingTop + paddingBottom

        // auto scale stroke by width (keeps nice proportions on small/large screens)
        strokePx = (w * 0.06f).coerceIn(dp(10f), dp(28f))

        // radius is half of content width minus stroke
        val radius = ((w - hp) - strokePx).coerceAtLeast(0f) / 2f
        // ideal height = radius (top to center) + half stroke + bottom/top padding
        val idealH = (radius + strokePx / 2f + vp).toInt()

        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val hSize = MeasureSpec.getSize(heightMeasureSpec)
        val h = when (hMode) {
            MeasureSpec.EXACTLY -> hSize
            MeasureSpec.AT_MOST -> min(idealH, hSize)
            else -> idealH
        }
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        bgPaint.strokeWidth = strokePx
        fgPaint.strokeWidth = strokePx

        val cx = width / 2f
        val cy = height - paddingBottom - strokePx / 2f            // sit the arc on the bottom
        val maxR = min(
            cx - paddingLeft,
            cy - paddingTop
        )
        val radius = (maxR - strokePx / 2f).coerceAtLeast(0f)

        // oval bounds for a perfect semi-circle inside the view
        val rect = RectF(
            cx - radius,
            cy - radius,
            cx + radius,
            cy + radius
        )

        // background arc
        canvas.drawArc(rect, startAngle, sweepAngle, false, bgPaint)

        // Inverted fill: 0 remaining = full arc
        val pct = if (maxValue <= 0f) 0f else (1f - (value / maxValue)).coerceIn(0f, 1f)

        // optional: turn red when remaining == 0
        fgPaint.color = if (value <= 0f) Color.RED else fgColor

        canvas.drawArc(rect, startAngle, sweepAngle * pct, false, fgPaint)

        // center text sizing based on radius
        val mainTextSize = (radius * 0.42f).coerceAtLeast(dp(12f))
        val subTextSize  = (radius * 0.20f).coerceAtLeast(dp(10f))

        textPaint.color = textColor
        textPaint.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        textPaint.textSize = mainTextSize
        canvas.drawText(value.toInt().toString(), cx, cy - dp(4f), textPaint)

        textPaint.typeface = Typeface.DEFAULT
        textPaint.textSize = subTextSize
        canvas.drawText("Remaining", cx, cy + subTextSize * 1.2f, textPaint)
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density
}