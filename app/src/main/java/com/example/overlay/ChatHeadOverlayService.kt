package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.data.AppPreferencesStore
import com.example.data.AskMode
import com.example.data.DefaultProfs
import com.example.data.GeminiTutorEngine
import com.example.data.LocalAppSettings
import com.example.data.MessageDoc
import com.example.data.ProfDoc
import com.example.data.ProfPrompts
import com.example.data.ProfRepository
import com.example.data.ProtocolParser
import com.example.data.SessionDoc
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.ProfTheme
import com.example.ui.theme.StatusAgain
import com.example.ui.theme.StatusEasy
import com.example.ui.theme.contrastOnAccent
import com.example.ui.theme.resolveAccentColor
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private const val TAG = "ChatHeadOverlayService"
private const val CHANNEL_ID = "prof_chat_bubbles_channel"
private const val NOTIFICATION_ID = 4401

/**
 * Custom Lifecycle/SavedState/ViewModelStore owner so Jetpack Compose runs smoothly inside a Service overlay.
 */
private class OverlayViewTreeOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun onCreate() {
        savedStateRegistryController.performRestore(Bundle())
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

private class BackAwareFrameLayout(
    context: Context,
    private val onBackPressed: () -> Unit,
    private val onOutsideTouch: () -> Unit
) : FrameLayout(context) {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onOutsideTouch()
            return true
        }
        return super.onTouchEvent(event)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatHeadOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefsStore: AppPreferencesStore
    private lateinit var repository: ProfRepository
    private val engine = GeminiTutorEngine()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val treeOwner = OverlayViewTreeOwner()

    private var bubbleView: FrameLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var dismissView: ComposeView? = null
    private var dismissParams: WindowManager.LayoutParams? = null
    private var miniWindowContainer: BackAwareFrameLayout? = null
    private var miniWindowParams: WindowManager.LayoutParams? = null
    private var miniWindowLayoutListener: ViewTreeObserver.OnGlobalLayoutListener? = null
    private val _overlayImeOverlapPx = MutableStateFlow(0)
    private val _overlayStatusTopPx = MutableStateFlow(0)

    private var snapAnimator: ValueAnimator? = null
    private var isExpanded = false
    private var isAppInForeground = false
    private var isDismissHovered = MutableStateFlow(false)

    private val _activeSessionId = MutableStateFlow<String?>(null)
    private val _draftProfId = MutableStateFlow("dev")
    private val _streamingMessageId = MutableStateFlow<String?>(null)
    private val _streamingText = MutableStateFlow<String?>(null)
    private val _isStreaming = MutableStateFlow(false)
    private var streamingJob: Job? = null

    private lateinit var localSettings: StateFlow<LocalAppSettings>
    private lateinit var sessions: StateFlow<List<SessionDoc>>
    private lateinit var customProfs: StateFlow<List<ProfDoc>>
    private lateinit var activeMessages: StateFlow<List<MessageDoc>>

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!OverlayPermissionHelper.canDrawOverlays(this)) {
            Log.w(TAG, "Missing SYSTEM_ALERT_WINDOW permission; stopping overlay service.")
            stopSelf()
            return
        }
        if (Firebase.auth.currentUser == null) {
            Log.w(TAG, "User signed out; stopping overlay service.")
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefsStore = AppPreferencesStore(applicationContext)
        repository = ProfRepository(applicationContext)
        treeOwner.onCreate()

        startOverlayForeground()
        bindFlows()
        attachBubbleView()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.hasExtra(EXTRA_APP_FOREGROUND) == true) {
            isAppInForeground = intent.getBooleanExtra(EXTRA_APP_FOREGROUND, false)
        }
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    prefsStore.setOverlayBubblesEnabled(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_APP_FOREGROUND -> {
                isAppInForeground = true
                if (isExpanded) collapseMiniWindow()
                bubbleView?.visibility = View.GONE
            }
            ACTION_APP_BACKGROUND -> {
                isAppInForeground = false
                if (!isExpanded) bubbleView?.visibility = View.VISIBLE
            }
            ACTION_EXPAND -> {
                isAppInForeground = false
                intent.getStringExtra(OverlayPermissionHelper.EXTRA_SESSION_ID)?.let { sid ->
                    _activeSessionId.value = sid
                }
                if (bubbleView != null && !isExpanded) showMiniWindow()
            }
            else -> {
                intent?.getStringExtra(OverlayPermissionHelper.EXTRA_SESSION_ID)?.let { sid ->
                    _activeSessionId.value = sid
                }
                bubbleView?.visibility = if (isAppInForeground || isExpanded) View.GONE else View.VISIBLE
            }
        }
        return START_STICKY
    }

    private fun startOverlayForeground() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, ChatHeadOverlayService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.overlay_action_open), openPending)
            .addAction(0, getString(R.string.overlay_action_close), stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun bindFlows() {
        localSettings = prefsStore.settings
            .catch { emit(LocalAppSettings()) }
            .stateIn(serviceScope, SharingStarted.Eagerly, LocalAppSettings())

        sessions = repository.observeSessions()
            .catch {
                Log.w(TAG, "Overlay sessions observer failed", it)
                emit(emptyList())
            }
            .stateIn(serviceScope, SharingStarted.Eagerly, emptyList())

        customProfs = repository.observeCustomProfs()
            .catch { emit(emptyList()) }
            .stateIn(serviceScope, SharingStarted.Eagerly, emptyList())

        activeMessages = _activeSessionId
            .flatMapLatest { sid ->
                if (sid.isNullOrBlank()) flowOf(emptyList())
                else flow {
                    emit(emptyList())
                    emitAll(repository.observeMessages(sid).catch { emit(emptyList()) })
                }
            }
            .stateIn(serviceScope, SharingStarted.Eagerly, emptyList())

        // Keep active session seeded from DataStore or latest session
        serviceScope.launch {
            localSettings.collect { settings ->
                if (_activeSessionId.value == null && !settings.activeSessionId.isNullOrBlank()) {
                    _activeSessionId.value = settings.activeSessionId
                }
            }
        }
        serviceScope.launch {
            sessions.collect { list ->
                if (_activeSessionId.value == null && list.isNotEmpty()) {
                    val first = list.firstOrNull { !it.archived } ?: list.first()
                    _activeSessionId.value = first.id
                }
            }
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun screenWidthPx(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            resources.displayMetrics.widthPixels
        }

    private fun screenHeightPx(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            resources.displayMetrics.heightPixels
        }

    private fun attachTreeOwners(view: View) {
        view.setViewTreeLifecycleOwner(treeOwner)
        view.setViewTreeSavedStateRegistryOwner(treeOwner)
        view.setViewTreeViewModelStoreOwner(treeOwner)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubbleView() {
        val dm = resources.displayMetrics
        val bubblePx = dpToPx(58)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - bubblePx - dpToPx(8)
            y = (dm.heightPixels * 0.25f).toInt()
        }
        bubbleParams = params

        val container = FrameLayout(this)
        attachTreeOwners(container)

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by localSettings.collectAsState()
                val sessionList by sessions.collectAsState()
                val customList by customProfs.collectAsState()
                val activeSid by _activeSessionId.collectAsState()
                val streaming by _isStreaming.collectAsState()

                val allProfs = remember(customList) { DefaultProfs.mergeWithCustom(customList) }
                val pinnedList = remember(sessionList, settings.pinnedSessionIds, activeSid) {
                    val nonEmpty = sessionList.filter { s ->
                        !s.archived && !(s.title.isBlank() || s.title == "New session")
                    }
                    val byId = nonEmpty.associateBy { it.id }
                    val ordered = settings.pinnedSessionIds.mapNotNull { byId[it] }.toMutableList()
                    if (activeSid != null && ordered.none { it.id == activeSid }) {
                        byId[activeSid]?.let { ordered.add(it) }
                    }
                    if (ordered.isEmpty()) ordered.addAll(nonEmpty.take(3))
                    ordered
                }
                val draftProf by _draftProfId.collectAsState()
                val activeSession = pinnedList.firstOrNull { it.id == activeSid } ?: pinnedList.lastOrNull()
                val activeProf = allProfs.firstOrNull {
                    it.id.equals(activeSession?.profId ?: draftProf, ignoreCase = true)
                } ?: allProfs.first()

                ProfTheme(
                    themeMode = settings.cachedThemeMode,
                    fontChoice = settings.fontChoice
                ) {
                    val palette = com.example.ui.theme.ProfColors.current
                    val context = LocalContext.current
                    val accent = remember(settings, activeProf) {
                        resolveAccentColor(
                            context = context,
                            isDark = settings.cachedThemeMode != com.example.data.ProfThemeMode.LIGHT,
                            accentMode = settings.accentMode,
                            customHex = settings.customAccentHex,
                            activeProfAccentHex = activeProf.accent
                        )
                    }
                    val onAccent = contrastOnAccent(accent)

                    Box(modifier = Modifier.size(62.dp)) {
                        if (pinnedList.size > 1) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(4, 10) }
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(palette.bgSidebar)
                                    .border(2.dp, accent.copy(alpha = 0.65f), CircleShape)
                                    .align(Alignment.Center)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .align(Alignment.Center)
                                .shadow(8.dp, CircleShape)
                                .clip(CircleShape)
                                .background(palette.bgApp)
                                .border(2.5.dp, accent, CircleShape)
                        ) {
                            PersonaAvatar(prof = activeProf, size = 48.dp)
                        }
                        if (pinnedList.size > 1) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                                    .border(1.5.dp, Color.White, CircleShape)
                            ) {
                                Text(
                                    text = "${pinnedList.size}",
                                    color = onAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (streaming) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(StatusEasy)
                                    .border(1.5.dp, Color.White, CircleShape)
                            )
                        }
                    }
                }
            }
        }
        container.addView(composeView)

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        container.setOnTouchListener { _, event ->
            val p = bubbleParams ?: return@setOnTouchListener false
            val screenW = resources.displayMetrics.widthPixels
            val screenH = resources.displayMetrics.heightPixels

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downX = event.rawX
                    downY = event.rawY
                    startX = p.x
                    startY = p.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!moved && hypot(dx, dy) > touchSlop) {
                        moved = true
                        showDismissTarget()
                    }
                    if (moved) {
                        p.x = (startX + dx.toInt()).coerceIn(-dpToPx(6), screenW - dpToPx(56))
                        p.y = (startY + dy.toInt()).coerceIn(dpToPx(24), screenH - dpToPx(72))
                        safeUpdateLayout(container, p)

                        val centerX = p.x + dpToPx(31)
                        val centerY = p.y + dpToPx(31)
                        val targetX = screenW / 2
                        val targetY = screenH - dpToPx(92)
                        isDismissHovered.value = hypot((centerX - targetX).toFloat(), (centerY - targetY).toFloat()) < dpToPx(66)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!moved) {
                        showMiniWindow()
                    } else {
                        val hovered = isDismissHovered.value
                        hideDismissTarget()
                        if (hovered) {
                            serviceScope.launch {
                                prefsStore.setOverlayBubblesEnabled(false)
                                stopSelf()
                            }
                        } else {
                            snapBubbleToEdge(container, p, screenW)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        container.visibility = if (isAppInForeground || isExpanded) View.GONE else View.VISIBLE
        bubbleView = container
        try {
            windowManager.addView(container, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add floating bubble overlay", e)
            stopSelf()
        }
    }

    private fun snapBubbleToEdge(view: View, params: WindowManager.LayoutParams, screenW: Int) {
        val bubbleW = dpToPx(62)
        val margin = dpToPx(6)
        val targetX = if (params.x + bubbleW / 2 >= screenW / 2) {
            screenW - bubbleW - margin
        } else {
            margin
        }
        val fromX = params.x
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(fromX, targetX).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                safeUpdateLayout(view, params)
            }
            start()
        }
    }

    private fun showDismissTarget() {
        if (dismissView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dpToPx(44)
        }
        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val hovered by isDismissHovered.collectAsState()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (hovered) 68.dp else 56.dp)
                        .clip(CircleShape)
                        .background(if (hovered) StatusAgain else Color.Black.copy(alpha = 0.65f))
                        .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Drop here to close bubbles",
                        tint = Color.White,
                        modifier = Modifier.size(if (hovered) 30.dp else 24.dp)
                    )
                }
            }
        }
        attachTreeOwners(view)
        dismissParams = params
        dismissView = view
        try {
            windowManager.addView(view, params)
        } catch (e: Exception) {
            Log.w(TAG, "Could not show dismiss target", e)
        }
    }

    private fun hideDismissTarget() {
        isDismissHovered.value = false
        dismissView?.let { safeRemoveView(it) }
        dismissView = null
        dismissParams = null
    }

    private fun showMiniWindow() {
        if (isExpanded) return
        isExpanded = true

        // Hide the collapsed head while the mini window is open
        bubbleView?.visibility = View.GONE

        // Single focused MATCH_PARENT overlay window holding BOTH the dimmed backdrop and the
        // floating mini chat card. This avoids Android 12+/Nothing OS dual-window touch issues
        // (where a separate FLAG_NOT_FOCUSABLE scrim fails to receive outside taps) and makes
        // 120Hz horizontal/vertical resizing completely jitter-free with zero WindowManager IPC lag.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val frame = BackAwareFrameLayout(
            context = this,
            onBackPressed = { collapseMiniWindow() },
            onOutsideTouch = { collapseMiniWindow() }
        )
        attachTreeOwners(frame)

        // Track keyboard overlap reliably inside TYPE_APPLICATION_OVERLAY using BOTH
        // WindowInsetsCompat.ime() AND getWindowVisibleDisplayFrame(), without double-subtracting
        // when the OS already resized our overlay frame.
        _overlayImeOverlapPx.value = 0
        _overlayStatusTopPx.value = 0
        var lastInsetsImePx = 0
        val tmpVisibleRect = Rect()
        val tmpScreenLoc = IntArray(2)

        fun recomputeKeyboardOverlap() {
            val viewH = frame.height
            if (viewH <= 0) return
            frame.getWindowVisibleDisplayFrame(tmpVisibleRect)
            frame.getLocationOnScreen(tmpScreenLoc)
            val viewBottomOnScreen = tmpScreenLoc[1] + viewH
            val frameOverlapPx = (viewBottomOnScreen - tmpVisibleRect.bottom).coerceAtLeast(0)
            // Also guard against OEMs that don't adjust visibleFrame when keyboard draws on top
            val rawOverlap = maxOf(lastInsetsImePx, frameOverlapPx)
            // Ignore tiny transient navigation-bar/gesture-pill deltas (< 80dp)
            val thresholdPx = dpToPx(80)
            _overlayImeOverlapPx.value = if (rawOverlap >= thresholdPx) rawOverlap else 0
        }

        ViewCompat.setOnApplyWindowInsetsListener(frame) { _, insets ->
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val statusTop = insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()).top
            lastInsetsImePx = imeBottom
            _overlayStatusTopPx.value = statusTop
            recomputeKeyboardOverlap()
            insets
        }

        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            recomputeKeyboardOverlap()
        }
        miniWindowLayoutListener = layoutListener
        frame.viewTreeObserver.addOnGlobalLayoutListener(layoutListener)

        fun removeSingleBubble(sessionId: String) {
            serviceScope.launch {
                val remainingPins = localSettings.value.pinnedSessionIds.filterNot { it == sessionId }
                prefsStore.setPinnedSessionIds(remainingPins)
                if (_activeSessionId.value == sessionId) {
                    val nextActive = remainingPins.lastOrNull()
                        ?: sessions.value.firstOrNull { !it.archived && it.id != sessionId }?.id
                    _activeSessionId.value = nextActive
                    prefsStore.setActiveSessionId(nextActive)
                }
                if (remainingPins.isEmpty()) {
                    collapseMiniWindow()
                }
            }
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by localSettings.collectAsState()
                val sessionList by sessions.collectAsState()
                val customList by customProfs.collectAsState()
                val activeSid by _activeSessionId.collectAsState()
                val draftProf by _draftProfId.collectAsState()
                val messages by activeMessages.collectAsState()
                val streaming by _isStreaming.collectAsState()
                val streamMsgId by _streamingMessageId.collectAsState()
                val streamText by _streamingText.collectAsState()
                val overlayImeOverlapPx by _overlayImeOverlapPx.collectAsState()
                val overlayStatusTopPx by _overlayStatusTopPx.collectAsState()

                val allProfs = remember(customList) { DefaultProfs.mergeWithCustom(customList) }
                val activeSession = sessionList.firstOrNull { it.id == activeSid }
                val activeProf = allProfs.firstOrNull {
                    it.id.equals(activeSession?.profId ?: draftProf, ignoreCase = true)
                } ?: allProfs.first()
                val context = LocalContext.current
                val density = LocalDensity.current
                val accent = remember(settings, activeProf) {
                    resolveAccentColor(
                        context = context,
                        isDark = settings.cachedThemeMode != com.example.data.ProfThemeMode.LIGHT,
                        accentMode = settings.accentMode,
                        customHex = settings.customAccentHex,
                        activeProfAccentHex = activeProf.accent
                    )
                }

                val currentPresetLabel = remember(settings.miniWindowWidthDp, settings.miniWindowHeightDp) {
                    when {
                        settings.miniWindowWidthDp <= 300 -> "S"
                        settings.miniWindowWidthDp >= 400 -> "L"
                        else -> "M"
                    }
                }

                ProfTheme(
                    themeMode = settings.cachedThemeMode,
                    accentColor = accent,
                    fontChoice = settings.fontChoice
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val containerWPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
                        val containerHPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
                        val composeStatusTopPx = with(density) {
                            WindowInsets.statusBars.asPaddingValues().calculateTopPadding().roundToPx()
                        }
                        val statusTopPx = maxOf(composeStatusTopPx, overlayStatusTopPx)
                        val composeImeBottomPx = WindowInsets.ime.getBottom(density)
                        val imeBottomPx = maxOf(composeImeBottomPx, overlayImeOverlapPx)
                        val keyboardGapPx = with(density) { 8.dp.roundToPx() }
                        val navBarFallbackPx = with(density) { 14.dp.roundToPx() }
                        val isKeyboardVisible = imeBottomPx > with(density) { 80.dp.roundToPx() }

                        val minWPx = with(density) { 220.dp.roundToPx() }
                        val maxWPx = containerWPx.coerceAtLeast(minWPx)
                        val minHPx = with(density) { 190.dp.roundToPx() }

                        // Preferred resting position & size (the user's chosen bubble window size)
                        val restingTopPx = maxOf(statusTopPx + with(density) { 10.dp.roundToPx() }, with(density) { 42.dp.roundToPx() })
                        val imeSafeTopPx = maxOf(statusTopPx + with(density) { 4.dp.roundToPx() }, with(density) { 16.dp.roundToPx() })
                        val maxRestingHPx = (containerHPx - restingTopPx - navBarFallbackPx).coerceAtLeast(minHPx)

                        // Bottom boundary: either just above the soft keyboard or near bottom of screen
                        val usableBottomPx = if (isKeyboardVisible) {
                            (containerHPx - imeBottomPx - keyboardGapPx).coerceAtLeast(imeSafeTopPx + minHPx)
                        } else {
                            containerHPx - navBarFallbackPx
                        }

                        var cardWPx by remember {
                            mutableIntStateOf(with(density) { settings.miniWindowWidthDp.dp.roundToPx() }.coerceIn(minWPx, maxWPx))
                        }
                        var cardHPx by remember {
                            mutableIntStateOf(with(density) { settings.miniWindowHeightDp.dp.roundToPx() }.coerceIn(minHPx, maxRestingHPx))
                        }
                        var cardXPx by remember {
                            mutableIntStateOf(((containerWPx - cardWPx) / 2).coerceAtLeast(0))
                        }

                        // Step 1: When keyboard opens, LIFT the bubble upward first to keep user's chosen height if it fits!
                        val desiredY = if (isKeyboardVisible) {
                            val bottomIfResting = restingTopPx + cardHPx
                            if (bottomIfResting > usableBottomPx) {
                                (usableBottomPx - cardHPx).coerceAtLeast(imeSafeTopPx)
                            } else {
                                restingTopPx
                            }
                        } else {
                            restingTopPx
                        }

                        // Step 2: Only shrink height if it still wouldn't fit between the top safe area and keyboard!
                        val maxAllowedHForPosition = (usableBottomPx - desiredY).coerceAtLeast(minHPx)
                        val desiredH = if (isKeyboardVisible) {
                            cardHPx.coerceIn(minHPx, maxAllowedHForPosition)
                        } else {
                            cardHPx.coerceIn(minHPx, maxRestingHPx)
                        }

                        // Smoothly animate keyboard lift/shrink & restore back to chosen resting size when keyboard closes
                        val animatedYPx by animateIntAsState(
                            targetValue = desiredY,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium),
                            label = "mini_keyboard_y"
                        )
                        val animatedHPx by animateIntAsState(
                            targetValue = desiredH,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium),
                            label = "mini_keyboard_h"
                        )

                        var isDraggingResize by remember { androidx.compose.runtime.mutableStateOf(false) }
                        var resizeStartW by remember { mutableIntStateOf(cardWPx) }
                        var resizeStartH by remember { mutableIntStateOf(cardHPx) }

                        // Keep card safely inside viewport if screen rotates or shrinks
                        LaunchedEffect(containerWPx, maxRestingHPx) {
                            if (cardWPx > maxWPx) cardWPx = maxWPx
                            val maxX = (containerWPx - cardWPx).coerceAtLeast(0)
                            if (cardXPx > maxX) cardXPx = maxX
                        }

                        val displayHPx = if (isDraggingResize) desiredH else animatedHPx
                        val displayYPx = if (isDraggingResize) desiredY else animatedYPx

                        // Full-screen dimmed backdrop — tapping ANY pixel outside the mini chat card minimizes immediately!
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.36f))
                                .pointerInput(Unit) {
                                    detectTapGestures(onTap = { collapseMiniWindow() })
                                }
                        )

                        // Floating mini chat card positioned smoothly within the same focused window
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(cardXPx, displayYPx) }
                                .size(
                                    width = with(density) { cardWPx.toDp() },
                                    height = with(density) { displayHPx.toDp() }
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { /* Consume clicks inside the card so they don't hit the backdrop */ }
                                )
                        ) {
                            MiniChatWindowContent(
                                sessions = sessionList,
                                pinnedIds = settings.pinnedSessionIds,
                                activeSessionId = activeSid,
                                draftProfId = draftProf,
                                allProfs = allProfs,
                                messages = messages,
                                streamingMessageId = streamMsgId,
                                streamingText = streamText,
                                isStreaming = streaming,
                                accentColor = accent,
                                fontScale = settings.fontScale,
                                imeVisible = isKeyboardVisible,
                                sizePresetLabel = currentPresetLabel,
                                onSelectSession = { sid ->
                                    _activeSessionId.value = sid
                                    serviceScope.launch { prefsStore.setActiveSessionId(sid) }
                                },
                                onRemoveBubble = { sid -> removeSingleBubble(sid) },
                                onCreateNewSession = { profId ->
                                    createNewSessionFromOverlay(profId)
                                },
                                onSendMessage = { text, mode ->
                                    sendFromOverlay(text, mode)
                                },
                                onStopStreaming = {
                                    streamingJob?.cancel()
                                },
                                onMinimize = { collapseMiniWindow() },
                                onExpandToApp = { openMainApp(_activeSessionId.value) },
                                onCloseOverlay = {
                                    serviceScope.launch {
                                        prefsStore.setOverlayBubblesEnabled(false)
                                        stopSelf()
                                    }
                                },
                                onRawResizeStart = {
                                    isDraggingResize = true
                                    resizeStartW = cardWPx
                                    resizeStartH = desiredH
                                },
                                onRawResizeMove = { totalDx, totalDy, allowX, allowY ->
                                    if (allowX) {
                                        val nextW = (resizeStartW + totalDx.toInt()).coerceIn(minWPx, maxWPx)
                                        cardWPx = nextW
                                        // Slide left edge smoothly to 0 as width approaches full screen width!
                                        val maxAllowedX = (containerWPx - nextW).coerceAtLeast(0)
                                        if (cardXPx > maxAllowedX) cardXPx = maxAllowedX
                                    }
                                    if (allowY) {
                                        cardHPx = (resizeStartH + totalDy.toInt()).coerceIn(minHPx, maxAllowedHForPosition)
                                    }
                                },
                                onRawResizeEnd = {
                                    isDraggingResize = false
                                    val wDp = (cardWPx / density.density).toInt()
                                    val hDp = (cardHPx / density.density).toInt()
                                    serviceScope.launch {
                                        prefsStore.setMiniWindowSizeDp(wDp, hDp)
                                    }
                                },
                                onCyclePresetSize = {
                                    val (newW, newH) = when (currentPresetLabel) {
                                        "S" -> with(density) { 350.dp.roundToPx() }.coerceIn(minWPx, maxWPx) to
                                            with(density) { 440.dp.roundToPx() }.coerceIn(minHPx, maxRestingHPx)
                                        "M" -> maxWPx to with(density) { 580.dp.roundToPx() }.coerceIn(minHPx, maxRestingHPx)
                                        else -> with(density) { 276.dp.roundToPx() }.coerceIn(minWPx, maxWPx) to
                                            with(density) { 330.dp.roundToPx() }.coerceIn(minHPx, maxRestingHPx)
                                    }
                                    cardWPx = newW
                                    cardHPx = newH
                                    cardXPx = ((containerWPx - newW) / 2).coerceAtLeast(0)
                                    val wDp = (newW / density.density).toInt()
                                    val hDp = (newH / density.density).toInt()
                                    serviceScope.launch {
                                        prefsStore.setMiniWindowSizeDp(wDp, hDp)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
        frame.addView(composeView)
        miniWindowParams = params
        miniWindowContainer = frame

        try {
            windowManager.addView(frame, params)
            frame.requestApplyInsets()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open mini chat window", e)
            miniWindowLayoutListener?.let { listener ->
                if (frame.viewTreeObserver.isAlive) frame.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
            miniWindowLayoutListener = null
            miniWindowContainer = null
            miniWindowParams = null
            isExpanded = false
            bubbleView?.visibility = View.VISIBLE
        }
    }

    private fun collapseMiniWindow() {
        if (!isExpanded) return
        isExpanded = false
        miniWindowContainer?.let { frame ->
            miniWindowLayoutListener?.let { listener ->
                if (frame.viewTreeObserver.isAlive) {
                    frame.viewTreeObserver.removeOnGlobalLayoutListener(listener)
                }
            }
            ViewCompat.setOnApplyWindowInsetsListener(frame, null)
            safeRemoveView(frame)
        }
        miniWindowLayoutListener = null
        _overlayImeOverlapPx.value = 0
        miniWindowContainer = null
        miniWindowParams = null
        bubbleView?.visibility = if (isAppInForeground) View.GONE else View.VISIBLE
    }

    private fun openMainApp(sessionId: String?) {
        collapseMiniWindow()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!sessionId.isNullOrBlank()) {
                putExtra(OverlayPermissionHelper.EXTRA_SESSION_ID, sessionId)
            }
        }
        startActivity(intent)
    }

    private fun createNewSessionFromOverlay(profId: String) {
        // Keep new chats local as a blank draft — only create the Firestore session once a message is sent.
        _draftProfId.value = profId.ifBlank { "dev" }
        _activeSessionId.value = null
        serviceScope.launch {
            prefsStore.setActiveSessionId(null)
        }
    }

    private fun sendFromOverlay(rawText: String, mode: AskMode) {
        val text = rawText.trim()
        if (text.isEmpty() || _isStreaming.value) return

        streamingJob?.cancel()
        streamingJob = serviceScope.launch {
            _isStreaming.value = true
            var sessionId = _activeSessionId.value
            val allProfs = DefaultProfs.mergeWithCustom(customProfs.value)
            var activeSession = sessions.value.firstOrNull { it.id == sessionId }

            if (sessionId.isNullOrBlank() || activeSession == null) {
                val chosenProfId = _draftProfId.value.ifBlank { "dev" }
                val initialTitle = text.split(" ").take(4).joinToString(" ").take(48).ifBlank { text.take(40) }
                val created = repository.createSession(title = initialTitle, profId = chosenProfId)
                sessionId = created.getOrNull() ?: run {
                    _isStreaming.value = false
                    return@launch
                }
                _activeSessionId.value = sessionId
                val updatedPins = (localSettings.value.pinnedSessionIds + sessionId).distinct().takeLast(8)
                prefsStore.setPinnedSessionIds(updatedPins)
                prefsStore.setActiveSessionId(sessionId)
                activeSession = SessionDoc(id = sessionId, title = initialTitle, profId = chosenProfId)
            }

            val historySnapshot = activeMessages.value
            val nextSeq = (historySnapshot.maxOfOrNull { it.seq } ?: 0L) + 1L
            val activeProf = allProfs.firstOrNull { it.id.equals(activeSession.profId, ignoreCase = true) }
                ?: allProfs.first()

            val userMsgRes = repository.addMessage(
                sessionId = sessionId,
                role = "user",
                content = text,
                seq = nextSeq,
                profId = activeProf.id
            )
            if (userMsgRes.isFailure) {
                _isStreaming.value = false
                return@launch
            }

            val assistantMsgRes = repository.addMessage(
                sessionId = sessionId,
                role = "assistant",
                content = "",
                seq = nextSeq + 1L,
                profId = activeProf.id
            )
            val assistantMsgId = assistantMsgRes.getOrNull() ?: run {
                _isStreaming.value = false
                return@launch
            }
            _streamingMessageId.value = assistantMsgId
            _streamingText.value = ""

            val builtPrompt = ProfPrompts.buildUserPrompt(
                prompt = text,
                topic = activeSession.title,
                activeProf = activeProf,
                replyLength = localSettings.value.cachedReplyLength,
                mode = mode,
                todayIso = ProtocolParser.todayIso(),
                carriedContext = activeSession.seed,
                availableProfs = allProfs,
                allowAutoPersona = historySnapshot.isEmpty()
            )

            try {
                val rawFull = engine.streamReply(
                    historyMessages = historySnapshot,
                    formattedPrompt = builtPrompt,
                    onChunk = { accumulated ->
                        _streamingText.value = ProtocolParser.sanitizeStreamingDisplay(accumulated, streaming = true).display
                    }
                )
                val parsed = ProtocolParser.parse(rawFull)
                val finalBody = parsed.body.ifBlank { rawFull.trim() }
                val finalProfId = parsed.meta?.prof
                    ?.takeIf { id -> allProfs.any { it.id.equals(id, ignoreCase = true) } }
                    ?: activeProf.id

                repository.updateMessage(
                    sessionId = sessionId,
                    messageId = assistantMsgId,
                    content = finalBody,
                    reviewScore = parsed.review?.score,
                    reviewOf = parsed.review?.of,
                    profId = finalProfId
                )
                val newTitle = parsed.meta?.topic?.takeIf { it.isNotBlank() }
                if (activeSession.title == "New session" && newTitle != null) {
                    repository.updateSession(sessionId = sessionId, title = newTitle, profId = finalProfId)
                }
            } catch (e: CancellationException) {
                val partial = _streamingText.value.orEmpty()
                repository.updateMessage(
                    sessionId = sessionId,
                    messageId = assistantMsgId,
                    content = partial.ifBlank { "Stopped." }
                )
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Overlay Gemini reply failed", e)
                repository.updateMessage(
                    sessionId = sessionId,
                    messageId = assistantMsgId,
                    content = "",
                    error = e.localizedMessage ?: "Couldn't reach Gemini right now."
                )
            } finally {
                _streamingMessageId.value = null
                _streamingText.value = null
                _isStreaming.value = false
            }
        }
    }

    private fun safeUpdateLayout(view: View, params: WindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun safeRemoveView(view: View) {
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        snapAnimator?.cancel()
        streamingJob?.cancel()
        hideDismissTarget()
        miniWindowContainer?.let { frame ->
            miniWindowLayoutListener?.let { listener ->
                if (frame.viewTreeObserver.isAlive) {
                    frame.viewTreeObserver.removeOnGlobalLayoutListener(listener)
                }
            }
            ViewCompat.setOnApplyWindowInsetsListener(frame, null)
            safeRemoveView(frame)
        }
        miniWindowLayoutListener = null
        bubbleView?.let { safeRemoveView(it) }
        miniWindowContainer = null
        bubbleView = null
        treeOwner.onDestroy()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.overlay.START"
        const val ACTION_STOP = "com.example.overlay.STOP"
        const val ACTION_EXPAND = "com.example.overlay.EXPAND"
        const val ACTION_APP_FOREGROUND = "com.example.overlay.APP_FOREGROUND"
        const val ACTION_APP_BACKGROUND = "com.example.overlay.APP_BACKGROUND"
        const val EXTRA_APP_FOREGROUND = "extra_app_foreground"

        fun start(context: Context, sessionId: String? = null, appInForeground: Boolean = false) {
            if (!OverlayPermissionHelper.canDrawOverlays(context)) return
            if (Firebase.auth.currentUser == null) return
            val intent = Intent(context, ChatHeadOverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_APP_FOREGROUND, appInForeground)
                if (!sessionId.isNullOrBlank()) {
                    putExtra(OverlayPermissionHelper.EXTRA_SESSION_ID, sessionId)
                }
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start overlay service", e)
            }
        }

        fun setAppInForeground(context: Context, inForeground: Boolean) {
            val intent = Intent(context, ChatHeadOverlayService::class.java).apply {
                action = if (inForeground) ACTION_APP_FOREGROUND else ACTION_APP_BACKGROUND
                putExtra(EXTRA_APP_FOREGROUND, inForeground)
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Overlay service not running for visibility update", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ChatHeadOverlayService::class.java))
        }
    }
}
