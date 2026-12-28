package com.suri.remote

import android.Manifest.permission.*
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.widget.*
import kotlin.math.*

class RemoteActivity : Activity() {
    private val permissions = arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
    private lateinit var link: TerminalLink
    private lateinit var pad: Pad
    private fun allowed() = permissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        pad = Pad()
        link = TerminalLink(this, pad::update)
        setContentView(pad)
        if (!allowed()) requestPermissions(permissions, 1)
    }
    override fun onResume() {
        super.onResume()
        if (allowed()) link.start() else pad.update("SIN PERMISO", null)
    }
    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, names, results)
        if (allowed() && hasWindowFocus()) link.start()
    }
    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (focus && allowed()) link.start()
    }
    override fun onStop() {
        pad.cancelRepeat()
        link.stop()
        pad.update("BUSCANDO S3", null)
        super.onStop()
    }

    private inner class Pad : FrameLayout(this@RemoteActivity) {
        private val green = 0xff66ff99.toInt()
        private val dim = 0xff3faf5a.toInt()
        private val ink = 0xff06130c.toInt()
        private val amber = 0xffffc857.toInt()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var unit = 1f
        private var shortcuts = false
        private var terminal: Terminal? = null
        private var state = "BUSCANDO S3"
        private val keys = mutableMapOf<String, TextView>()
        private var held: View? = null
        private val repeat = object : Runnable {
            override fun run() {
                val key = held ?: return
                if (!key.isPressed || terminal == null) return cancelRepeat()
                key.performClick()
                postDelayed(this, 220)
            }
        }
        fun cancelRepeat() {
            removeCallbacks(repeat)
            held = null
        }

        init {
            setBackgroundColor(Color.BLACK)
            setWillNotDraw(false)
        }
        fun update(status: String, data: Terminal?) {
            state = status
            terminal = data
            if (data == null) cancelRepeat()
            keys.forEach { (id, button) ->
                val enabled = data != null || id == "PAGE"
                button.isEnabled = enabled
                button.alpha = if (enabled) 1f else .45f
                if (id == "ECO") button.text = if (data?.eco == true) "ACTIVAR" else "ECO"
            }
            invalidate()
        }

        private fun key(id: String, label: String, desc: String, x: Int, y: Int, w: Int, h: Int, size: Int) {
            val b = TextView(context)
            b.gravity = Gravity.CENTER
            b.typeface = Typeface.create("monospace", Typeface.BOLD)
            b.text = label
            b.contentDescription = desc
            b.includeFontPadding = false
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * unit)
            val solid = id == "KEY,E" || id == "TOOL,DETECTOR"
            b.setTextColor(if (solid) ink else green)
            fun shape(pressed: Boolean) = GradientDrawable().apply {
                cornerRadius = (if (id.startsWith("KEY,") && id != "KEY,M") 40 else 13) * unit
                setColor(if (pressed) 0xff388f56.toInt() else if (solid) green else 0xff0a2116.toInt())
                setStroke(max(1, (2 * unit).roundToInt()), if (solid || pressed) green else dim)
            }
            b.background = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), shape(true))
                addState(intArrayOf(), shape(false))
            }
            b.setOnClickListener {
                if (id == "PAGE") {
                    shortcuts = !shortcuts
                    rebuild()
                } else if (link.send(if (id == "ECO") "ECO," + (if (terminal?.eco == true) "0" else "1") else id)) {
                    b.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
            if (id == "KEY,W" || id == "KEY,S") {
                b.setOnLongClickListener {
                    held = it
                    post(repeat)
                    true
                }
            }
            b.isFocusable = true
            keys[id] = b
            addView(b, LayoutParams((w*unit).roundToInt(), (h*unit).roundToInt()).apply {
                leftMargin = ((this@Pad.width - 480*unit)/2 + (x-w/2f)*unit).roundToInt()
                topMargin = ((this@Pad.height - 480*unit)/2 + (y-h/2f)*unit).roundToInt()
            })
        }
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            unit = min(w,h) / 480f
            post { rebuild() }
        }
        private fun rebuild() {
            cancelRepeat()
            removeAllViews()
            keys.clear()
            if (!shortcuts) {
                key("KEY,W","▲","Arriba",240,138,110,80,40)
                key("KEY,A","◀","Volver",121,232,100,98,40)
                key("KEY,E","OK","Aceptar",240,232,106,94,38)
                key("KEY,D","▶","Abrir",359,232,100,98,40)
                key("KEY,S","▼","Abajo",240,326,110,80,40)
            } else {
                key("TOOL,DETECTOR","RADAR","Abrir radar",240,146,268,78,32)
                key("TOOL,MAP","MAP","Mapa pendiente",158,234,148,76,30)
                key("TOOL,PRS","PRS","PRS pendiente",322,234,148,76,30)
                key("ECO","ECO","Alternar reposo de pantalla",240,322,230,76,28)
            }
            key("KEY,M","MENÚ","Menú del terminal",177,404,115,62,24)
            key("PAGE",if (shortcuts) "MANDO" else "ATAJOS","Cambiar panel",306,404,128,62,24)
            update(state, terminal)
        }
        override fun onDraw(c: Canvas) {
            c.save()
            c.translate((this@Pad.width - 480*unit)/2, (height - 480*unit)/2)
            c.scale(unit, unit)
            paint.strokeWidth = 2f
            for (i in 0 until 60) {
                val angle = i * Math.PI / 30
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                val radius = if (i%5==0) 220 else 227
                paint.color = if (i%5==0) dim else 0xff1d5532.toInt()
                c.drawLine(240+dx*radius,240+dy*radius,240+dx*232,240+dy*232,paint)
            }
            paint.typeface = Typeface.create("monospace", Typeface.BOLD)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 21f
            paint.color = if (terminal == null) amber else green
            val top = if (terminal == null) state else if (terminal?.eco == true) "S3 · ECO" else "S3 · EN LÍNEA"
            c.drawText(top,240f,53f,paint)
            paint.color = dim
            paint.textSize = 24f
            c.drawText(terminal?.label ?: "SURIOS",240f,83f,paint)
            c.restore()
        }
    }
}
