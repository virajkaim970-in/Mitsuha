package com.mitsuha.island

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    private val lavender = Color.rgb(183, 156, 255)
    private val density get() = resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(14, 14, 23)
        window.navigationBarColor = Color.rgb(14, 14, 23)
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        buildScreen()
        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        // Rebuild status text when returning from Android's permission screens.
        if (::statusLabel.isInitialized) updatePermissionStatus()
    }

    private lateinit var statusLabel: TextView

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(28))
            setBackgroundColor(Color.rgb(14, 14, 23))
        }
        page.addView(TextView(this).apply {
            text = "MITSUHA  ✦"
            textSize = 29f
            letterSpacing = .06f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        page.addView(TextView(this).apply {
            text = "Your music, always within reach.\nA floating music island for your favourite players."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(7), 0, dp(16))
        })

        val scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        content.addView(section("SETUP"))
        statusLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = rounded(Color.rgb(31, 29, 43), 16f)
        }
        content.addView(statusLabel, matchWrap())
        content.addView(actionButton("Enable music detection") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        content.addView(actionButton("Allow display over other apps") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else toast("Overlay permission is already enabled")
        })
        content.addView(actionButton("Start Mitsuha Island") { startIsland() })
        content.addView(actionButton("Stop Mitsuha Island") {
            stopService(Intent(this, IslandOverlayService::class.java))
            toast("Mitsuha Island stopped")
        })

        content.addView(section("ISLAND STUDIO"))
        addSlider(content, "Island width", "width", 210, 330, 270, " dp")
        addSlider(content, "Island height", "height", 48, 88, 58, " dp")
        addSlider(content, "Corner roundness", "radius", 18, 48, 32, " dp")
        addSlider(content, "Background opacity", "opacity", 55, 100, 94, "%")
        addSlider(content, "Border thickness", "border", 0, 4, 1, " dp")

        content.addView(TextView(this).apply {
            text = "ACCENT COLOUR"
            textSize = 12f
            letterSpacing = .12f
            setTextColor(lavender)
            setPadding(0, dp(20), 0, dp(9))
        })
        val palette = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "Lavender" to 0xFFB79CFF.toInt(),
            "Ocean" to 0xFF69D8E8.toInt(),
            "Rose" to 0xFFFF91B8.toInt(),
            "Mint" to 0xFF8FE3B5.toInt(),
            "Gold" to 0xFFFFD27D.toInt()
        ).forEach { (name, color) ->
            val chip = Button(this).apply {
                text = name
                textSize = 10f
                isAllCaps = false
                setTextColor(Color.rgb(20, 19, 28))
                background = rounded(color, 14f)
                setOnClickListener {
                    prefs.edit().putInt("accent", color).apply()
                    refreshIsland()
                    toast("$name theme applied")
                }
                minWidth = 0
                minimumWidth = 0
                setPadding(dp(4), dp(2), dp(4), dp(2))
            }
            palette.addView(chip, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        content.addView(palette)
        content.addView(actionButton("Reset appearance") {
            prefs.edit().clear().apply()
            buildScreen()
            refreshIsland()
            toast("Appearance reset")
        })
        content.addView(TextView(this).apply {
            text = "Mitsuha uses Android media sessions. Music controls depend on Spotify or JioSaavn exposing an active playback session. No account login or song downloads are used."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, dp(20), 0, 0)
        })
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
        updatePermissionStatus()
    }

    private fun addSlider(parent: LinearLayout, label: String, key: String, min: Int, max: Int, default: Int, suffix: String) {
        val heading = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, dp(13), 0, 0)
        }
        fun show(value: Int) { heading.text = "$label  ·  $value$suffix" }
        val current = prefs.getInt(key, default).coerceIn(min, max)
        show(current)
        parent.addView(heading)
        val slider = SeekBar(this).apply {
            this.max = max - min
            progress = current - min
            progressTintList = android.content.res.ColorStateList.valueOf(prefs.getInt("accent", lavender))
            thumbTintList = android.content.res.ColorStateList.valueOf(prefs.getInt("accent", lavender))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + min
                    show(value)
                    if (fromUser) {
                        prefs.edit().putInt(key, value).apply()
                        refreshIsland()
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        parent.addView(slider, matchWrap())
    }

    private fun updatePermissionStatus() {
        val listener = ComponentName(this, MitsuhaNotificationListener::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(listener) == true
        val overlay = Settings.canDrawOverlays(this)
        statusLabel.text = "Music detection: ${if (enabled) "Enabled ✓" else "Not enabled"}\nFloating overlay: ${if (overlay) "Allowed ✓" else "Not allowed"}"
    }

    private fun startIsland() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            toast("Allow display over other apps, then return here")
            return
        }
        val listener = ComponentName(this, MitsuhaNotificationListener::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(listener) == true
        if (!enabled) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            toast("Enable Mitsuha music detection, then start the island")
            return
        }
        val intent = Intent(this, IslandOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        toast("Mitsuha Island started")
    }

    private fun refreshIsland() {
        sendBroadcast(Intent(IslandOverlayService.ACTION_REFRESH_SETTINGS).setPackage(packageName))
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }

    private fun section(label: String) = TextView(this).apply {
        text = label
        textSize = 12f
        letterSpacing = .12f
        setTextColor(lavender)
        setPadding(0, dp(20), 0, dp(9))
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        background = rounded(Color.rgb(43, 39, 59), 15f)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { setMargins(0, dp(4), 0, dp(4)) }
    }

    private fun rounded(color: Int, radiusDp: Float) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusDp * density
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(value: Int) = (value * density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object { const val PREFS = "mitsuhasettings" }
}
