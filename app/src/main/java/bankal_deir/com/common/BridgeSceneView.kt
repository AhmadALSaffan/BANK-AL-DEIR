package bankal_deir.com.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import bankal_deir.com.R

/**
 * The Deir ez-Zor suspension bridge from the bank's logo, drawn as a flat enamel plaque.
 *
 * [pan] slides the scene sideways: the sun stays put, the far bank moves a little, the bridge
 * most, so swiping a banner over it reads as walking along the river. The cables string
 * themselves across once when the view first appears. Nothing here loops.
 */
class BridgeSceneView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val screen = resources.displayMetrics.density
    private var dp = screen
    private val radius = 20f * screen
    private val keyline = 1.5f * screen

    private var fieldColor = ContextCompat.getColor(context, R.color.enamel_petrol)
    private var far = ContextCompat.getColor(context, R.color.enamel_petrol_light)
    private var water = ContextCompat.getColor(context, R.color.enamel_petrol_dark)
    private var line = ContextCompat.getColor(context, R.color.porcelain)
    private var sun = ContextCompat.getColor(context, R.color.enamel_brass)
    private var ripple = far
    private var horizon = 0.78f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val hills = Path()

    /** Horizontal position in pages; fractional while a banner is being swiped. */
    var pan = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** 0 = bare towers, 1 = cables fully strung. */
    private var strung = 0f

    init {
        context.withStyledAttributes(attrs, R.styleable.BridgeSceneView) {
            fieldColor = getColor(R.styleable.BridgeSceneView_sceneField, fieldColor)
            far = getColor(R.styleable.BridgeSceneView_sceneFar, far)
            water = getColor(R.styleable.BridgeSceneView_sceneWater, water)
            line = getColor(R.styleable.BridgeSceneView_sceneLine, line)
            sun = getColor(R.styleable.BridgeSceneView_sceneSun, sun)
            ripple = getColor(R.styleable.BridgeSceneView_sceneRipple, far)
            dp = screen * getFloat(R.styleable.BridgeSceneView_sceneScale, 1f)
            horizon = getFloat(R.styleable.BridgeSceneView_sceneHorizon, horizon)
        }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        // Kept as a texture, so scrolling the page moves the picture instead of redrawing it.
        setLayerType(LAYER_TYPE_HARDWARE, null)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (strung > 0f) return
        ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 260
            duration = 1100
            interpolator = Motion.EMPHASIZED
            addUpdateListener {
                strung = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val shore = h * horizon

        canvas.drawColor(fieldColor)

        paint.color = sun
        canvas.drawCircle(w * SUN_X, shore - 38 * dp, 21 * dp, paint)

        drawFarBank(canvas, w, h, shore)
        paint.color = water
        canvas.drawRect(0f, shore, w, h, paint)
        drawBridge(canvas, w, h, shore)
        drawRipples(canvas, w, h, shore)

        stroke.strokeWidth = keyline
        stroke.color = ContextCompat.getColor(context, R.color.enamel_keyline)
        val inset = keyline / 2
        canvas.drawRoundRect(inset, inset, w - inset, h - inset, radius - inset, radius - inset, stroke)
    }

    private fun drawFarBank(canvas: Canvas, w: Float, h: Float, shore: Float) {
        val hill = 120 * dp
        var x = -hill - (pan * w * 0.08f).mod(hill * 2)
        hills.reset()
        hills.moveTo(x, h)
        hills.lineTo(x, shore - 5 * dp)
        var tall = true
        while (x < w + hill * 2) {
            val rise = if (tall) 17 * dp else 9 * dp
            hills.quadTo(x + hill / 2, shore - 5 * dp - rise, x + hill, shore - 5 * dp)
            x += hill
            tall = !tall
        }
        hills.lineTo(x, h)
        hills.close()
        paint.color = far
        canvas.drawPath(hills, paint)
    }

    private fun drawBridge(canvas: Canvas, w: Float, h: Float, shore: Float) {
        val span = 132 * dp
        val deck = shore - 7 * dp
        val towerTop = deck - 46 * dp
        val sag = 39 * dp
        val shift = (pan * span).mod(span)
        // One page is one span, so at rest the sun always hangs mid-span, never behind a tower.
        var tower = (w * SUN_X - span / 2).mod(span) - span - shift

        while (tower < w + span) {
            // Main cable: a parabola between towers, strung outward from each one.
            stroke.color = line
            stroke.strokeWidth = 1.6f * dp
            val steps = 28
            var px = tower
            var py = towerTop + 3 * dp
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                val reach = 1f - kotlin.math.abs(2 * t - 1f) // 0 at towers, 1 mid-span
                val x = tower + span * t
                val y = towerTop + 3 * dp + sag * (1 - (2 * t - 1) * (2 * t - 1))
                if (reach <= strung) canvas.drawLine(px, py, x, y, stroke)
                px = x
                py = y
            }
            // Hangers drop from the cable to the deck.
            stroke.strokeWidth = 0.9f * dp
            for (i in 1 until 12) {
                val t = i / 12f
                val reach = 1f - kotlin.math.abs(2 * t - 1f)
                if (reach > strung) continue
                val x = tower + span * t
                val y = towerTop + 3 * dp + sag * (1 - (2 * t - 1) * (2 * t - 1))
                canvas.drawLine(x, y, x, deck, stroke)
            }
            // Tower: tapering stone pier with a cap, standing in the water.
            paint.color = line
            canvas.drawRect(tower - 3.2f * dp, towerTop, tower + 3.2f * dp, deck, paint)
            canvas.drawRect(tower - 5.5f * dp, towerTop - 2.5f * dp, tower + 5.5f * dp, towerTop + 1.5f * dp, paint)
            canvas.drawRect(tower - 6f * dp, deck, tower + 6f * dp, shore + 7 * dp, paint)
            tower += span
        }
        paint.color = line
        canvas.drawRect(0f, deck, w, deck + 2.6f * dp, paint)
    }

    private fun drawRipples(canvas: Canvas, w: Float, h: Float, shore: Float) {
        stroke.color = ripple
        stroke.strokeWidth = 1.6f * dp
        val gap = 74 * dp
        val depth = h - shore
        for (row in 0..1) {
            val y = shore + depth * (0.45f + row * 0.3f)
            var x = -gap + row * gap / 2 - (pan * w * (0.3f + row * 0.1f)).mod(gap)
            while (x < w + gap) {
                canvas.drawLine(x, y, x + (26 - row * 8) * dp, y, stroke)
                x += gap
            }
        }
    }

    private companion object {
        const val SUN_X = 0.76f
    }
}
