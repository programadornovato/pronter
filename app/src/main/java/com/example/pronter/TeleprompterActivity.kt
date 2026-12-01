package com.example.pronter

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Pantalla del teleprompter: muestra el texto grande y deja que cada
 * pulsación del "shutter" (control Bluetooth de cámara, que normalmente
 * envía teclas de volumen/cámara/media) avance una línea a la vez.
 * La línea actual queda marcada con una franja amarilla muy leve,
 * como un marcador resaltador, que cubre todo el ancho de la línea.
 */
class TeleprompterActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_FONT_INDEX = "extra_font_index"
        const val EXTRA_FONT_SIZE = "extra_font_size"
        private const val MOVE_ANIM_MS = 220L
        // Ventana para considerar dos pulsaciones del shutter como "doble".
        private const val DOUBLE_PRESS_MS = 350L
    }

    private lateinit var scrollView: ScrollView
    private lateinit var textView: TextView
    private lateinit var lineIndicator: TextView
    private lateinit var lineHighlight: View
    private lateinit var buttonPanel: View
    private lateinit var topPanel: View

    private var panelVisible = false
    private var topPanelVisible = false

    private var currentLine = 0
    private var totalLines = 0
    private var lineHeightPx = 0

    // Momento de la última pulsación del shutter, para detectar doble pulsación.
    private var lastShutterEventTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Evita que la pantalla se apague mientras se usa como teleprompter.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_teleprompter)
        hideSystemBars()

        scrollView = findViewById(R.id.teleprompterScroll)
        textView = findViewById(R.id.teleprompterText)
        lineIndicator = findViewById(R.id.textLineIndicator)
        lineHighlight = findViewById(R.id.lineHighlight)
        buttonPanel = findViewById(R.id.buttonPanel)
        topPanel = findViewById(R.id.topPanel)

        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val fontIndex = intent.getIntExtra(EXTRA_FONT_INDEX, 0)
        val fontSize = intent.getIntExtra(EXTRA_FONT_SIZE, 32)

        textView.typeface = FontCatalog.get(fontIndex)
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize.toFloat())
        textView.text = text.ifBlank { getString(R.string.teleprompter_empty_hint) }

        findViewById<Button>(R.id.buttonBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.buttonRotate).setOnClickListener { toggleOrientation() }
        findViewById<Button>(R.id.buttonUp).setOnClickListener { moveLine(-1) }
        findViewById<Button>(R.id.buttonDown).setOnClickListener { moveLine(1) }
        // Manija inferior: arrastrar hacia arriba muestra el panel ▲▼.
        setupDragHandle(R.id.dragHandleArea, showOnDragDown = false) { visible ->
            setPanelVisible(visible)
        }
        // Manija superior: arrastrar hacia abajo muestra volver / x/x / girar.
        setupDragHandle(R.id.topDragHandleArea, showOnDragDown = true) { visible ->
            setTopPanelVisible(visible)
        }

        // Espera a que el TextView tenga su Layout calculado para medir
        // la altura real de una línea con esta fuente y tamaño.
        textView.post { setupLineMetrics() }

        val tapDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                val layout = textView.layout ?: return false
                if (totalLines == 0) return false
                val y = (e.y + scrollView.scrollY - textView.paddingTop).toInt()
                val tappedLine = layout.getLineForVertical(y).coerceIn(0, (totalLines - 1).coerceAtLeast(0))
                currentLine = tappedLine
                scrollView.smoothScrollTo(0, layout.getLineTop(currentLine))
                positionHighlight(animate = true)
                updateIndicator()
                return true
            }
        })
        scrollView.setOnTouchListener { _, event ->
            tapDetector.onTouchEvent(event)
            false
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Vuelve a ocultar la barra de navegación (atrás / inicio / apps
        // recientes) y la barra de estado cada vez que la pantalla recupera
        // el foco, por si el sistema las mostró temporalmente.
        if (hasFocus) hideSystemBars()
    }

    /** Oculta los botones de navegación y la barra de estado (modo inmersivo). */
    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun setupLineMetrics() {
        val layout = textView.layout ?: return
        totalLines = layout.lineCount

        val paint: Paint = textView.paint
        val fm = paint.fontMetricsInt
        lineHeightPx = fm.descent - fm.ascent + fm.leading
        if (lineHeightPx <= 0) lineHeightPx = textView.lineHeight

        // La franja de marcador cubre el alto exacto de una línea de texto.
        val highlightParams = lineHighlight.layoutParams
        highlightParams.height = lineHeightPx
        lineHighlight.layoutParams = highlightParams

        currentLine = 0
        positionHighlight(animate = false)
        updateIndicator()
    }

    /**
     * Gestiona una pulsación del "shutter": una pulsación avanza una línea;
     * dos pulsaciones rápidas retroceden una línea (se deshace el avance de
     * la primera pulsación y se baja una línea más).
     */
    private fun onShutterPressed() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastShutterEventTime <= DOUBLE_PRESS_MS) {
            moveLine(-2)
            lastShutterEventTime = 0L
        } else {
            moveLine(1)
            lastShutterEventTime = now
        }
    }

    /** Avanza (delta > 0) o retrocede (delta < 0) exactamente una línea. */
    private fun moveLine(delta: Int) {
        val layout = textView.layout ?: return
        if (totalLines == 0) totalLines = layout.lineCount
        val maxLine = (totalLines - 1).coerceAtLeast(0)
        currentLine = (currentLine + delta).coerceIn(0, maxLine)
        scrollView.smoothScrollTo(0, layout.getLineTop(currentLine))
        positionHighlight(animate = true)
        updateIndicator()
    }

    /**
     * Configura una "manija" (la línea corta junto a un panel oculto).
     * [showOnDragDown] indica hacia dónde hay que arrastrar para mostrar el
     * panel: la manija inferior se abre arrastrando hacia arriba y la superior
     * arrastrando hacia abajo. Un toque simple alterna mostrar / ocultar.
     * [onToggle] recibe el nuevo estado (true = visible).
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun setupDragHandle(
        handleId: Int,
        showOnDragDown: Boolean,
        onToggle: (Boolean) -> Unit
    ) {
        val handle = findViewById<View>(handleId)
        val threshold = resources.displayMetrics.density * 16f
        var downY = 0f
        var handled = false
        var visible = false
        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    handled = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - downY
                    val showDir = if (showOnDragDown) dy >= threshold else dy <= -threshold
                    val hideDir = if (showOnDragDown) dy <= -threshold else dy >= threshold
                    if (!handled && showDir) {
                        handled = true
                        visible = true
                        onToggle(true)
                    } else if (!handled && hideDir) {
                        handled = true
                        visible = false
                        onToggle(false)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!handled) {
                        v.performClick()
                        visible = !visible
                        onToggle(visible)
                    }
                    true
                }
                else -> false
            }
        }
    }

    /** Muestra u oculta el panel de botones ▲▼ con la animación del layout. */
    private fun setPanelVisible(visible: Boolean) {
        if (visible == panelVisible) return
        panelVisible = visible
        buttonPanel.visibility = if (visible) View.VISIBLE else View.GONE
    }

    /** Muestra u oculta el panel superior (volver / x/x / girar). */
    private fun setTopPanelVisible(visible: Boolean) {
        if (visible == topPanelVisible) return
        topPanelVisible = visible
        topPanel.visibility = if (visible) View.VISIBLE else View.GONE
    }

    /** Alterna entre vertical y horizontal. */
    private fun toggleOrientation() {
        val isLandscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
    }

    /**
     * La actividad no se recrea al girar (configChanges en el manifest), pero
     * el ancho cambia y el texto se reparte en otras líneas. Se recalcula la
     * línea actual a partir del carácter donde empezaba, para no perder el sitio.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        val offset = textView.layout
            ?.takeIf { currentLine < it.lineCount }
            ?.getLineStart(currentLine) ?: 0
        super.onConfigurationChanged(newConfig)
        hideSystemBars()
        textView.post {
            val layout = textView.layout ?: return@post
            totalLines = layout.lineCount
            currentLine = layout.getLineForOffset(offset)
                .coerceIn(0, (totalLines - 1).coerceAtLeast(0))
            scrollView.scrollTo(0, layout.getLineTop(currentLine))
            positionHighlight(animate = false)
            updateIndicator()
        }
    }

    /** Mueve la franja amarilla para que quede centrada sobre la línea actual. */
    private fun positionHighlight(animate: Boolean) {
        val layout = textView.layout ?: return
        // Centro vertical real de los glifos de la línea (respecto a la
        // línea base y las métricas de la fuente), teniendo en cuenta el
        // padding superior del TextView. Así la franja queda centrada sobre
        // el texto y no pegada al borde superior de la caja de línea.
        val fm = textView.paint.fontMetrics
        val baseline = textView.paddingTop + layout.getLineBaseline(currentLine)
        val glyphCenter = baseline + (fm.ascent + fm.descent) / 2f
        val targetY = glyphCenter - lineHeightPx / 2f
        if (animate) {
            lineHighlight.animate().translationY(targetY).setDuration(MOVE_ANIM_MS).start()
        } else {
            lineHighlight.animate().cancel()
            lineHighlight.translationY = targetY
        }
    }

    private fun updateIndicator() {
        lineIndicator.text = getString(
            R.string.teleprompter_line_indicator,
            currentLine + 1,
            totalLines.coerceAtLeast(1)
        )
    }

    /**
     * Intercepta las teclas que emulan la mayoría de los controles
     * "shutter" Bluetooth para cámara/selfies antes de que el sistema
     * las use (por ejemplo, para subir el volumen).
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_CAMERA,
                KeyEvent.KEYCODE_FOCUS,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_HEADSETHOOK,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_PAGE_DOWN,
                KeyEvent.KEYCODE_ENTER -> {
                    // repeatCount > 0 = tecla mantenida: avanza sin contar
                    // como doble pulsación.
                    if (event.repeatCount == 0) onShutterPressed() else moveLine(1)
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_PAGE_UP -> {
                    moveLine(-1)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
