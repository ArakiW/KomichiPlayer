package live.komichi.player.shimeji

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import live.komichi.player.MainActivity
import live.komichi.player.R
import live.komichi.player.data.AppPreferences
import live.komichi.player.work.ShimejiKilledNotifier
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import java.util.concurrent.atomic.AtomicBoolean

internal fun calculateVisibleGroundBottom(
    screenHeightPx: Int,
    bottomSystemInsetPx: Int,
    density: Float
): Float {
    val antiClipPaddingPx = 4f * density.coerceAtLeast(1f)
    val safeBottomInsetPx = max(bottomSystemInsetPx.toFloat(), antiClipPaddingPx)
    return (screenHeightPx.toFloat() - safeBottomInsetPx).coerceAtLeast(0f)
}

/**
 * 把素材中手掌最右侧的不透明像素对齐到墙内侧。
 *
 * climb 素材原始朝右；左墙渲染时整体镜像，所以两侧共用同一个偏移绝对值。
 * [contactXExclusive] 使用像素右边界而不是像素中心，避免抗锯齿边缘留下细缝。
 */
internal fun calculateWallContactShift(
    viewWidthPx: Float,
    bitmapWidthPx: Float,
    contactXExclusive: Float,
    wallInsetPx: Float
): Float = (
    viewWidthPx / 2f + bitmapWidthPx / 2f - contactXExclusive - wallInsetPx
).coerceIn(-viewWidthPx * 0.12f, viewWidthPx * 0.58f)

/**
 * 全局 Shimeji 前台 Service.
 *
 * 经典 shimeji 实现 (完全照搬 akimeji-shimeji-and-padorus):
 *  - 每个 mascot 一个独立的透明 View, 单独 addView 到 WindowManager
 *  - 每个 window 的尺寸 = sprite 尺寸 (不是 MATCH_PARENT)
 *  - 触摸事件只会在 sprite 范围内 dispatch 到这个 view,
 *    屏幕其余区域根本没有这个 window, 触摸自然透到下层 (launcher / 下层 app)
 *  - 物理线程每帧 mWindowManager.updateViewLayout(view, params) 更新 x/y
 */
class ShimejiService : Service() {

    private lateinit var windowManager: WindowManager

    /**
     * 监听 prefs 变化: 速度 / 大小 调整实时响应
     */
    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                AppPreferences.KEY_PET_COUNT -> {
                    syncMascotCount(AppPreferences(this@ShimejiService).petCount)
                }
                AppPreferences.KEY_PET_SPRITE_DP,
                AppPreferences.KEY_PET_EDGE_INSET_DP -> resyncMascots()
                AppPreferences.KEY_PET_STYLE -> {
                    // Q 版切换: 重新加载所有 mascot 的 sprite 资源, 同时更新 regionLeft
                    // 让现有 mascot 重新对齐到新的 inset 边界
                    val prefs = AppPreferences(this@ShimejiService)
                    applyPetStyle(prefs.petStyle)
                    resyncMascots()
                }
                AppPreferences.KEY_PET_WALK_SPEED -> {
                    val newSpeed = AppPreferences(this@ShimejiService).petWalkSpeed
                    mascotApplyWalkSpeed(newSpeed)
                }
            }
        }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        refreshDisplaySize()
        ensureChannel(this)
        startInForeground()
        running = true
        AppPreferences(this).registerListener(prefsListener)
        checkKilledAndNotify()
        startPhysicsLoop()
        // 重要: 启动时根据用户设置的 mascot 数量立即 addView, 否则屏幕上看不到任何 mascot
        val initialCount = AppPreferences(this).petCount.coerceAtLeast(0)
        syncMascotCount(initialCount)
        android.util.Log.i(TAG, "started mascots=${mascots.size} overlay=${android.provider.Settings.canDrawOverlays(this)}")
    }

    private fun checkKilledAndNotify() {
        val prefs = AppPreferences(this)
        val lastHb = prefs.shimejiLastHeartbeatAt
        if (lastHb <= 0L) return
        val now = System.currentTimeMillis()
        val gapMin = (now - lastHb) / 60_000L
        if (gapMin >= 30L) {
            ShimejiKilledNotifier.notify(this)
        }
        prefs.shimejiLastHeartbeatAt = now
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    // ───── mascot 物理 + view 列表 ─────
    private val mascots = java.util.ArrayList<ShimejiMascot>()
    private val mascotViews = java.util.ArrayList<ShimejiMascotView>()
    private val physicsRng = Random(System.nanoTime())
    private val windowUpdateHandler = Handler(Looper.getMainLooper())
    private val windowUpdatePosted = AtomicBoolean(false)
    @Volatile private var screenW = 0
    @Volatile private var screenH = 0
    /** Stable bottom system inset (gesture/navigation bar), in physical pixels. */
    @Volatile private var screenBottomInset = 0
    @Volatile private var physicsRunning = false
    @Volatile private var beatPhase = 0f
    @Volatile private var isMusicPlaying = false
    @Volatile private var singerIdx = -1
    @Volatile private var singerTimer = 0f
    @Volatile private var currentMs = 0L
    private var physicsThread: Thread? = null

    private fun refreshDisplaySize() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            screenW = bounds.width()
            screenH = bounds.height()
            screenBottomInset = runCatching {
                metrics.windowInsets
                    .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
                    .bottom
            }.getOrDefault(0)
        } else {
            screenW = resources.displayMetrics.widthPixels
            screenH = resources.displayMetrics.heightPixels
            val navBarHeightId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            screenBottomInset = if (navBarHeightId != 0) {
                resources.getDimensionPixelSize(navBarHeightId)
            } else 0
        }
    }

    /** Lowest fully visible row above the navigation/gesture area and clip edge. */
    private fun visibleGroundBottomPx(): Float = calculateVisibleGroundBottom(
        screenHeightPx = screenH,
        bottomSystemInsetPx = screenBottomInset,
        density = resources.displayMetrics.density
    )

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshDisplaySize()
        resyncMascots()
    }

    private fun spritePxForNew(): Float {
        val p = AppPreferences(this@ShimejiService)
        return p.petSpriteDp * resources.displayMetrics.density
    }

    private fun mascotReloadAll() {
        synchronized(mascots) {
            for (v in mascotViews) v.reloadSprites()
        }
    }

    /** 切换 petStyle: 更新所有 mascot 字段 + reload sprite */
    private fun applyPetStyle(style: Int) {
        synchronized(mascots) {
            for (m in mascots) m.petStyle = style
        }
        mascotReloadAll()
    }

    /**
     * petStyle / edgeInset 改变时, 重新 spawn 现有 mascot 到新边界内.
     * 简单做法: 先全部 remove 再 add 同样数量. 因为 mascot 数量通常 1-3 个, 开销很小.
     */
    private fun resyncMascots() {
        val count = mascots.size
        if (count > 0) syncMascotCount(0)
        syncMascotCount(count)
    }

    private fun mascotApplyWalkSpeed(newSpeed: Float) {
        synchronized(mascots) {
            for (v in mascotViews) v.applyWalkSpeed(newSpeed)
        }
    }

    fun setMusicState(playing: Boolean, positionMs: Long) {
        isMusicPlaying = playing
        currentMs = positionMs
    }

    /**
     * 调整 mascot 数量. 每个 mascot 一个独立 Window.
     * addView(mascotView, perSpriteParams) / removeView.
     */
    fun syncMascotCount(target: Int) {
        synchronized(mascots) {
            val prefs = AppPreferences(this@ShimejiService)
            val spriteP = spritePxForNew()
            // 边缘吸附: regionLeft = edgeInsetPx, regionW = screenW - 2*edgeInsetPx
            // 这样 mascot 永远在 [edgeInset, screenW - spriteP - edgeInset] 区间活动,
            // 不会贴到屏幕最边导致半透明区太大点不到.
            val density = resources.displayMetrics.density
            val edgeInsetPx = prefs.petEdgeInsetDp * density
            val regionLeft = edgeInsetPx.coerceAtLeast(0f)
            val regionW = (max(screenW.toFloat(), spriteP) - 2f * edgeInsetPx)
                .coerceAtLeast(spriteP)
            val regionH = max(visibleGroundBottomPx(), spriteP)
            while (mascots.size < target) {
                val m = ShimejiMascot.spawn(
                    regionLeft = regionLeft,
                    regionW = regionW,
                    regionH = regionH,
                    sprite = spriteP,
                    walkSpeed = prefs.petWalkSpeed,
                    seedOffset = mascots.size + 1,
                    petStyle = prefs.petStyle
                )
                val v = ShimejiMascotView(this, m)
                val params = v.buildLayoutParams()
                try {
                    windowManager.addView(v, params)
                    mascots.add(m)
                    mascotViews.add(v)
                    android.util.Log.i(TAG, "mascot added count=${mascots.size}")
                } catch (e: Throwable) {
                    android.util.Log.e(TAG, "add overlay window failed", e)
                    stopSelf()
                    break
                }
            }
            while (mascots.size > target) {
                val idx = mascots.size - 1
                val m = mascots.removeAt(idx)
                val v = mascotViews.removeAt(idx)
                runCatching { windowManager.removeView(v) }
            }
        }
    }

    private fun startPhysicsLoop() {
        if (physicsRunning) return
        physicsRunning = true
        val density = resources.displayMetrics.density
        val initialW = resources.displayMetrics.widthPixels
        val initialH = resources.displayMetrics.heightPixels
        if (screenW <= 0) screenW = initialW
        if (screenH <= 0) screenH = initialH
        val t = Thread {
            val targetFrameNs = 1_000_000_000L / 60L
            var lastT = 0L
            var lastStateSummaryAt = 0L
            var lastDisplayRefreshAt = 0L
            while (physicsRunning && !Thread.currentThread().isInterrupted) {
                val now = System.nanoTime()
                if (now - lastDisplayRefreshAt >= 1_000_000_000L) {
                    refreshDisplaySize()
                    lastDisplayRefreshAt = now
                }
                val dt = if (lastT == 0L) 0f else min(0.05f, (now - lastT) / 1e9f)
                lastT = now
                beatPhase = if (isMusicPlaying) {
                    (currentMs / 1000.0 * 2.0 * Math.PI).toFloat()
                } else {
                    (beatPhase + dt * 4f) % (2.0 * Math.PI).toFloat()
                }
                val spriteP = AppPreferences(this@ShimejiService).petSpriteDp * density
                synchronized(mascots) {
                    val edgeInsetPx = AppPreferences(this@ShimejiService)
                        .petEdgeInsetDp * density
                    // 桌宠始终沿整块物理屏幕的四边行动。此前跟随前台窗口 bounds，
                    // 弹窗/键盘出现时边界会突然改变，容易在左右边缘来回夹取而抽搐。
                    val gL = edgeInsetPx
                    val gT = 0f
                    val gR = screenW.toFloat() - edgeInsetPx
                    val gB = max(visibleGroundBottomPx(), spriteP)
                    for (i in mascots.indices) {
                        mascots[i].advance(gL, gT, gR - gL, gB - gT, spriteP, dt, beatPhase, physicsRng, isMusicPlaying)
                    }
                    if (now - lastStateSummaryAt >= 500_000_000L) {
                        stateSummary = mascots.joinToString(separator = ",") { it.mode.name }
                        lastStateSummaryAt = now
                    }
                    if (isMusicPlaying) {
                        singerTimer -= dt
                        if (mascots.isNotEmpty() && singerIdx < 0 && singerTimer <= 0f) {
                            var chosen = -1
                            for (j in mascots.indices) {
                                val md = mascots[j].mode
                                if (md == ShimejiMascot.Mode.WALK ||
                                    md == ShimejiMascot.Mode.RUN ||
                                    md == ShimejiMascot.Mode.CRAWL
                                ) {
                                    chosen = j
                                    break
                                }
                            }
                            if (chosen >= 0) {
                                singerIdx = chosen
                                mascots[chosen].mode = ShimejiMascot.Mode.SING
                                singerTimer = physicsRng.nextFloat() * 6f + 6f
                            } else {
                                singerTimer = 1f
                            }
                        }
                    } else {
                        singerIdx = -1
                    }
                }
                // WindowManager/ViewRoot 必须由创建 View 的主线程更新。旧实现从
                // ShimejiPhysics 后台线程直接 updateViewLayout，在部分 HyperOS 设备上
                // 会永久卡在 Binder/ViewRoot 调用里，于是角色停在首次攀爬帧不再移动。
                // AtomicBoolean 保证主线程忙时最多积压一个位置刷新任务。
                postWindowPositions()
                val elapsed = System.nanoTime() - now
                val sleep = (targetFrameNs - elapsed) / 1_000_000L
                if (sleep > 0) {
                    try { Thread.sleep(sleep) } catch (_: InterruptedException) { break }
                }
            }
        }
        t.name = "ShimejiPhysics"
        t.start()
        physicsThread = t
    }

    private fun stopPhysicsLoop() {
        physicsRunning = false
        physicsThread?.interrupt()
        physicsThread = null
        windowUpdateHandler.removeCallbacksAndMessages(null)
        windowUpdatePosted.set(false)
    }

    private fun postWindowPositions() {
        if (!windowUpdatePosted.compareAndSet(false, true)) return
        windowUpdateHandler.post {
            try {
                synchronized(mascots) {
                    val count = min(mascotViews.size, mascots.size)
                    for (i in 0 until count) {
                        val view = mascotViews[i]
                        val mascot = mascots[i]
                        view.updateWindowPosition(windowManager, mascot.x, mascot.y)
                    }
                }
            } finally {
                windowUpdatePosted.set(false)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        AppPreferences(this).unregisterListener(prefsListener)
        running = false
        stopPhysicsLoop()
        synchronized(mascots) {
            for (v in mascotViews) {
                runCatching { windowManager.removeView(v) }
            }
            mascotViews.clear()
            mascots.clear()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
    }

    private fun startInForeground() {
        val tapIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            this, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.shimeji_notif_title))
            .setContentText(getString(R.string.shimeji_notif_text))
            .setContentIntent(pi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID, n,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    /**
     * 单个 mascot 透明 View.
     * 每个 mascot 一个独立 Window, window 尺寸 = sprite 尺寸.
     * 这是触摸穿透能真正生效的关键:
     *   - sprite 范围外的屏幕区 根本没有这个 window, 触摸事件不会被 dispatch 到这个 view
     *   - 触摸事件会直接传给下层 (launcher / 系统手势 / 下层 app)
     *   - 无需 FrameLayout container, 无需 hit test 透传
     */
    inner class ShimejiMascotView(
        context: Context,
        var mascot: ShimejiMascot
    ) : View(context) {

        private val prefs = AppPreferences(context)
        private var spriteDp: Int = prefs.petSpriteDp
        private var spritePx: Float = spriteDp * context.resources.displayMetrics.density
        @Volatile private var walkFrames: Array<Bitmap>? = null
        @Volatile private var climbContactShifts: FloatArray = FloatArray(15) { spritePx * 0.11f }
        // 普通透明 View 走 Android 标准的预乘 Alpha / SRC_OVER 合成。
        // 保留双线性过滤，避免把素材的抗锯齿边缘强制变成不透明锯齿。
        private val srcPaint: android.graphics.Paint = android.graphics.Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }

        /** 当前 WindowManager.LayoutParams (用于 updateViewLayout 更新 x/y) */
        var windowParams: WindowManager.LayoutParams? = null
            private set

        private val drawHandler = Handler(Looper.getMainLooper())
        private val drawRunner = Runnable { drawFrame() }
        @Volatile private var drawing = false
        @Volatile private var paused = false

        private var dragStartX = 0f
        private var dragStartY = 0f
        private var dragOffsetX = 0f
        private var dragOffsetY = 0f
        private var didDrag = false
        private var longPressTriggered = false
        private var doubleTapTriggered = false
        private var velocityTracker: VelocityTracker? = null
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        private val gestureDetector: GestureDetector

        init {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            isFocusable = false
            contentDescription = live.komichi.player.i18n.AppLanguageManager.translate(context, "小路桌宠，可拖动、轻点或双击")
            // 每个 view 自己的 window 尺寸 = sprite 尺寸, sprite 之外屏幕根本没有 view → 触摸透下层

            gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (!didDrag) {
                        doubleTapTriggered = true
                        mascot.play()
                    }
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    if (!didDrag) {
                        longPressTriggered = true
                        mascot.pet()
                    }
                }
            })
        }

        fun reloadSprites() {
            val targetDp = prefs.petSpriteDp
            spriteDp = targetDp
            spritePx = targetDp * context.resources.displayMetrics.density
            val petStyle = prefs.petStyle
            // Q 版刷新时同步 sprite 风格字段
            mascot.petStyle = petStyle
            // 立即设置一个 placeholder 让 drawFrame 不 NPE, 真实 sprite 异步加载完后替换
            if (walkFrames == null || walkFrames!!.isEmpty()) {
                val targetH = max(96, (targetDp * context.resources.displayMetrics.density).toInt())
                val placeholder = Bitmap.createBitmap(targetH, targetH, Bitmap.Config.ARGB_8888)
                placeholder.eraseColor(android.graphics.Color.TRANSPARENT)
                walkFrames = arrayOf(placeholder)
            }
            // 异步加载真实 sprite (CPU 密集, 不阻塞主线程, service 启动快)
            val ctx = context
            Thread({
                reloadSpritesBlocking()
            }, "Shimeji-SpriteLoader").start()
        }

        /**
         * 同步版本的 sprite 加载, 在后台 Thread 跑.
         * 加载完后替换 walkFrames, 触发 drawFrame 重画.
         */
        private fun reloadSpritesBlocking() {
            val targetDp = prefs.petSpriteDp
            val targetH = max(96, (targetDp * context.resources.displayMetrics.density).toInt())
            val petStyle = prefs.petStyle
            val (drawableId, cols, rows) = if (petStyle == 1) {
                Triple(R.drawable.komichi_q_15_sheet, 5, 3)
            } else {
                Triple(R.drawable.komichi_normal_15_sheet, 5, 3)
            }
            try {
                val d = context.resources.getDrawable(drawableId, context.theme)
                val sheet = d.toBitmap(d.intrinsicWidth, d.intrinsicHeight)
                val frameW = sheet.width / cols
                val frameH = sheet.height / rows
                val total = cols * rows
                val raw = Array(total) { i ->
                    val c = i % cols
                    val r = i / cols
                    Bitmap.createBitmap(sheet, c * frameW, r * frameH, frameW, frameH)
                }
                val ratio = targetH.toFloat() / frameH
                val targetW = (frameW * ratio).toInt()
                val newFrames = Array(total) { i ->
                    Bitmap.createScaledBitmap(raw[i], targetW, targetH, true)
                }
                val newClimbContactShifts = FloatArray(total) { i ->
                    if (i in 5..9) detectClimbContactShift(newFrames[i]) else 0f
                }
                // 在主线程替换 walkFrames + 触发重画
                val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                mainHandler.post {
                    walkFrames?.forEach { runCatching { it.recycle() } }
                    walkFrames = newFrames
                    climbContactShifts = newClimbContactShifts
                    postInvalidateOnAnimation()
                }
            } catch (e: Throwable) {
                android.util.Log.w("Shimeji", "reloadSpritesBlocking failed", e)
            }
        }

        private fun ensureSprites() {
            if (walkFrames == null) reloadSprites()
        }

        private fun walkFrame(i: Int): Bitmap {
            ensureSprites()
            // 精灵图在后台线程切帧。加载完成前数组只有一张透明占位图，
            // 但 ShimejiMascot 已可能给出正常/Q 版的高帧号；直接按 i 访问会让
            // 服务在第一帧崩溃。始终按当前可用帧数取模，真实帧替换后自动恢复。
            val frames = walkFrames ?: return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            return frames[Math.floorMod(i, frames.size)]
        }

        /**
         * 只在每张攀爬帧的上半部寻找最靠右的不透明像素：这里是举起的手掌，
         * 不会被下方抬起的膝盖或鞋尖误当成墙面接触点。
         */
        private fun detectClimbContactShift(bitmap: Bitmap): Float {
            val scanHeight = (bitmap.height * 0.42f).toInt().coerceIn(1, bitmap.height)
            val pixels = IntArray(bitmap.width * scanHeight)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, scanHeight)
            var contactX = -1
            outer@ for (x in bitmap.width - 1 downTo 0) {
                for (y in 0 until scanHeight) {
                    if ((pixels[y * bitmap.width + x] ushr 24) > 24) {
                        contactX = x
                        break@outer
                    }
                }
            }
            if (contactX < 0) return spritePx * 0.11f
            // 让低 Alpha 的抗锯齿外沿轻微越过屏幕 1dp，实体手掌轮廓才会在
            // 不同系统缩放/合成策略下都真正贴住边缘，而不是残留一条发丝缝。
            val wallInsetPx = -context.resources.displayMetrics.density
            return calculateWallContactShift(
                viewWidthPx = spritePx,
                bitmapWidthPx = bitmap.width.toFloat(),
                contactXExclusive = contactX + 1f,
                wallInsetPx = wallInsetPx
            )
        }

        fun applyWalkSpeed(newSpeed: Float) {
            mascot.walkSpeed = newSpeed
            val m = mascot.mode
            if (m == ShimejiMascot.Mode.WALK || m == ShimejiMascot.Mode.CLIMB_L || m == ShimejiMascot.Mode.CLIMB_R) {
                mascot.vx = newSpeed * mascot.facing
            }
        }

        /**
         * 临时暂停 sprite 渲染 (用于 settings 页避开 sprite 浮窗遮挡).
         * paused = true → sprite 浮窗仍存在但渲染空白 (看不见), 物理循环还在跑 (mascot 继续走但不画).
         * 调 false 恢复.
         */
        fun setPaused(value: Boolean) {
            paused = value
        }

        /**
         * 构造初始 window LayoutParams.
         * 关键: width/height = sprite 尺寸 (不是 MATCH_PARENT)
         */
        fun buildLayoutParams(): WindowManager.LayoutParams {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
            }
            val params = WindowManager.LayoutParams(
                spritePx.toInt(),
                spritePx.toInt(),
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Overlay x/y are maintained in physical screen coordinates. Opting out
                // of status/navigation-bar fitting prevents HyperOS from adding the
                // 169px status-bar origin a second time (which pushed feet off-screen).
                params.setFitInsetsTypes(0)
            }
            params.gravity = Gravity.TOP or Gravity.START
            params.x = mascot.wallAlignedWindowX(
                modeledX = mascot.x,
                screenWidth = screenW.toFloat(),
                sprite = spritePx
            ).toInt()
            params.y = mascot.y.toInt()
            windowParams = params
            return params
        }

        /**
         * 物理线程每帧调用: 更新 window 位置.
         */
        fun updateWindowPosition(wm: WindowManager, x: Float, y: Float) {
            val params = windowParams ?: return
            val nx = mascot.wallAlignedWindowX(
                modeledX = x,
                screenWidth = screenW.toFloat(),
                sprite = spritePx
            ).toInt()
            val ny = y.toInt()
            if (params.x == nx && params.y == ny) return
            params.x = nx
            params.y = ny
            runCatching { wm.updateViewLayout(this, params) }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            drawing = true
            drawHandler.post(drawRunner)
        }

        override fun onDetachedFromWindow() {
            drawing = false
            drawHandler.removeCallbacks(drawRunner)
            velocityTracker?.recycle()
            velocityTracker = null
            super.onDetachedFromWindow()
        }

        private fun drawFrame() {
            if (!drawing) return
            postInvalidateOnAnimation()
            drawHandler.postDelayed(drawRunner, 16L)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!paused && !ShimejiService.activeSheetOpen) renderMascot(canvas)
        }

        private fun renderMascot(canvas: Canvas) {
            val spriteP = spritePx
            val m = mascot
            val frame = m.walkFrame()
            val bmp = walkFrame(frame)
            val climbContactShift = climbContactShifts.getOrElse(frame) { spriteP * 0.11f }
            val bounce = m.walkBounce()
            val bob = m.headBob()
            val sway = m.walkSwayDeg()
            val rot: Float
            val scaleX: Float
            val scaleY: Float
            val xShift: Float
            val yShift: Float
            when (m.mode) {
                ShimejiMascot.Mode.CLIMB_L -> {
                    // 攀爬素材原始朝屏幕右侧；左墙必须镜像后才会面向墙。
                    rot = 0f; scaleX = m.renderFacingScaleX(); scaleY = 1f
                    xShift = -climbContactShift; yShift = 0f
                }
                ShimejiMascot.Mode.CLIMB_R -> {
                    // 右墙保留素材原始朝向，不再错误镜像成面向左侧。
                    rot = 0f; scaleX = m.renderFacingScaleX(); scaleY = 1f
                    xShift = climbContactShift; yShift = 0f
                }
                ShimejiMascot.Mode.CEILING_CRAWL -> {
                    // 顶边横移继续使用双手悬挂帧：手在屏幕顶边、身体自然垂下，
                    // 只横向移动窗口，不再把侧爬姿势旋转成“到处都在爬”。
                    rot = sway
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = -spriteP * 0.06f
                }
                ShimejiMascot.Mode.HANG -> {
                    rot = sway; scaleX = m.renderFacingScaleX(); scaleY = 1f
                    xShift = 0f; yShift = -spriteP * 0.06f
                }
                ShimejiMascot.Mode.SIT -> {
                    rot = 0f
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = 0f
                }
                ShimejiMascot.Mode.LIE -> {
                    rot = 0f
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = spriteP * 0.08f
                }
                ShimejiMascot.Mode.CRAWL -> {
                    rot = 0f
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = spriteP * 0.08f
                }
                ShimejiMascot.Mode.RUN -> {
                    rot = 0f
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = 0f
                }
                ShimejiMascot.Mode.PETTED -> {
                    rot = sway
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = 0f
                }
                ShimejiMascot.Mode.FALL,
                ShimejiMascot.Mode.JUMP,
                ShimejiMascot.Mode.THROWN -> {
                    rot = sway
                    scaleX = m.renderFacingScaleX()
                    scaleY = 1f
                    xShift = 0f; yShift = 0f
                }
                else -> {
                    rot = sway; scaleX = m.renderFacingScaleX(); scaleY = 1f
                    xShift = 0f; yShift = 0f
                }
            }
            val cx = spriteP / 2f + xShift
            val cy = spriteP / 2f + yShift - bounce + bob
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(rot)
            canvas.scale(scaleX, scaleY)
            // 按实际 bitmap 宽高居中，避免窄人物帧在正方形 Overlay 中偏向一侧。
            canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, srcPaint)
            canvas.restore()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val cx = mascot.x + spritePx / 2f
                val cy = mascot.y + spritePx / 2f
                val dist = hypot((event.rawX - cx).toDouble(), (event.rawY - cy).toDouble()).toFloat()
                if (dist > spritePx * 0.62f) return false

                dragStartX = event.rawX
                dragStartY = event.rawY
                dragOffsetX = event.rawX - mascot.x
                dragOffsetY = event.rawY - mascot.y
                didDrag = false
                longPressTriggered = false
                doubleTapTriggered = false
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                mascot.beginDrag()
            }

            velocityTracker?.addMovement(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - dragStartX
                    val dy = event.rawY - dragStartY
                    if (!didDrag && hypot(dx.toDouble(), dy.toDouble()) >= touchSlop) didDrag = true
                    if (didDrag) {
                        val displayW = context.resources.displayMetrics.widthPixels.toFloat()
                        val groundBottom = this@ShimejiService.visibleGroundBottomPx()
                        mascot.x = (event.rawX - dragOffsetX).coerceIn(0f, (displayW - spritePx).coerceAtLeast(0f))
                        mascot.y = (event.rawY - dragOffsetY)
                            .coerceIn(0f, (groundBottom - spritePx).coerceAtLeast(0f))
                        updateWindowPosition(this@ShimejiService.windowManager, mascot.x, mascot.y)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (didDrag) releaseFromTouch(cancelled = false)
                    else if (!longPressTriggered && !doubleTapTriggered) performClick()
                    velocityTracker?.recycle()
                    velocityTracker = null
                }
                MotionEvent.ACTION_CANCEL -> {
                    releaseFromTouch(cancelled = true)
                    velocityTracker?.recycle()
                    velocityTracker = null
                }
            }
            gestureDetector.onTouchEvent(event)
            return true
        }

        private fun releaseFromTouch(cancelled: Boolean) {
            val displayW = context.resources.displayMetrics.widthPixels.toFloat()
            val groundBottom = this@ShimejiService.visibleGroundBottomPx()
            val density = context.resources.displayMetrics.density
            val edgeInset = prefs.petEdgeInsetDp * density
            velocityTracker?.computeCurrentVelocity(1000)
            val releaseVx = if (cancelled) 0f else velocityTracker?.xVelocity ?: 0f
            val releaseVy = if (cancelled) 0f else velocityTracker?.yVelocity ?: 0f
            mascot.releaseDrag(
                releaseVx = releaseVx,
                releaseVy = releaseVy,
                left = edgeInset,
                top = 0f,
                right = displayW - edgeInset,
                bottom = groundBottom,
                sprite = spritePx,
                throwThreshold = 360f * density
            )
        }

        override fun performClick(): Boolean {
            super.performClick()
            mascot.pet()
            return true
        }
    }

    companion object {
        private const val TAG = "Shimeji"
        private const val CHANNEL_ID = "komichi_shimeji"
        private const val NOTIF_ID = 2_000_000_002

        @Volatile var running: Boolean = false
            private set

        /**
         * 当前是否有 sheet 弹起 (settings / center / profile / world_clock 任意一个).
         * View 的 drawFrame 读这个, 如果 true → 渲染空白让 sprite 不挡 UI.
         * UI 端在 sheet 弹起/关闭时直接写 `ShimejiService.activeSheetOpen = true/false`.
         */
        @Volatile var activeSheetOpen: Boolean = false

        @Volatile var foregroundWindowBounds: android.graphics.Rect? = null
            private set

        /** 仅用于诊断与设备测试，不包含用户数据。 */
        @Volatile var stateSummary: String = ""
            private set

        fun updateForegroundWindow(bounds: android.graphics.Rect) {
            foregroundWindowBounds = bounds
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
            val ch = NotificationChannel(
                CHANNEL_ID,
                "小路 Shimeji 后台服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持 Shimeji 渲染循环在后台跑"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(ch)
        }

        fun start(context: Context) {
            ensureChannel(context)
            val intent = Intent(context, ShimejiService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ShimejiService::class.java))
        }

        fun syncMascotCount(context: Context, target: Int) {
            MascotCountRequest = target
            AppPreferences(context).petCount = target
        }

        @Volatile var MascotCountRequest: Int = -1
    }
}
