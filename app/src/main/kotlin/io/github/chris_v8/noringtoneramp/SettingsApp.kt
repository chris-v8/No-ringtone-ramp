// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Chris (chris-v8)

package io.github.chris_v8.noringtoneramp

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.material.color.DynamicColors
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArraySet

class SettingsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Wallpaper-based Material 3 colours, where the phone supports them.
        DynamicColors.applyToActivitiesIfAvailable(this)
        Choice.init(this)
    }
}

/**
 * The user's choice, as the settings screen sees it. The app keeps its own copy and mirrors it into a Vector remote
 * file ([Settings.FILE]), which the hook in system server reads on every incoming call. Vector connects to the app by
 * itself when the module is enabled; until then (or if it never is) [service] stays null.
 */
object Choice {
    private const val TAG = "NoRingtoneRamp"
    private const val KEY_RAMP_OFF = "ramp_off"

    private lateinit var local: SharedPreferences
    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    @Volatile
    var service: XposedService? = null
        private set

    fun init(context: Context) {
        local = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                this@Choice.service = service
                copyTo(service)
                notifyChanged()
            }

            override fun onServiceDied(service: XposedService) {
                if (this@Choice.service === service) this@Choice.service = null
                notifyChanged()
            }
        })
    }

    var rampOff: Boolean
        get() = local.getBoolean(KEY_RAMP_OFF, Settings.RAMP_OFF_DEFAULT)
        set(value) {
            local.edit().putBoolean(KEY_RAMP_OFF, value).apply()
            service?.let(::copyTo)
        }

    /** Called on the main thread whenever Vector connects or goes away. */
    fun addListener(listener: () -> Unit) = listeners.add(listener)

    fun removeListener(listener: () -> Unit) = listeners.remove(listener)

    private fun notifyChanged() = main.post { listeners.forEach { it() } }

    private fun copyTo(service: XposedService) {
        try {
            // Vector opens the file for reading and writing without truncating it; the content is always one byte.
            service.openRemoteFile(Settings.FILE).use { file ->
                FileOutputStream(file.fileDescriptor).write((if (rampOff) Settings.ON else Settings.OFF).code)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Can't save the setting to Vector", t)
        }
    }
}
