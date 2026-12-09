package dev.batteryboost

import android.app.Activity
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var setup: TextView
    private lateinit var enableSwitcher: Button
    private lateinit var failure: TextView
    private lateinit var copyFailure: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun text(size: Float = 16f) = TextView(this).apply {
            textSize = size
            setPadding(0, pad / 2, 0, pad / 2)
        }.also(column::addView)
        fun button(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }.also(column::addView)

        text(22f).text = getString(R.string.app_name)
        status = text(18f)
        setup = text()
        enableSwitcher = button("Turn on mode switcher") {
            if (!HonorPower.enableSwitcher(this)) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            refresh()
        }
        button("Add Boost tile to quick settings") { requestTile() }
        button("Boost on") { run(true) }
        button("Boost off") { run(false) }
        failure = text(13f)
        copyFailure = button("Copy failure report") {
            val report = Boost.lastFailure(this) ?: return@button
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Battery Boost failure", report))
        }

        val scroll = ScrollView(this).apply {
            addView(column)
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        HonorPower.enableSwitcher(this)
        refresh()
    }

    private fun run(on: Boolean) {
        if (!HonorPower.enableSwitcher(this)) {
            refresh()
            return
        }
        if (Boost.begin(this, on)) startActivity(HonorPower.batteryPageIntent())
        finishAndRemoveTask()
    }

    private fun requestTile() {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, BoostTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_bolt),
            mainExecutor
        ) { }
    }

    private fun refresh() {
        status.text = "Now: ${Boost.summary(this)}"
        val canWrite = HonorPower.canWriteSecure(this)
        val switcher = HonorPower.switcherEnabled(this)
        setup.text = buildString {
            appendLine(if (canWrite) "✓ Secure settings permission" else "✗ Secure settings permission. From a PC run:")
            if (!canWrite) appendLine("adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS")
            append(if (switcher) "✓ Mode switcher on" else "✗ Mode switcher off")
        }
        enableSwitcher.visibility = if (switcher) View.GONE else View.VISIBLE
        val report = Boost.lastFailure(this)
        failure.text = report?.let { "Last failed switch:\n$it" } ?: ""
        copyFailure.visibility = if (report == null) View.GONE else View.VISIBLE
    }
}
