package dev.`fun`.dot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.PixelFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Music mode (no tool): the dial and its presses behave as usual.
 * Scroll and Swipe: turning the dial moves, three presses open the wheel.
 * Inside the wheel, turn or press twice / three times to move, once to pick.
 *
 * Volume keys, only if switched on in the menu: hold up to open the wheel or
 * pick, tap to move or scroll, hold down to close or go back to Music.
 */
class DotService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val windows by lazy { getSystemService(WindowManager::class.java) }

    private var wheel: WheelView? = null
    var tool: Tool? = null
        private set

    /** Key we swallowed on the way down and are still waiting to see released. */
    private var heldKey = 0
    private var longDone = false

    private val longPress = Runnable {
        longDone = true
        onHold(heldKey == KeyEvent.KEYCODE_VOLUME_UP)
    }
    private val autoClose = Runnable { closeWheel() }

    override fun onServiceConnected() {
        instance = this
        lastLevel = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(dial, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(dial, filter)
        }
        listening = true
        registerReceiver(
            screen,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
        )
        cameras.registerTorchCallback(torchWatch, handler)
        BudsService.start(this)
    }

    fun onPinch(pinches: Int) {
        val buds = BudsService.instance ?: return
        if (!active()) return buds.music(pinches)
        val open = wheel
        when {
            open != null -> {
                if (pinches == 1) {
                    pick(Tool.entries[open.selected])
                } else {
                    moveWheel(if (pinches == 2) 1 else -1)
                }
            }
            // Three presses is "previous" in Music mode, and the wheel otherwise.
            pinches == 3 && tool != null -> openWheel()
            else -> buds.music(pinches)
        }
    }

    fun openFromNotification() {
        if (Build.VERSION.SDK_INT >= 31) performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        handler.postDelayed({ openNow() }, 250)
    }

    /** Asking for the wheel means Dot should be running. */
    fun openNow() {
        if (paused(this)) setPaused(false)
        openWheel()
    }

    /** Stops Dot taking any button, or starts it again. */
    fun setPaused(paused: Boolean) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(PAUSED, paused).apply()
        if (paused) pick(Tool.MUSIC) else BudsService.instance?.sync()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount > 0) return heldKey == code
            // Left alone unless switched on, except while Dot is holding the volume for the dial.
            if (heldKey != 0 || !active() || (!keysOn(this) && volumeRest < 0)) return false
            heldKey = code
            longDone = false
            handler.postDelayed(longPress, HOLD_MS)
            return true
        }

        if (heldKey != code) return false
        release()
        if (!longDone && !event.isCanceled) onTap(code == KeyEvent.KEYCODE_VOLUME_UP)
        return true
    }

    /** Stay out of the way when paused, with the screen off, or during calls. */
    private fun active() =
        !paused(this) &&
            getSystemService(PowerManager::class.java).isInteractive &&
            audio.mode == AudioManager.MODE_NORMAL

    private fun release() {
        heldKey = 0
        handler.removeCallbacks(longPress)
        handler.removeCallbacks(repeatVolume)
    }

    private fun onTap(up: Boolean) {
        val current = tool
        when {
            !keysOn(this) -> volume(up)
            wheel != null -> moveWheel(if (up) -1 else 1)
            // Volume down moves forward, like reading downwards.
            current != null -> use(current, forward = !up)
            else -> volume(up)
        }
    }

    private fun use(tool: Tool, forward: Boolean) =
        swipe(vertical = tool == Tool.SCROLL, forward = forward)

    private fun onHold(up: Boolean) {
        val open = wheel
        when {
            !keysOn(this) -> repeatVolume.run()
            open != null -> if (up) pick(Tool.entries[open.selected]) else closeWheel()
            up -> openWheel()
            tool != null -> pick(Tool.MUSIC)
            else -> repeatVolume.run()
        }
    }

    /** Keeps changing the volume while a key is held, as the phone normally would. */
    private val repeatVolume: Runnable = object : Runnable {
        override fun run() {
            if (heldKey == 0) return
            volume(heldKey == KeyEvent.KEYCODE_VOLUME_UP)
            handler.postDelayed(this, 100)
        }
    }

    private fun volume(up: Boolean) {
        ownUntil = SystemClock.uptimeMillis() + OWN_MS
        val direction = if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        if (volumeRest < 0) {
            audio.adjustSuggestedStreamVolume(direction, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
        } else {
            // While the dial is held, change the music volume and hold the new level.
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            holdVolume()
        }
    }

    private val cameras by lazy { getSystemService(CameraManager::class.java) }
    private var torchOn = false
        set(value) {
            field = value
            torchLit = value
            BudsService.instance?.sync()
        }

    private val torchWatch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == flashCamera() && enabled != torchOn) torchOn = enabled
        }
    }

    private fun flashCamera() = runCatching {
        cameras.cameraIdList.first {
            cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    private fun toggleTorch() {
        val id = flashCamera() ?: return
        runCatching { cameras.setTorchMode(id, !torchOn) }
    }

    private fun swipe(vertical: Boolean, forward: Boolean) {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val from = if (forward) 0.75f else 0.25f
        val to = 1 - from
        val path = Path().apply {
            if (vertical) {
                moveTo(w / 2, h * from)
                lineTo(w / 2, h * to)
            } else {
                moveTo(w * from, h / 2)
                lineTo(w * to, h / 2)
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 180)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun openWheel() {
        if (wheel != null) return
        // Opens where you last were.
        val last = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(LAST, 0)
        val view = WheelView(this, last.coerceIn(0, Tool.entries.lastIndex)) { picked ->
            if (picked == null) closeWheel() else pick(picked)
        }
        windows.addView(view, overlayParams(WindowManager.LayoutParams.MATCH_PARENT, 0))
        wheel = view
        view.enter()
        buzz(view)
        restartAutoClose()
        updateDial()
    }

    private fun closeWheel() {
        handler.removeCallbacks(autoClose)
        val view = wheel ?: return
        wheel = null
        // Let swipes through at once, while the wheel is still fading out.
        val params = view.layoutParams as WindowManager.LayoutParams
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        windows.updateViewLayout(view, params)
        view.leave { windows.removeView(view) }
        updateDial()
    }

    private fun restartAutoClose() {
        handler.removeCallbacks(autoClose)
        handler.postDelayed(autoClose, 8000)
    }

    private fun moveWheel(step: Int) {
        val open = wheel ?: return
        open.move(step)
        remember(Tool.entries[open.selected])
        restartAutoClose()
    }

    private fun remember(picked: Tool) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(LAST, picked.ordinal).apply()
    }

    /*
     * The dial only changes the volume, so volume changes are how Dot sees it.
     * While the wheel or a scrolling tool needs the dial, the volume is held at
     * one level and every change counts as a turn.
     */
    private var listening = false
    private var volumeBefore = -1
    private var volumeRest = -1
    private var lastTurn = 0L
    private var lastLevel = 0
    /** Volume changes Dot makes itself are not the dial. */
    private var ownUntil = 0L

    private val dial = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Take the level this broadcast reports; by now the volume may have moved on.
            if (intent?.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) != AudioManager.STREAM_MUSIC) return
            val now = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
            if (now >= 0 && volumeRest >= 0) heldTurn(now)
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = updateDial()
    }

    private fun heldTurn(now: Int) {
        if (now == volumeRest) return
        // A call or a pause may have started since the dial was taken.
        if (wheel == null && !active()) return updateDial()
        val forward = now > volumeRest
        setMusicVolume(volumeRest)
        closeVolumeBar()

        val time = SystemClock.uptimeMillis()
        val current = tool
        // One twist reports several steps, so a tool only acts on the first of them.
        if (time - lastTurn < if (wheel != null) TURN_MS else TOOL_TURN_MS) return
        lastTurn = time
        if (wheel != null) {
            moveWheel(if (forward) 1 else -1)
            wheel?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else if (current != null) {
            // The bar also closes when something else is touched, so swipe once it is up.
            handler.postDelayed({ use(current, forward) }, SWIPE_DELAY_MS)
        }
    }

    /** Android shows its volume bar for a turn of the dial; this asks it to close. */
    private fun closeVolumeBar() {
        if (Build.VERSION.SDK_INT < 31) return
        listOf(0L, 100L, 200L, 300L, 450L, 700L).forEach { wait ->
            handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) }, wait)
        }
    }

    /** Takes the dial, or gives it back as volume, to match the wheel and tool. */
    fun updateDial() {
        val connected = BudsService.earbuds(this) != null
        val toolNeedsDial = tool != null && connected && active()
        if (wheel != null || toolNeedsDial) {
            if (volumeRest < 0) holdVolume()
        } else if (volumeRest >= 0) {
            volumeRest = -1
            // With the earbuds gone, this level would land on the phone speaker.
            if (connected) setMusicVolume(volumeBefore)
        }
    }

    private fun holdVolume() {
        volumeBefore = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        // One step away from either end, so the dial can always turn both ways.
        volumeRest = volumeBefore.coerceIn(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) - 1)
        setMusicVolume(volumeRest)
    }

    private fun setMusicVolume(level: Int) {
        ownUntil = SystemClock.uptimeMillis() + OWN_MS
        lastLevel = level
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0) }
    }

    fun pick(picked: Tool) {
        wheel?.let { buzz(it) }
        remember(picked)
        when (picked) {
            // The torch is a switch, so the mode you were in stays.
            Tool.TORCH -> toggleTorch()
            Tool.MUSIC -> tool = null
            else -> tool = picked
        }
        closeWheel()
        updateDial()
        BudsService.instance?.sync()
    }

    private fun overlayParams(size: Int, flags: Int) = WindowManager.LayoutParams(
        size,
        size,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or flags,
        PixelFormat.TRANSLUCENT,
    )

    private fun buzz(view: View) {
        view.post { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        release()
        tool = null
        closeWheel()
        updateDial()
        cameras.unregisterTorchCallback(torchWatch)
        if (listening) {
            unregisterReceiver(dial)
            unregisterReceiver(screen)
        }
        listening = false
        instance = null
        super.onDestroy()
    }

    companion object {
        const val PREFS = "dot"
        const val PAUSED = "paused"
        const val KEYS = "volume_keys"

        /** Whether the volume keys drive the wheel and the tools. Off unless chosen. */
        fun keysOn(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEYS, 0) == 1
        const val LAST = "mode"
        private const val TURN_MS = 120L
        private const val TOOL_TURN_MS = 450L
        private const val SWIPE_DELAY_MS = 120L
        private const val OWN_MS = 300L

        var instance: DotService? = null
            private set

        var torchLit = false
            private set

        fun paused(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(PAUSED, false)
        private const val HOLD_MS = 450L
    }
}
