package com.mitsuha.island

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.content.pm.ServiceInfo

class IslandOverlayService : Service() {

    companion object {
        const val ACTION_REFRESH =
            "com.mitsuha.island.REFRESH"

        const val ACTION_REFRESH_SETTINGS =
            "com.mitsuha.island.REFRESH_SETTINGS"

        const val ACTION_STOP =
            "com.mitsuha.island.STOP"

        private const val CHANNEL_ID = "mitsuhas_island"
        private const val NOTIFICATION_ID = 701

        // Default Mitsuha lavender accent
        private const val DEFAULT_ACCENT = 0xFFB99AFF.toInt()
    }

    private lateinit var windowManager: WindowManager

    private var island: LinearLayout? = null
    private var header: LinearLayout? = null
    private var details: LinearLayout? = null

    private var titleView: TextView? = null
    private var artistView: TextView? = null
    private var playView: TextView? = null
    private var artworkView: ImageView? = null

    private var params: WindowManager.LayoutParams? = null

    private var expanded = false

    private var controller: MediaController? = null
    private var sessionManager: MediaSessionManager? = null

    private var sessionsListener:
        MediaSessionManager.OnActiveSessionsChangedListener? = null

    private var registeredController: MediaController? = null

    private val prefs by lazy {
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
    }

    private val listenerComponent by lazy {
        ComponentName(this, MitsuhaNotificationListener::class.java)
    }

    private val controllerCallback =
        object : MediaController.Callback() {

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                runOnMain { renderMusic() }
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                runOnMain { renderMusic() }
            }

            override fun onSessionDestroyed() {
                runOnMain { refreshMusic() }
            }
        }

    private val receiver = object : BroadcastReceiver() {

        override fun onReceive(
            context: Context?,
            intent: Intent?
        ) {
            when (intent?.action) {
                ACTION_REFRESH -> refreshMusic()
                ACTION_REFRESH_SETTINGS -> applyAppearance()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        createNotificationChannel()
        promoteToForeground()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        createIsland()

        val filter = IntentFilter().apply {
            addAction(ACTION_REFRESH)
            addAction(ACTION_REFRESH_SETTINGS)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }

        connectSessions()
        refreshMusic()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= 26) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Mitsuha floating island",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    "Keeps the music island available while you use other apps"

                setShowBadge(false)
            }

            val manager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    private fun promoteToForeground() {

        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, IslandOverlayService::class.java)
                .setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val builder =
            if (Build.VERSION.SDK_INT >= 26) {
                Notification.Builder(this, CHANNEL_ID)
            } else {
                Notification.Builder(this)
            }

        val notification = builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Mitsuha Island is active")
            .setContentText(
                "Floating music controls are available. Tap to customize."
            )
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopIntent
            )
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createIsland() {

        val density = resources.displayMetrics.density

        val accent = prefs.getInt(
            "accent",
            DEFAULT_ACCENT
        )

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            setPadding(
                dp(9),
                dp(7),
                dp(9),
                dp(7)
            )

            background = islandBackground(accent)
            elevation = dp(12).toFloat()
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                dp(3),
                dp(1),
                dp(3),
                dp(1)
            )

            contentDescription =
                "Mitsuha music island. Double tap to expand or collapse. Drag to move."
        }

        val art = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP

            background = rounded(
                Color.rgb(54, 48, 69),
                dp(11).toFloat()
            )

            setImageResource(android.R.drawable.ic_media_play)
        }

        artworkView = art

        top.addView(
            art,
            LinearLayout.LayoutParams(
                dp(38),
                dp(38)
            ).apply {
                marginEnd = dp(10)
            }
        )

        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }

        titleView = TextView(this).apply {
            text = "Mitsuha is ready"
            textSize = 12.5f

            setTextColor(Color.WHITE)

            typeface = Typeface.create(
                "sans-serif-medium",
                Typeface.BOLD
            )

            maxLines = 1

            ellipsize =
                android.text.TextUtils.TruncateAt.END
        }

        artistView = TextView(this).apply {
            text = "Play music to begin"
            textSize = 10.5f

            setTextColor(0xFFB9B5C6.toInt())

            maxLines = 1

            ellipsize =
                android.text.TextUtils.TruncateAt.END
        }

        labels.addView(titleView)
        labels.addView(artistView)

        top.addView(
            labels,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        outer.addView(
            top,
            LinearLayout.LayoutParams(-1, -2)
        )

        header = top

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                dp(4),
                dp(8),
                dp(4),
                dp(1)
            )

            visibility = View.GONE
        }

        val source = TextView(this).apply {
            text = "MEDIA PLAYER"
            textSize = 9f
            letterSpacing = .08f

            setTextColor(0xFFAAA4BC.toInt())
        }

        controls.addView(
            source,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val previous = control("|◀") {
            controller?.transportControls?.skipToPrevious()
            refreshMusic()
        }

        playView = control("▶") {
            togglePlayback()
        }

        val next = control("▶|") {
            controller?.transportControls?.skipToNext()
            refreshMusic()
        }

        controls.addView(previous)
        controls.addView(playView)
        controls.addView(next)

        outer.addView(
            controls,
            LinearLayout.LayoutParams(-1, -2)
        )

        details = controls

        top.setOnClickListener {
            toggleExpanded()
        }

        attachDragGesture(top, outer)

        island = outer

        val width = prefs.getInt(
            "width",
            270
        ).coerceIn(210, 330)

        params = WindowManager.LayoutParams(
            (width * density).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {

            gravity =
                Gravity.TOP or Gravity.CENTER_HORIZONTAL

            y = dp(24)
        }

        try {
            windowManager.addView(outer, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun attachDragGesture(
        target: View,
        root: View
    ) {

        target.setOnTouchListener(
            object : View.OnTouchListener {

                private var downX = 0f
                private var downY = 0f

                private var originX = 0
                private var originY = 0

                private var moved = false

                override fun onTouch(
                    view: View,
                    event: MotionEvent
                ): Boolean {

                    val layout = params ?: return false

                    when (event.actionMasked) {

                        MotionEvent.ACTION_DOWN -> {

                            downX = event.rawX
                            downY = event.rawY

                            originX = layout.x
                            originY = layout.y

                            moved = false

                            return true
                        }

                        MotionEvent.ACTION_MOVE -> {

                            val dx =
                                (event.rawX - downX).toInt()

                            val dy =
                                (event.rawY - downY).toInt()

                            if (
                                kotlin.math.abs(dx) > dp(5) ||
                                kotlin.math.abs(dy) > dp(5)
                            ) {
                                moved = true
                            }

                            if (moved) {

                                val maxY =
                                    resources.displayMetrics.heightPixels -
                                        root.height - dp(12)

                                layout.x = originX + dx

                                layout.y = (
                                    originY + dy
                                ).coerceIn(
                                    dp(8),
                                    maxY.coerceAtLeast(dp(8))
                                )

                                try {
                                    windowManager.updateViewLayout(
                                        root,
                                        layout
                                    )
                                } catch (_: Exception) {
                                }
                            }

                            return true
                        }

                        MotionEvent.ACTION_UP -> {

                            if (!moved) {
                                view.performClick()
                            }

                            return true
                        }

                        MotionEvent.ACTION_CANCEL -> return true
                    }

                    return false
                }
            }
        )
    }

    private fun toggleExpanded() {

        expanded = !expanded

        details?.visibility =
            if (expanded) View.VISIBLE else View.GONE

        applyAppearance()
    }

    private fun applyAppearance() {

        val density =
            resources.displayMetrics.density

        val width = prefs.getInt(
            "width",
            270
        ).coerceIn(210, 330)

        val height = prefs.getInt(
            "height",
            58
        ).coerceIn(48, 88)

        val accent = prefs.getInt(
            "accent",
            DEFAULT_ACCENT
        )

        val radius = prefs.getInt(
            "radius",
            32
        ).coerceIn(18, 48)

        val opacity = prefs.getInt(
            "opacity",
            94
        ).coerceIn(55, 100)

        val border = prefs.getInt(
            "border",
            1
        ).coerceIn(0, 4)

        island?.background = islandBackground(
            accent,
            radius,
            opacity,
            border
        )

        header?.minimumHeight =
            (height * density).toInt()

        artworkView?.layoutParams =
            artworkView?.layoutParams?.apply {

                val artworkSize =
                    dp((height - 20).coerceAtLeast(30))

                this.width = artworkSize
                this.height = artworkSize
            }

        params?.width =
            (width * density).toInt()

        try {
            if (island?.isAttachedToWindow == true) {
                windowManager.updateViewLayout(
                    island,
                    params
                )
            }
        } catch (_: Exception) {
        }

        playView?.setTextColor(accent)
    }

    private fun islandBackground(
        accent: Int,
        radius: Int = prefs.getInt("radius", 32),
        opacity: Int = prefs.getInt("opacity", 94),
        border: Int = prefs.getInt("border", 1)
    ): GradientDrawable {

        val alpha =
            opacity.coerceIn(0, 100) * 255 / 100

        return GradientDrawable().apply {

            setColor(
                Color.argb(
                    alpha,
                    20,
                    19,
                    29
                )
            )

            cornerRadius =
                dp(radius.coerceIn(18, 48)).toFloat()

            if (border > 0) {
                setStroke(dp(border), accent)
            } else {
                setStroke(0, Color.TRANSPARENT)
            }
        }
    }

    private fun connectSessions() {

        try {

            sessionManager =
                getSystemService(MEDIA_SESSION_SERVICE)
                    as MediaSessionManager

            sessionsListener =
                MediaSessionManager.OnActiveSessionsChangedListener {
                    refreshMusic()
                }

            sessionManager?.addOnActiveSessionsChangedListener(
                sessionsListener!!,
                listenerComponent
            )

        } catch (_: SecurityException) {

            titleView?.text = "Enable music detection"

            artistView?.text =
                "Grant notification access in Mitsuha"

        } catch (_: Exception) {
        }
    }

    private fun refreshMusic() {

        try {

            val sessions =
                sessionManager?.getActiveSessions(
                    listenerComponent
                ).orEmpty()

            val selected =
                sessions.firstOrNull {
                    it.playbackState?.state ==
                        PlaybackState.STATE_PLAYING
                } ?: sessions.firstOrNull {
                    it.playbackState?.state ==
                        PlaybackState.STATE_PAUSED
                } ?: sessions.firstOrNull()

            if (registeredController !== selected) {

                try {
                    registeredController?.unregisterCallback(
                        controllerCallback
                    )
                } catch (_: Exception) {
                }

                registeredController = selected

                try {
                    selected?.registerCallback(
                        controllerCallback
                    )
                } catch (_: Exception) {
                }
            }

            controller = selected

            renderMusic()

        } catch (_: SecurityException) {

            titleView?.text = "Enable music detection"

            artistView?.text =
                "Open Mitsuha and grant access"

        } catch (_: Exception) {
        }
    }

    private fun renderMusic() {

        val current = controller
        val metadata = current?.metadata

        val title = metadata
            ?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }

        val artist = metadata
            ?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }

        titleView?.text =
            title ?: "Mitsuha is ready"

        val appName = when {

            current?.packageName?.contains(
                "spotify",
                true
            ) == true -> "Spotify"

            current?.packageName?.contains(
                "saavn",
                true
            ) == true -> "JioSaavn"

            current != null -> "Now playing"

            else -> "Play music to begin"
        }

        artistView?.text =
            if (artist != null) {
                "$artist  ·  $appName"
            } else {
                appName
            }

        val state =
            current?.playbackState?.state

        playView?.text =
            if (state == PlaybackState.STATE_PLAYING) {
                "Ⅱ"
            } else {
                "▶"
            }

        val bitmap: Bitmap? = try {

            metadata?.getBitmap(
                MediaMetadata.METADATA_KEY_ART
            ) ?: metadata?.getBitmap(
                MediaMetadata.METADATA_KEY_ALBUM_ART
            )

        } catch (_: Exception) {
            null
        }

        if (bitmap != null) {
            artworkView?.setImageBitmap(bitmap)
        } else {
            artworkView?.setImageResource(
                android.R.drawable.ic_media_play
            )
        }

        artworkView?.contentDescription =
            if (title != null) {
                "Artwork for $title"
            } else {
                "Music artwork"
            }
    }

    private fun togglePlayback() {

        val active = controller ?: run {
            refreshMusic()
            return
        }

        try {

            if (
                active.playbackState?.state ==
                PlaybackState.STATE_PLAYING
            ) {
                active.transportControls.pause()
            } else {
                active.transportControls.play()
            }

        } catch (_: SecurityException) {
        }

        island?.postDelayed(
            { refreshMusic() },
            250
        )
    }

    private fun control(
        label: String,
        action: () -> Unit
    ) = TextView(this).apply {

        text = label
        textSize = 16f

        gravity = Gravity.CENTER

        setTextColor(Color.WHITE)

        isClickable = true
        isFocusable = true

        setPadding(
            dp(12),
            dp(3),
            dp(12),
            dp(3)
        )

        setOnClickListener {
            action()
        }
    }

    private fun rounded(
        color: Int,
        radius: Float
    ) = GradientDrawable().apply {

        setColor(color)
        cornerRadius = radius
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    private fun runOnMain(block: () -> Unit) {
        android.os.Handler(mainLooper).post(block)
    }

    override fun onDestroy() {

        try {
            unregisterReceiver(receiver)
        } catch (_: Exception) {
        }

        try {
            sessionsListener?.let {
                sessionManager?.removeOnActiveSessionsChangedListener(it)
            }
        } catch (_: Exception) {
        }

        try {
            registeredController?.unregisterCallback(
                controllerCallback
            )
        } catch (_: Exception) {
        }

        try {
            island?.let {
                if (it.isAttachedToWindow) {
                    windowManager.removeView(it)
                }
            }
        } catch (_: Exception) {
        }

        island = null

        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
