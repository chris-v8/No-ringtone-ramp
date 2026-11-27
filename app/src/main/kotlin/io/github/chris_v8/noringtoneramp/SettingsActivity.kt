// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Chris (chris-v8)

package io.github.chris_v8.noringtoneramp

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.Log
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import io.github.libxposed.service.HookedTarget

/** The module's only screen, opened from Vector's module list (the app has no launcher icon). */
class SettingsActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val onServiceChanged: () -> Unit = { showStatus() }
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        status = findViewById(R.id.status)

        findViewById<RadioButton>(R.id.leave_as_is).text = option(R.string.leave_as_is, R.string.leave_as_is_summary)
        findViewById<RadioButton>(R.id.ramp_off).text = option(R.string.ramp_off, R.string.ramp_off_summary)
        val choice = findViewById<RadioGroup>(R.id.choice)
        choice.check(if (Choice.rampOff) R.id.ramp_off else R.id.leave_as_is)
        choice.setOnCheckedChangeListener { _, id -> Choice.rampOff = id == R.id.ramp_off }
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

    /** A radio button label: the option on the first line, a smaller grey explanation below it. */
    private fun option(title: Int, summary: Int): CharSequence {
        val attrs = theme.obtainStyledAttributes(intArrayOf(android.R.attr.textColorSecondary))
        val secondary = attrs.getColor(0, Color.GRAY)
        attrs.recycle()
        val text = SpannableStringBuilder(getString(title)).append('\n')
        val start = text.length
        text.append(getString(summary))
        text.setSpan(RelativeSizeSpan(0.85f), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(ForegroundColorSpan(secondary), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return text
    }

    private companion object {
        const val TAG = "NoRingtoneRamp"
        const val CONNECT_WAIT_MS = 1500L
    }
}
