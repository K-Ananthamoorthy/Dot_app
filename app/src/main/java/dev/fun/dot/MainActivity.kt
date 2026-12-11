package dev.`fun`.dot

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var pause: TextView
    private lateinit var buds: FrameLayout
    private lateinit var photo: ImageView
    private lateinit var shut: ImageView
    private lateinit var alone: ImageView
    private var link: BudsLink? = null
    private var linkName: String? = null
    private var report: BudsState? = null
    /** Whether there are shut and buds-only pictures for what is shown. */
    private var hasShut = false
    private lateinit var dial: DialArt
    private lateinit var popup: Popup
    private lateinit var content: LinearLayout
    private var splash: Splash? = null
    private lateinit var connection: TextView
    private lateinit var battery: Meter
    private lateinit var volume: Meter
    private lateinit var toolName: DotText
    private lateinit var tools: LinearLayout
    private lateinit var legend: LinearLayout
    private lateinit var hint: TextView
    private lateinit var drawer: Drawer
    private var shown: Look? = null
    /** Until then, a freshly opened case is not yet taken to mean the buds are out. */
    private var holdShutUntil = 0L
    private lateinit var setup: TextView

    private val prefs by lazy { getSharedPreferences(DotService.PREFS, Context.MODE_PRIVATE) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }

    /** Volume and earbud battery changes while the screen is open. */
    private val changes = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = refresh()
    }
    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(28), dp(20), dp(28), dp(20))
            fitsSystemWindows = false
        }
        page.setOnApplyWindowInsetsListener { view, insets ->
            @Suppress("DEPRECATION")
            view.setPadding(
                dp(28), insets.systemWindowInsetTop + dp(20), dp(28), insets.systemWindowInsetBottom + dp(20),
            )
            @Suppress("DEPRECATION")
            drawer.setInsets(insets.systemWindowInsetTop, insets.systemWindowInsetBottom)
            @Suppress("DEPRECATION")
            popup.setInsets(insets.systemWindowInsetBottom)
            insets
        }

        val header = row()
        val name = DotText(this, 4f).apply {
            text = "DOT"
            contentDescription = "Dot menu"
            setPadding(0, 0, 0, 0)
        }
        header.addView(name, LinearLayout.LayoutParams(dp(80), LinearLayout.LayoutParams.WRAP_CONTENT))
        name.setOnClickListener { openMenu() }
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        pause = text("", 13, Dots.GREY).apply {
            setPadding(dp(16), dp(8), 0, dp(8))
            setOnClickListener { togglePause() }
        }
        header.addView(pause)
        page.addView(header)

        // The picture takes whatever room is left, so the page never scrolls.
        photo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Earbuds"
        }
        shut = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Earbuds case, closed"
        }
        alone = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Earbuds"
        }
        dial = DialArt(this)
        buds = FrameLayout(this).apply {
            addView(alone)
            addView(shut)
            addView(photo)
            addView(dial)
        }
        buds.setOnClickListener { bounce(buds, 1.08f) }
        page.addView(buds, LinearLayout.LayoutParams(MATCH, 0, 1f))

        connection = text("", 13, Color.WHITE).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        page.addView(connection)

        val meters = row()
        battery = Meter(this, Meter.Kind.BATTERY)
        volume = Meter(this, Meter.Kind.VOLUME)
        meters.addView(battery, weighted())
        meters.addView(volume, weighted().apply { marginStart = dp(24) })
        page.add(meters, 28)

        // The wheel mark is part of the heading, and the whole of it opens the wheel.
        toolName = DotText(this, 5f).apply {
            centred = true
            wheel = true
            setOnClickListener {
                bounce(this, 0.94f)
                DotService.instance?.openNow() ?: permissions().firstOrNull()?.let { explain(it) }
            }
        }
        page.add(toolName, 40)
        tools = row()
        Tool.entries.forEach { tool ->
            tools.addView(
                text(tool.title, 12, Dots.GREY).apply {
                    tag = tool
                    gravity = Gravity.CENTER
                    setPadding(0, dp(12), 0, dp(12))
                    setOnClickListener {
                        val service = DotService.instance ?: return@setOnClickListener
                        service.pick(tool)
                        refresh()
                    }
                },
                weighted(),
            )
        }
        page.add(tools, 10)
        legend = row()
        page.add(legend, 18)
        hint = text("", 12, Dots.GREY).apply { gravity = Gravity.CENTER }
        page.add(hint, 14)

        setup = text("", 13, Dots.RED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        }
        page.addView(setup)

        content = page
        drawer = Drawer(this) { watchBack() }
        popup = Popup(this) { watchBack() }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(page)
            addView(drawer)
            addView(popup)
        })
        if (savedInstanceState == null) playSplash() else enter(page)

        if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 2)
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(VOLUME_CHANGED).apply { addAction(BATTERY_CHANGED) }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(changes, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(changes, filter)
        }
        audio.registerAudioDeviceCallback(devices, null)
        BudsService.onChange = { refresh() }
    }

    private fun playSplash() {
        if (splash != null) return
        content.alpha = 0f
        val root = content.parent as FrameLayout
        splash = Splash(this) {
            root.removeView(splash)
            splash = null
        }.also {
            root.addView(it)
            it.post { it.play() }
        }
        // The page starts rising as the view dives through the red dot.
        content.postDelayed({
            content.alpha = 1f
            enter(content)
        }, 1650)
    }

    override fun onStop() {
        unregisterReceiver(changes)
        audio.unregisterAudioDeviceCallback(devices)
        BudsService.onChange = null
        dropLink()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (DotService.instance != null) BudsService.start(this)
        refresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refresh()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        BudsService.instance?.sync()
        refresh()
    }

    private fun togglePause() {
        val paused = !DotService.paused(this)
        DotService.instance?.setPaused(paused) ?: prefs.edit().putBoolean(DotService.PAUSED, paused).apply()
        refresh()
    }

    private fun refresh() {
        val paused = DotService.paused(this)
        val name = BudsService.earbuds(this)
        val tool = DotService.instance?.tool

        pause.text = if (paused) "Resume" else "Pause"
        if (name != null) prefs.edit().putString(LAST_NAME, name).apply()
        val known = name ?: prefs.getString(LAST_NAME, null)
        connection.text = when {
            name != null -> "● $name"
            known != null -> "○ $known"
            else -> "○ Not connected"
        }
        // Lit and glowing while connected, greyed out otherwise.
        connection.setTextColor(if (name != null) Color.WHITE else 0xFF55555A.toInt())
        connection.setShadowLayer(if (name != null) dp(12).toFloat() else 0f, 0f, 0f, Color.WHITE)

        followBuds(name)
        val state = report
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val level = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max).roundToInt()
        // With the lid open the case matters; with the buds out, the volume does.
        val own = state?.buds
        battery.show(own?.level ?: name?.let { Buds.battery(this, it) }, own?.charging == true)
        if (state != null && state.inCase) {
            volume.show(state.case?.level, state.case?.charging == true, Meter.Kind.CASE)
        } else {
            volume.show(level, kind = Meter.Kind.VOLUME)
        }

        toolName.text = if (paused) "PAUSED" else (tool ?: Tool.MUSIC).title.uppercase()
        for (i in 0 until tools.childCount) {
            val item = tools.getChildAt(i) as TextView
            val on = if (item.tag == Tool.TORCH) DotService.torchLit else item.tag == (tool ?: Tool.MUSIC)
            item.setTextColor(if (on) Color.WHITE else Dots.GREY)
            item.text = (item.tag as Tool).title + if (on) "\n●" else "\n "
        }
        showLegend(
            when {
                paused -> emptyList()
                tool == null -> listOf("●" to "play / pause", "●●" to "next", "●●●" to "previous")
                else -> listOf("●" to "play / pause", "●●" to "next track", "●●●" to "wheel")
            },
        )
        hint.text = when {
            paused -> "Pinches and volume keys work as normal."
            tool == null -> "Turn the dial for volume"
            else -> "Turn the dial: ${tool.forward} / ${tool.back}"
        }
        showPicture(name)
        showSetup()
        showLook(
            name,
            when {
                name == null -> Look.SHUT
                // Only say "in the case" when the buds say so.
                state?.inCase == true -> Look.CASE
                else -> Look.OUT
            },
        )
        if (drawer.isOpen) fillMenu()
    }

    /** Three columns: the pinches on top, what they do underneath. */
    private fun showLegend(items: List<Pair<String, String>>) {
        legend.removeAllViews()
        items.forEach { (dots, meaning) ->
            val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            column.addView(text(dots, 14, Color.WHITE).apply { gravity = Gravity.CENTER })
            column.add(text(meaning, 12, Dots.GREY).apply { gravity = Gravity.CENTER }, 6)
            legend.addView(column, weighted())
        }
    }

    /** A quick swell (or dip) that springs back, to answer a tap. */
    private fun bounce(view: View, to: Float) {
        view.animate().scaleX(to).scaleY(to).setStartDelay(0).setDuration(110)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(340)
                    .setInterpolator(OvershootInterpolator(3f)).withEndAction(null).start()
            }.start()
    }

    /** Everything rises into place, one after the other, and the buds settle last. */
    private fun enter(page: LinearLayout) {
        for (i in 0 until page.childCount) {
            val child = page.getChildAt(i)
            if (child === buds) continue
            child.alpha = 0f
            child.translationY = dp(28).toFloat()
            child.animate().alpha(1f).translationY(0f).setStartDelay(i * 70L).setDuration(450)
                .setInterpolator(DecelerateInterpolator(2f)).start()
        }
        buds.alpha = 0f
        buds.scaleX = 0.7f
        buds.scaleY = 0.7f
        buds.rotation = -8f
        buds.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0f).setStartDelay(120).setDuration(800)
            .setInterpolator(OvershootInterpolator(1.2f)).start()
    }

    /** The case shut, open with the buds in it, or the buds on their own. */
    private enum class Look { SHUT, CASE, OUT }

    private fun picture(look: Look): View = when {
        !hasShut -> photo
        look == Look.SHUT -> shut
        look == Look.OUT -> alone
        else -> photo
    }

    private fun showLook(name: String?, look: Look) {
        // The first reports after the lid opens can leave the case out, which reads
        // as "buds out". Stay shut for a moment unless they say they are in it.
        val justOpened = shown == null
        if (hasShut && name != null && look != Look.CASE && (justOpened || shown == Look.SHUT)) {
            val now = SystemClock.elapsedRealtime()
            if (holdShutUntil == 0L) {
                // Longer behind the opening animation, which hides the wait anyway.
                val wait = if (splash != null) 2100L else if (justOpened) 1500L else SETTLE_MS
                holdShutUntil = now + wait
                photo.postDelayed({ refresh() }, wait)
            }
            if (now < holdShutUntil) {
                if (justOpened) settle(Look.SHUT)
                shown = Look.SHUT
                return
            }
        }
        if (name == null) holdShutUntil = 0L
        val before = shown
        shown = look
        if (before == null) return settle(look)
        if (before == look) return
        if (!hasShut) {
            val level = if (look == Look.SHUT) DIMMED else 1f
            listOf(photo, dial).forEach { it.animate().alpha(level).setDuration(450).start() }
            return
        }
        crossTo(before, look)
        if (before == Look.SHUT || look == Look.SHUT) {
            connection.alpha = 0f
            connection.translationY = dp(14).toFloat()
            connection.animate().alpha(1f).translationY(0f).setStartDelay(0).setDuration(400).start()
        }
    }

    /** Puts the pictures where they belong, without moving. */
    private fun settle(look: Look) {
        listOf(photo, shut, alone, dial).forEach {
            it.animate().cancel()
            it.scaleX = 1f
            it.scaleY = 1f
            it.translationY = 0f
        }
        val here = picture(look)
        listOf(photo, shut, alone).forEach { it.alpha = if (it === here) 1f else 0f }
        if (!hasShut && look == Look.SHUT) photo.alpha = DIMMED
        dial.alpha = if (look == Look.SHUT) DIMMED else 1f
    }

    /** Opening grows towards you, shutting settles back, and lifted buds rise out of the case. */
    private fun crossTo(from: Look, to: Look) {
        val going = picture(from)
        val coming = picture(to)
        listOf(photo, shut, alone).filter { it !== going && it !== coming }.forEach {
            it.animate().cancel()
            it.alpha = 0f
        }
        val forward = to.ordinal > from.ordinal
        going.animate().alpha(0f).scaleX(if (forward) 1.06f else 0.9f).scaleY(if (forward) 1.06f else 0.9f)
            .translationY(0f).setStartDelay(0).setDuration(320).setInterpolator(DecelerateInterpolator()).start()
        coming.scaleX = if (forward) 0.86f else 1.08f
        coming.scaleY = coming.scaleX
        coming.translationY = if (to == Look.OUT) dp(36).toFloat() else 0f
        coming.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setStartDelay(140).setDuration(560)
            .setInterpolator(if (forward) OvershootInterpolator(1.6f) else DecelerateInterpolator(2f)).start()
    }

    /** Keeps a battery link to Nothing and CMF buds while the app is on screen. */
    @SuppressLint("MissingPermission")
    private fun followBuds(name: String?) {
        if (name == null || Products.find(name) == null) return dropLink()
        if (name == linkName) return
        dropLink()
        val device = Buds.device(this, name) ?: return
        linkName = name
        link = BudsLink(device) { state ->
            if (state != report) {
                report = state
                refresh()
            }
        }
    }

    private fun dropLink() {
        link?.close()
        link = null
        linkName = null
        report = null
    }

    private val back by lazy { OnBackInvokedCallback { closeTop() } }
    private var backWatched = false

    private fun closeTop() = if (popup.isOpen) popup.shut() else drawer.shut()

    /** Catches the back gesture only while the menu or a sheet is open. */
    private fun watchBack() {
        if (Build.VERSION.SDK_INT < 33) return
        val wanted = drawer.isOpen || popup.isOpen
        if (wanted == backWatched) return
        backWatched = wanted
        if (wanted) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back)
        } else {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(back)
        }
    }

    @Deprecated("Only used below Android 13")
    override fun onBackPressed() {
        if (drawer.isOpen || popup.isOpen) closeTop() else @Suppress("DEPRECATION") super.onBackPressed()
    }

    private fun openMenu() {
        fillMenu()
        drawer.open()
        watchBack()
    }

    private fun fillMenu() {
        fun entry(permission: Permission) = Entry(
            permission.title,
            if (permission.on) "On" else "Off",
            warn = !permission.on && permission.required,
        ) { explain(permission) }

        val (required, optional) = permissions().partition { it.required }
        val name = BudsService.earbuds(this)
        val product = product(name)
        val earbuds = buildList {
            add(Entry(name ?: "Not connected"))
            if (product != null) {
                val chosen = colour(product)
                add(
                    Entry("Colour", product.colours[chosen].first) {
                        popup.show(
                            "Colour",
                            choices = product.colours.mapIndexed { i, (title, _) ->
                                Choice(title, i == chosen) { save("colour_${product.key}", i) }
                            },
                        )
                        watchBack()
                    },
                )
            }
        }
        drawer.fill(
            listOf(
                "EARBUDS" to earbuds,
                "HOME SCREEN" to listOf(Entry("Add widget", "→") {
                    popup.show(
                        "Add widget",
                        choices = listOf(
                            Choice("Large, with the buds", false) { addWidget(DotWidget::class.java) },
                            Choice("Square", false) { addWidget(DotSquareWidget::class.java) },
                        ),
                    )
                    watchBack()
                }),
                "WHEEL" to listOf(
                    Entry("Volume buttons", if (DotService.keysOn(this@MainActivity)) "On" else "Off") {
                        popup.show(
                            "Volume buttons",
                            "When on, hold volume up for the wheel and tap the buttons to scroll.",
                            choices = listOf("Off", "On").mapIndexed { i, title ->
                                Choice(title, (i == 1) == DotService.keysOn(this)) { save(DotService.KEYS, i) }
                            },
                        )
                        watchBack()
                    },
                    Entry("Controls", "→") {
                        popup.show(
                            "Controls",
                            rows = listOf(
                                "Press once" to "Play / pause",
                                "Press twice" to "Next track",
                                "Three, in Music" to "Previous track",
                                "Three, in Scroll" to "Open the wheel",
                                "Turn, in Music" to "Volume",
                                "Turn, in Scroll" to "Next / previous",
                                "Hold volume up" to "Open or pick",
                                "Hold volume down" to "Back to Music",
                            ),
                            note = "In Music, change mode here in the app or from the Wheel button " +
                                "in the notification. Holding the volume buttons works only when " +
                                "Volume buttons is on.",
                        )
                        watchBack()
                    },
                ),
                "REQUIRED" to required.map(::entry),
                "OPTIONAL" to optional.map(::entry),
            ),
            "v${packageManager.getPackageInfo(packageName, 0).versionName}",
        )
    }

    private fun addWidget(widget: Class<*>) {
        val widgets = getSystemService(AppWidgetManager::class.java)
        if (widgets.isRequestPinAppWidgetSupported) {
            widgets.requestPinAppWidget(ComponentName(this, widget), null, null)
        } else {
            popup.show("Add widget", "Long-press your home screen, choose Widgets, then Dot.")
            watchBack()
        }
    }

    private fun save(key: String, value: Int) {
        // The widget shows the picture and colour too.
        prefs.edit().putInt(key, value).apply()
        DotWidget.update(this)
        refresh()
    }

    /** Permissions, in the order they matter, each with a few words on why. */
    private class Permission(
        val title: String,
        val why: String,
        val required: Boolean,
        val on: Boolean,
        val note: String? = null,
        val action: () -> Unit,
    )

    private fun permissions(): List<Permission> {
        val appInfo = {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
        }
        val restricted = "If the switch is greyed out, open App info, tap the three dots " +
            "and choose Allow restricted settings."
        return listOf(
            Permission(
                "Accessibility",
                "Draws the wheel, swipes for you and listens for the volume keys. " +
                    "It does not read what is on your screen.",
                true, serviceOn(), restricted,
            ) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            Permission(
                "Notification access",
                "Lets your pinches keep controlling music while Dot listens to the earbuds. " +
                    "Dot does not read your notifications.",
                true, notesOn(), restricted,
            ) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            Permission(
                "Notifications",
                "Shows which tool is on, with buttons to open the wheel or stop it.",
                false, canNotify(),
            ) {
                if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                } else {
                    appInfo()
                }
            },
            Permission(
                "Nearby devices",
                "Reads the earbud battery level.",
                false, Build.VERSION.SDK_INT < 31 || granted(Manifest.permission.BLUETOOTH_CONNECT),
            ) {
                if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) {
                    requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 2)
                } else {
                    appInfo()
                }
            },
        )
    }

    private fun explain(permission: Permission) = popup.show(
        permission.title,
        permission.why,
        note = permission.note,
        button = if (permission.on) "Manage" else "Allow",
        onButton = permission.action,
    ).also { watchBack() }

    /** One line for the next permission Dot cannot work without. */
    private fun showSetup() {
        val missing = permissions().firstOrNull { it.required && !it.on }
        setup.visibility = if (missing == null) View.GONE else View.VISIBLE
        setup.text = missing?.let { "Allow ${it.title.lowercase()} →" }
        setup.setOnClickListener { missing?.let { explain(it) } }
    }

    /** The product for the connected name, or for the last one seen when nothing is connected. */
    private fun product(name: String?): Product? =
        if (name == null) Products.byKey(prefs.getString(LAST_PRODUCT, null)) else Products.find(name)

    private fun colour(product: Product) =
        prefs.getInt("colour_${product.key}", 0).coerceIn(0, product.colours.lastIndex)

    /** The photos of what is connected, or the drawn dial if there are none. */
    private fun showPicture(name: String?) {
        val product = product(name)
        if (name != null && product != null) prefs.edit().putString(LAST_PRODUCT, product.key).apply()
        val had = hasShut
        hasShut = product != null && product.closed.isNotEmpty()
        photo.visibility = if (product != null) View.VISIBLE else View.GONE
        shut.visibility = if (hasShut) View.VISIBLE else View.GONE
        alone.visibility = if (hasShut) View.VISIBLE else View.GONE
        dial.visibility = if (product != null) View.GONE else View.VISIBLE
        product?.let {
            photo.setImageResource(it.colours[colour(it)].second)
            if (hasShut) {
                shut.setImageResource(it.closed[colour(it)])
                alone.setImageResource(it.alone[colour(it)])
            }
        }
        // A different kind of product starts from where it already is.
        if (had != hasShut) shown?.let { settle(it) }
    }

    private fun serviceOn(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val mine = ComponentName(this, DotService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == mine }
    }

    private fun notesOn() = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        ?.split(':')?.any { ComponentName.unflattenFromString(it) == ComponentName(this, DotNotes::class.java) } == true

    private fun granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun canNotify() =
        (Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)) &&
            getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }

    private fun weighted() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun LinearLayout.add(view: View, top: Int) = addView(
        view,
        LinearLayout.LayoutParams(MATCH, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) },
    )

    private fun text(value: String, size: Int, color: Int) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        typeface = Typeface.MONOSPACE
        setTextColor(color)
    }

    private companion object {
        const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
        const val LAST_PRODUCT = "product"
        const val LAST_NAME = "name"
        const val DIMMED = 0.35f
        const val SETTLE_MS = 2800L
        const val VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        const val BATTERY_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    }
}
