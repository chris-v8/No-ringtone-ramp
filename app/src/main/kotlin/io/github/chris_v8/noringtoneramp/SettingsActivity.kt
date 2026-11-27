// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Chris (chris-v8)

package io.github.chris_v8.noringtoneramp

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Switch
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch
import io.github.libxposed.service.HookedTarget

/** The module's only screen, opened from Vector's module list (the app has no launcher icon). */
class SettingsActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val onServiceChanged: () -> Unit = { showStatus() }
    private lateinit var moduleSwitch: MaterialSwitch
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the status bar so it takes the screen's colour; the layout keeps clear of it.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        moduleSwitch = findViewById(R.id.module_switch)
        status = findViewById(R.id.status)

        // On: the module skips ColorOS's fade-in. Off: the ringtone fades in, as without the module.
        moduleSwitch.isChecked = Choice.rampOff
        moduleSwitch.setOnCheckedChangeListener { _, isChecked -> Choice.rampOff = isChecked }

        val row = findViewById<View>(R.id.module_row)
        row.setOnClickListener { moduleSwitch.toggle() }
        // Screen readers announce the row as one switch with its title, both descriptions and its state.
        row.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = Switch::class.java.name
                info.isCheckable = true
                info.isChecked = moduleSwitch.isChecked
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Choice.addListener(onServiceChanged)
        if (Choice.service != null) {
            showStatus()
        } else {
            // Vector connects a moment after the app starts; only complain if it doesn't.
            status.text = ""
            handler.postDelayed(::showStatus, CONNECT_WAIT_MS)
        }
    }

    override fun onStop() {
        Choice.removeListener(onServiceChanged)
        handler.removeCallbacksAndMessages(null)
        super.onStop()
    }

    private fun showStatus() {
        handler.removeCallbacksAndMessages(null)
        val service = Choice.service
        status.setText(
            when {
                service == null -> R.string.status_not_connected
                else -> try {
                    // The module's scope is the system only, so every running target is system server.
                    val states = service.runningTargets.map { it.state }
                    when {
                        HookedTarget.State.UP_TO_DATE in states -> R.string.status_active
                        HookedTarget.State.STALE in states -> R.string.status_stale
                        states.isEmpty() -> R.string.status_restart
                        else -> R.string.status_failed
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Can't ask Vector where the module runs", t)
                    R.string.status_connected
                }
            },
        )
    }

    private companion object {
        const val TAG = "NoRingtoneRamp"
        const val CONNECT_WAIT_MS = 1500L
    }
}
