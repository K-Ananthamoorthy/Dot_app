package dev.`fun`.dot

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.BroadcastReceiver
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.KeyEvent
import android.widget.RemoteViews

/**
 * Listens to earbud pinches. Android sends media buttons to whichever app
 * played audio last, so while earbuds are connected this holds a media session,
 * loops silence, and passes ordinary music controls on to the real player.
 */
class BudsService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val sessions by lazy { getSystemService(MediaSessionManager::class.java) }
    private val listener by lazy { ComponentName(this, DotNotes::class.java) }

    private var session: MediaSession? = null
    private var silence: AudioTrack? = null
    private var watching = false
    private val watched = mutableMapOf<MediaController, MediaController.Callback>()
    private var lastPlayer: String? = null

    private val batteryChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = redraw()
    }
    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = sync()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = sync()
    }
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }
    private val reclaim = Runnable {
        silence?.run {
            pause()
            play()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Active tool", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) },
        )
        instance = this
        audio.registerAudioDeviceCallback(devices, handler)
        val battery = IntentFilter("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(batteryChanged, battery, RECEIVER_EXPORTED)
        } else {
            registerReceiver(batteryChanged, battery)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = notification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(ID, notification)
        }
        when (intent?.action) {
            WHEEL -> DotService.instance?.openFromNotification()
            TOGGLE -> DotService.instance?.let { it.setPaused(!DotService.paused(this)) }
        }
        sync()
        return START_STICKY
    }

    override fun onDestroy() {
        audio.unregisterAudioDeviceCallback(devices)
        unregisterReceiver(batteryChanged)
        release()
        instance = null
        super.onDestroy()
    }

    /** Takes or drops the earbud buttons to match the current state, and redraws the notification. */
    fun sync() {
        // Earbuds may have come or gone, which changes whether the dial is needed.
        DotService.instance?.updateDial()
        val wanted = DotService.instance != null && !DotService.paused(this) && earbuds(this) != null
        if (wanted) claim() else release()
        watchPlayers()
        redraw()
    }

    /** Brings the notification, the widget and the open app up to date. */
    private fun redraw() {
        getSystemService(NotificationManager::class.java).notify(ID, notification())
        DotWidget.update(this)
        onChange?.invoke()
    }


    private fun claim() {
        watchPlayers()
        if (session != null) return
        session = MediaSession(this, "Dot").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onMediaButtonEvent(intent: Intent): Boolean {
                    @Suppress("DEPRECATION")
                    val key = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                    val pinches = when (key.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> 1
                        KeyEvent.KEYCODE_MEDIA_NEXT -> 2
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> 3
                        else -> return false
                    }
                    if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                        DotService.instance?.onPinch(pinches)
                    }
                    return true
                }
            }, handler)
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                    )
                    .setState(PlaybackState.STATE_PLAYING, 0, 1f)
                    .build(),
            )
            isActive = true
        }
        silence = silentLoop().also { it.play() }
    }

    private fun release() {
        handler.removeCallbacks(reclaim)
        silence?.release()
        silence = null
        session?.release()
        session = null
    }

    private fun silentLoop(): AudioTrack {
        val frames = 8000
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(8000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(frames * 2)
            .build()
        track.write(ShortArray(frames), 0, frames)
        track.setLoopPoints(0, frames, -1)
        return track
    }

    /** Needs notification access; without it music controls cannot be passed on. */
    private fun watchPlayers() {
        if (watching) return
        runCatching {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, listener, handler)
            watch(sessions.getActiveSessions(listener))
            watching = true
        }
    }

    private fun watch(active: List<MediaController>) {
        watched.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        watched.clear()
        active.filter { it.packageName != packageName }.forEach { controller ->
            val callback = object : MediaController.Callback() {
                private var playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    val now = state?.state == PlaybackState.STATE_PLAYING
                    if (now && !playing) {
                        lastPlayer = controller.packageName
                        // The player just started audio, so take the buttons back.
                        handler.removeCallbacks(reclaim)
                        handler.postDelayed(reclaim, 600)
                    }
                    playing = now
                }
            }
            controller.registerCallback(callback, handler)
            watched[controller] = callback
        }
    }

    private fun player(): MediaController? {
        val others = runCatching { sessions.getActiveSessions(listener) }.getOrNull().orEmpty()
            .filter { it.packageName != packageName }
        return others.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: others.firstOrNull { it.packageName == lastPlayer }
            ?: others.firstOrNull()
    }

    /** What the pinch would have done without Dot. */
    fun music(pinches: Int) {
        val player = player() ?: return
        lastPlayer = player.packageName
        val controls = player.transportControls
        when (pinches) {
            1 -> if (player.playbackState?.state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
            2 -> controls.skipToNext()
            else -> controls.skipToPrevious()
        }
    }

    private fun notification(): Notification {
        val tool = DotService.instance?.tool
        val title = when {
            DotService.instance == null -> "Dot is off"
            DotService.paused(this) -> "Paused"
            tool != null -> tool.title
            else -> "Music"
        }
        val text = when {
            tool != null -> "Turn dial: ${tool.forward} / ${tool.back}   ●●● wheel"
            earbuds(this) != null -> "Dial and presses work as usual"
            else -> "Hold volume up for the wheel"
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val content = RemoteViews(packageName, R.layout.notification).apply {
            setTextViewText(R.id.title, title)
            setTextViewText(R.id.text, text)
            setInt(R.id.power, "setColorFilter", if (DotService.paused(this@BudsService)) Dots.GREY else Color.WHITE)
            setOnClickPendingIntent(R.id.wheel, command(this@BudsService, WHEEL))
            setOnClickPendingIntent(R.id.power, command(this@BudsService, TOGGLE))
        }
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setColor(Dots.RED)
            .setCustomContentView(content)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    companion object {
        private const val CHANNEL = "tool"
        private const val ID = 1
        const val WHEEL = "dev.fun.dot.WHEEL"
        const val TOGGLE = "dev.fun.dot.TOGGLE"

        /** What a button in the notification or widget sends. */
        fun command(context: Context, name: String): PendingIntent = PendingIntent.getForegroundService(
            context, 0, Intent(context, BudsService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE,
        )

        private val HEADSETS = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )

        var instance: BudsService? = null
            private set

        /** Lets the open app redraw when the tool or connection changes. */
        var onChange: (() -> Unit)? = null

        /** Name of the connected headset, if there is one. */
        fun earbuds(context: Context): String? = context.getSystemService(AudioManager::class.java)
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type in HEADSETS }
            ?.productName?.toString()

        fun start(context: Context) {
            runCatching { context.startForegroundService(Intent(context, BudsService::class.java)) }
                .onFailure { android.util.Log.w("Dot", "Could not start earbud service", it) }
        }
    }
}
