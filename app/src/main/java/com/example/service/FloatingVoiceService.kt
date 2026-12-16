package com.example.service

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.AlawniApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingVoiceService : Service() {

    companion object {
        private const val CHANNEL_ID = "alawni_floating_voice_channel"
        private const val NOTIFICATION_ID = 1042
        const val ACTION_START = "com.example.action.START_FLOATING"
        const val ACTION_STOP = "com.example.action.STOP_FLOATING"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, FloatingVoiceService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingVoiceService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private var orbView: FloatingOrbView? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var quickPanelView: LinearLayout? = null
    private var quickPanelStatusText: TextView? = null
    private var quickPanelLastCmdText: TextView? = null

    private val app: AlawniApplication
        get() = application as AlawniApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfSafely()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelfSafely()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        _isRunning.value = true
        serviceScope.launch { app.settingsRepository.setFloatingButtonEnabled(true) }

        attachFloatingOrbIfNeeded()
        observeCoordinatorState()

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        removeQuickPanel()
        orbView?.let {
            it.stopAnimations()
            runCatching { windowManager.removeView(it) }
        }
        orbView = null
        serviceScope.cancel()
    }

    private fun stopSelfSafely() {
        app.audioCaptureManager.stopAndReleaseOnly()
        _isRunning.value = false
        serviceScope.launch { app.settingsRepository.setFloatingButtonEnabled(false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun observeCoordinatorState() {
        serviceScope.launch {
            app.voiceCoordinator.uiSnapshot.collectLatest { snapshot ->
                orbView?.updateVoiceState(snapshot.state)
                quickPanelStatusText?.text = "State: ${snapshot.state.name} • ${snapshot.statusDetail}"
                quickPanelLastCmdText?.text = if (snapshot.lastRecognizedText.isBlank()) {
                    "Last command: None yet"
                } else {
                    "Last: \"${snapshot.lastRecognizedText}\""
                }
            }
        }
        serviceScope.launch {
            app.voiceCoordinator.amplitude.collectLatest { amp ->
                orbView?.updateAmplitude(amp)
            }
        }
    }

    private fun attachFloatingOrbIfNeeded() {
        if (orbView != null) return

        val orbSizePx = dpToPx(60)
        val params = WindowManager.LayoutParams(
            orbSizePx,
            orbSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(16)
            y = resources.displayMetrics.heightPixels / 3
        }

        val view = FloatingOrbView(this).apply {
            contentDescription = "ALAWNI VOICE Floating Microphone"
        }

        attachTouchHandler(view, params)
        orbParams = params
        orbView = view
        windowManager.addView(view, params)
    }

    private fun attachTouchHandler(view: FloatingOrbView, params: WindowManager.LayoutParams) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val handler = Handler(Looper.getMainLooper())
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var longPressed = false

        val longPressRunnable = Runnable {
            longPressed = true
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            toggleQuickPanel()
        }

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    longPressed = false
                    handler.postDelayed(longPressRunnable, 520L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (!moved && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        moved = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                    if (moved) {
                        val metrics = resources.displayMetrics
                        params.x = (initialX + dx).coerceIn(0, metrics.widthPixels - view.width)
                        params.y = (initialY + dy).coerceIn(dpToPx(24), metrics.heightPixels - view.height - dpToPx(24))
                        runCatching { windowManager.updateViewLayout(view, params) }
                        if (quickPanelView != null) {
                            removeQuickPanel()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (!moved && !longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        removeQuickPanel()
                        app.voiceCoordinator.onVoiceTriggerTapped()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleQuickPanel() {
        if (quickPanelView != null) {
            removeQuickPanel()
            return
        }
        val currentOrb = orbParams ?: return
        val metrics = resources.displayMetrics

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dpToPx(14)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F20B132B"))
                cornerRadius = dpToPx(18).toFloat()
                setStroke(dpToPx(1), Color.parseColor("#10B981"))
            }
        }

        val title = TextView(this).apply {
            text = "ALAWNI VOICE • Quick Panel"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, 0, 0, dpToPx(4))
        }
        val statusTxt = TextView(this).apply {
            val snap = app.voiceCoordinator.uiSnapshot.value
            text = "State: ${snap.state.name} • ${snap.statusDetail}"
            setTextColor(Color.parseColor("#38BDF8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, 0, dpToPx(4))
        }
        val lastCmdTxt = TextView(this).apply {
            val snap = app.voiceCoordinator.uiSnapshot.value
            text = if (snap.lastRecognizedText.isBlank()) "Last command: None yet"
            else "Last: \"${snap.lastRecognizedText}\""
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, 0, dpToPx(10))
        }
        quickPanelStatusText = statusTxt
        quickPanelLastCmdText = lastCmdTxt

        panel.addView(title)
        panel.addView(statusTxt)
        panel.addView(lastCmdTxt)

        panel.addView(makePanelButton("Open App Dashboard", "#10B981") {
            removeQuickPanel()
            val launch = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(launch)
        })
        panel.addView(makePanelButton("Unload Model (Free RAM)", "#1E293B") {
            serviceScope.launch {
                app.moonshineEngine.unloadModel()
                quickPanelStatusText?.text = "Model unloaded from RAM"
            }
        })
        panel.addView(makePanelButton("Hide Floating Button", "#7F1D1D") {
            removeQuickPanel()
            stopSelfSafely()
        })
        panel.addView(makePanelButton("Close Panel", "#0F172A") {
            removeQuickPanel()
        })

        val panelWidth = dpToPx(240)
        val panelParams = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (currentOrb.x + dpToPx(68)).coerceAtMost(metrics.widthPixels - panelWidth - dpToPx(12))
                .coerceAtLeast(dpToPx(12))
            y = currentOrb.y.coerceIn(dpToPx(32), metrics.heightPixels - dpToPx(280))
        }

        quickPanelView = panel
        windowManager.addView(panel, panelParams)
    }

    private fun makePanelButton(label: String, bgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            minHeight = dpToPx(48)
            val hPad = dpToPx(12)
            setPadding(hPad, dpToPx(8), hPad, dpToPx(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dpToPx(12).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dpToPx(6)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun removeQuickPanel() {
        quickPanelView?.let { runCatching { windowManager.removeView(it) } }
        quickPanelView = null
        quickPanelStatusText = null
        quickPanelLastCmdText = null
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingVoiceService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
}

private class FloatingOrbView(context: Context) : View(context) {

    private val darkNavy = Color.parseColor("#0B132B")
    private val emerald = Color.parseColor("#10B981")
    private val blueAccent = Color.parseColor("#38BDF8")
    private val errorRed = Color.parseColor("#EF4444")

    private var state: VoiceAssistantState = VoiceAssistantState.IDLE
    private var amplitude: Float = 0f
    private var animFraction: Float = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val arcRect = RectF()

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1100L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            animFraction = it.animatedValue as Float
            invalidate()
        }
    }

    fun updateVoiceState(newState: VoiceAssistantState) {
        if (state == newState) return
        state = newState
        when (newState) {
            VoiceAssistantState.LISTENING,
            VoiceAssistantState.PROCESSING,
            VoiceAssistantState.EXECUTING -> if (!animator.isRunning) animator.start()
            VoiceAssistantState.IDLE,
            VoiceAssistantState.SUCCESS,
            VoiceAssistantState.ERROR -> {
                animator.cancel()
                animFraction = 0f
                invalidate()
            }
        }
    }

    fun updateAmplitude(amp: Float) {
        if (state == VoiceAssistantState.LISTENING) {
            amplitude = amp.coerceIn(0f, 1f)
            invalidate()
        }
    }

    fun stopAnimations() {
        animator.cancel()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val maxR = minOf(width, height) / 2f - 4f

        // Outer halo during listening
        if (state == VoiceAssistantState.LISTENING) {
            val haloR = maxR * (0.86f + 0.14f * amplitude)
            bgPaint.color = Color.argb(90, 16, 185, 129)
            canvas.drawCircle(cx, cy, haloR, bgPaint)
        }

        // Core fill
        val coreRadius = maxR * 0.84f
        bgPaint.color = when (state) {
            VoiceAssistantState.LISTENING -> Color.parseColor("#064E3B")
            VoiceAssistantState.SUCCESS -> Color.parseColor("#065F46")
            VoiceAssistantState.ERROR -> Color.parseColor("#7F1D1D")
            else -> darkNavy
        }
        canvas.drawCircle(cx, cy, coreRadius, bgPaint)

        // Outer ring
        val strokeW = maxR * 0.10f
        ringPaint.strokeWidth = strokeW
        when (state) {
            VoiceAssistantState.IDLE -> {
                ringPaint.color = emerald
                canvas.drawCircle(cx, cy, coreRadius, ringPaint)
            }
            VoiceAssistantState.LISTENING -> {
                ringPaint.color = emerald
                canvas.drawCircle(cx, cy, coreRadius, ringPaint)
            }
            VoiceAssistantState.PROCESSING,
            VoiceAssistantState.EXECUTING -> {
                ringPaint.color = Color.argb(70, 56, 189, 248)
                canvas.drawCircle(cx, cy, coreRadius, ringPaint)
                ringPaint.color = blueAccent
                arcRect.set(cx - coreRadius, cy - coreRadius, cx + coreRadius, cy + coreRadius)
                val sweep = if (state == VoiceAssistantState.PROCESSING) 110f else 180f
                canvas.drawArc(arcRect, animFraction * 360f, sweep, false, ringPaint)
            }
            VoiceAssistantState.SUCCESS -> {
                ringPaint.color = emerald
                canvas.drawCircle(cx, cy, coreRadius, ringPaint)
            }
            VoiceAssistantState.ERROR -> {
                ringPaint.color = errorRed
                canvas.drawCircle(cx, cy, coreRadius, ringPaint)
            }
        }

        // Center glyph
        iconPaint.strokeWidth = maxR * 0.085f
        when (state) {
            VoiceAssistantState.SUCCESS -> {
                val r = coreRadius * 0.34f
                canvas.drawLine(cx - r * 0.8f, cy, cx - r * 0.15f, cy + r * 0.65f, iconPaint)
                canvas.drawLine(cx - r * 0.15f, cy + r * 0.65f, cx + r * 0.9f, cy - r * 0.55f, iconPaint)
            }
            VoiceAssistantState.ERROR -> {
                val r = coreRadius * 0.28f
                canvas.drawLine(cx - r, cy - r, cx + r, cy + r, iconPaint)
                canvas.drawLine(cx + r, cy - r, cx - r, cy + r, iconPaint)
            }
            VoiceAssistantState.LISTENING -> {
                // Animated equalizer bars
                val barSpacing = coreRadius * 0.24f
                val heights = floatArrayOf(
                    0.25f + 0.35f * amplitude,
                    0.45f + 0.40f * ((animFraction + amplitude) % 1f),
                    0.25f + 0.35f * amplitude
                )
                for (i in -1..1) {
                    val x = cx + i * barSpacing
                    val h = coreRadius * heights[i + 1]
                    canvas.drawLine(x, cy - h, x, cy + h, iconPaint)
                }
            }
            else -> {
                // Crisp microphone glyph
                val capW = coreRadius * 0.20f
                val capH = coreRadius * 0.36f
                val capRect = RectF(cx - capW, cy - capH * 1.05f, cx + capW, cy + capH * 0.35f)
                canvas.drawRoundRect(capRect, capW, capW, iconFillPaint)
                val arcR = coreRadius * 0.34f
                arcRect.set(cx - arcR, cy - arcR * 0.7f, cx + arcR, cy + arcR * 0.95f)
                canvas.drawArc(arcRect, 0f, 180f, false, iconPaint)
                canvas.drawLine(cx, cy + arcR * 0.95f, cx, cy + coreRadius * 0.55f, iconPaint)
                canvas.drawLine(
                    cx - coreRadius * 0.22f,
                    cy + coreRadius * 0.55f,
                    cx + coreRadius * 0.22f,
                    cy + coreRadius * 0.55f,
                    iconPaint
                )
            }
        }
    }
}
