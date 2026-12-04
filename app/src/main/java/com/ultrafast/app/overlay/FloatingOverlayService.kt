package com.ultrafast.app.overlay

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.ultrafast.app.core.FloatingState
import com.ultrafast.app.core.StateStore
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var buttonView: TextView? = null
    private var buttonParams: WindowManager.LayoutParams? = null
    private var menuView: LinearLayout? = null
    private var menuParams: WindowManager.LayoutParams? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        StateStore.load(this)
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        createFloatingButton()
        refreshButtonState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        StateStore.load(this)
        val st = StateStore.getState()
        if (!st.floatingButtonOn || !Settings.canDrawOverlays(this)) {
            removeMenu()
            stopSelf()
            return START_NOT_STICKY
        }
        if (buttonView == null) createFloatingButton()
        refreshButtonState()
        if (menuView != null) rebuildMenu()
        return START_STICKY
    }

    private fun resolveState(): FloatingState {
        val st = StateStore.getState()
        return when {
            st.activeErrorCode != null || !Settings.canDrawOverlays(this) -> FloatingState.FIX
            st.tripActive -> FloatingState.TRIP
            st.monitorModeOn -> FloatingState.MONITOR
            st.goToModeOn -> FloatingState.GO_TO
            st.boostModeOn -> FloatingState.BOOST
            else -> FloatingState.LIVE
        }
    }

    private fun refreshButtonState() {
        val tv = buttonView ?: return
        val state = resolveState()
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 48f
        }
        when (state) {
            FloatingState.FIX -> {
                tv.text = "FIX"
                bg.setColor(Color.parseColor("#DC2626"))
                bg.setStroke(4, Color.parseColor("#FCA5A5"))
            }
            FloatingState.TRIP -> {
                tv.text = "TRIP"
                bg.setColor(Color.parseColor("#A1887F"))
                bg.setStroke(4, Color.parseColor("#EFEBE9"))
            }
            FloatingState.MONITOR -> {
                tv.text = "MONITOR"
                bg.setColor(Color.parseColor("#EA580C"))
                bg.setStroke(4, Color.parseColor("#FED7AA"))
            }
            FloatingState.GO_TO -> {
                tv.text = "GO TO"
                bg.setColor(Color.parseColor("#38BDF8"))
                bg.setStroke(4, Color.parseColor("#E0F2FE"))
            }
            FloatingState.LIVE -> {
                tv.text = "LIVE"
                bg.setColor(Color.parseColor("#16A34A"))
                bg.setStroke(0, Color.TRANSPARENT)
            }
            FloatingState.BOOST -> {
                tv.text = "BOOST"
                bg.setColor(Color.parseColor("#16A34A"))
                bg.setStroke(6, Color.parseColor("#F97316"))
            }
        }
        tv.background = bg
    }

    private fun openFixShortcut() {
        val code = StateStore.getState().activeErrorCode
        val intent = when {
            !Settings.canDrawOverlays(this) || code == "OVERLAY" ->
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            code == "ACCESSIBILITY" ->
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            code == "NOTIFICATION" ->
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            code == "USAGE" ->
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            else ->
                Intent(Settings.ACTION_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    private fun createFloatingButton() {
        val typeFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            typeFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 260
        }

        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(32, 22, 32, 22)
            setOnTouchListener { _, event -> handleTouch(event) }
        }

        buttonParams = params
        buttonView = tv
        windowManager.addView(tv, params)
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        val params = buttonParams ?: return false
        val tv = buttonView ?: return false
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val topMargin = (80 * metrics.density).toInt()
        val bottomMargin = (110 * metrics.density).toInt()
        val edgePad = (16 * metrics.density).toInt()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = params.x
                startY = params.y
                moved = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - downRawX).toInt()
                val dy = (event.rawY - downRawY).toInt()
                if (abs(dx) > 10 || abs(dy) > 10) moved = true
                val maxY = (screenH - bottomMargin - tv.height).coerceAtLeast(topMargin)
                params.x = (startX + dx).coerceIn(edgePad, (screenW - tv.width - edgePad).coerceAtLeast(edgePad))
                params.y = (startY + dy).coerceIn(topMargin, maxY)
                windowManager.updateViewLayout(tv, params)
                if (menuView != null) positionMenuBelowButton()
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!moved) {
                    onButtonSingleTap()
                } else {
                    val centerX = params.x + (tv.width / 2)
                    params.x = if (centerX < screenW / 2) {
                        edgePad
                    } else {
                        (screenW - tv.width - edgePad).coerceAtLeast(edgePad)
                    }
                    val maxY = (screenH - bottomMargin - tv.height).coerceAtLeast(topMargin)
                    params.y = params.y.coerceIn(topMargin, maxY)
                    windowManager.updateViewLayout(tv, params)
                    if (menuView != null) positionMenuBelowButton()
                }
                return true
            }
        }
        return false
    }

    private fun onButtonSingleTap() {
        if (resolveState() == FloatingState.FIX) {
            openFixShortcut()
            return
        }
        if (menuView == null) {
            showMenuBelowButton()
        } else {
            removeMenu()
        }
    }

    private fun showMenuBelowButton() {
        removeMenu()
        val typeFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            typeFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(24, 20, 24, 20)
        }
        menuParams = params
        menuView = box
        rebuildMenu()
        windowManager.addView(box, params)
        positionMenuBelowButton()
    }

    private fun rebuildMenu() {
        val box = menuView ?: return
        box.removeAllViews()
        val st = StateStore.getState()

        val swMaster = SwitchMaterial(this).apply {
            text = "Master"
            setTextColor(Color.WHITE)
            isChecked = st.masterSwitchOn
            setOnCheckedChangeListener { _, checked ->
                StateStore.updateState(this@FloatingOverlayService) { it.copy(masterSwitchOn = checked) }
                refreshButtonState()
            }
        }
        box.addView(swMaster)

        if (st.tripActive) {
            val btnFinish = Button(this).apply {
                text = "Finish Trip"
                setOnClickListener {
                    StateStore.updateState(this@FloatingOverlayService) { it.copy(tripActive = false) }
                    refreshButtonState()
                    rebuildMenu()
                }
            }
            box.addView(btnFinish)
        }

        if (st.goToModeOn) {
            val btnOffGoTo = Button(this).apply {
                text = "OFF Go-To"
                setOnClickListener {
                    StateStore.updateState(this@FloatingOverlayService) { it.copy(goToModeOn = false) }
                    refreshButtonState()
                    rebuildMenu()
                }
            }
            box.addView(btnOffGoTo)
        }

        if (st.monitorModeOn) {
            val btnOffMonitor = Button(this).apply {
                text = "OFF Monitor"
                setOnClickListener {
                    StateStore.updateState(this@FloatingOverlayService) { it.copy(monitorModeOn = false) }
                    refreshButtonState()
                    rebuildMenu()
                }
            }
            box.addView(btnOffMonitor)
        }
    }

    private fun positionMenuBelowButton() {
        val bParams = buttonParams ?: return
        val tv = buttonView ?: return
        val mParams = menuParams ?: return
        val mView = menuView ?: return
        val metrics = resources.displayMetrics
        val margin = (8 * metrics.density).toInt()
        val maxX = (metrics.widthPixels - (220 * metrics.density).toInt()).coerceAtLeast(margin)
        mParams.x = bParams.x.coerceIn(margin, maxX)
        mParams.y = (bParams.y + tv.height + margin).coerceAtMost(metrics.heightPixels - (260 * metrics.density).toInt())
        runCatching { windowManager.updateViewLayout(mView, mParams) }
    }

    private fun removeMenu() {
        menuView?.let { runCatching { windowManager.removeView(it) } }
        menuView = null
        menuParams = null
    }

    override fun onDestroy() {
        removeMenu()
        buttonView?.let { runCatching { windowManager.removeView(it) } }
        buttonView = null
        super.onDestroy()
    }
}
