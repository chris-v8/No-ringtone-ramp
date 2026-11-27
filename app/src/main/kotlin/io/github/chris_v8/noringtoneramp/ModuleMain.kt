// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Chris (chris-v8)

package io.github.chris_v8.noringtoneramp

import android.content.SharedPreferences
import android.media.Ringtone
import android.os.Handler
import android.util.Log
import io.github.libxposed.api.XposedInterface.ExceptionMode
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.lang.reflect.Field
import java.util.Collections
import java.util.WeakHashMap

/**
 * Lets incoming calls ring at the set ring volume straight away on ColorOS.
 *
 * ColorOS's Telecom (TelecomQcom.apk, running inside system server) fades every incoming call's ringtone in.
 * `AbstractAsyncRingtonePlayer.handleRepeat(Ringtone, Handler, boolean)` starts the ringtone; the first time it runs
 * for a call, while `mFadeUpUsed` is false and the ring volume is above 1, it sets the ringtone's volume to 0, sets
 * `mFadeUpUsed` and raises the volume every 500 ms through a fixed table: 10 steps from 6 % at ring volume 9 to 16,
 * 4 steps at 2 to 8. `mFadeUpUsed` is cleared again when the ringer stops. No setting turns this off; the Android
 * "ramping ringer" (`apply_ramping_ringer`) is a separate feature and is already off on ColorOS.
 *
 * When the user has chosen to turn ramping off, the hook marks the fade-in as already done before ColorOS's method
 * runs, so the ringtone keeps its normal full volume. Everything else in that method (vibration, VIP contacts,
 * repeating the ringtone) runs unchanged. With "leave as is" chosen, or on any error, ColorOS's code runs as before.
 */
class ModuleMain : XposedModule() {

    /** Telecom class loaders already hooked. Normally Telecom is loaded once per boot. */
    private val hookedLoaders: MutableSet<ClassLoader> = Collections.newSetFromMap(WeakHashMap())

    @Volatile
    private var settings: SharedPreferences? = null

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName != TELECOM_PACKAGE) return
        // Never let a problem here escape: an exception in system server restarts the phone.
        try {
            val loader = param.classLoader
            val isNew = synchronized(hookedLoaders) { hookedLoaders.add(loader) }
            if (isNew) hookFadeIn(loader)
        } catch (t: Throwable) {
            log(Log.ERROR, LOG_TAG, "Could not install the hook; the ringtone keeps fading in", t)
        }
        // Read the settings once now, so the first call doesn't have to wait for them.
        readSettings()
    }

    private fun hookFadeIn(classLoader: ClassLoader) {
        val player = classLoader.loadClass(RINGTONE_PLAYER)
        val handleRepeat = player.getDeclaredMethod(
            "handleRepeat", Ringtone::class.java, Handler::class.java, Boolean::class.javaPrimitiveType,
        )
        // Look everything up now, so a ColorOS update that changes the code disables the module cleanly.
        val fadeUpUsed: Field = player.getDeclaredField("mFadeUpUsed").apply {
            check(type == Boolean::class.javaPrimitiveType) { "$RINGTONE_PLAYER.mFadeUpUsed is not a boolean" }
            isAccessible = true
        }

        hook(handleRepeat)
            // If the hooker throws before proceed(), ColorOS's original method runs as if there were no hook.
            .setExceptionMode(ExceptionMode.PROTECTIVE)
            .intercept { chain ->
                val self = chain.thisObject
                // mFadeUpUsed is false only on the first run for a call, so the setting is read once per call.
                if (!fadeUpUsed.getBoolean(self) && isRampOff()) {
                    fadeUpUsed.setBoolean(self, true)
                    log(Log.INFO, LOG_TAG, "Incoming call rings at the set volume (fade-in skipped)")
                }
                chain.proceed()
            }
        log(Log.INFO, LOG_TAG, "Hooked ${player.name}.${handleRepeat.name}")
    }

    /** The user's choice. If Vector can't give us the settings, ColorOS's fade-in stays. */
    private fun isRampOff(): Boolean {
        val prefs = settings ?: readSettings() ?: return false
        return prefs.getBoolean(Settings.RAMP_OFF, Settings.RAMP_OFF_DEFAULT)
    }

    private fun readSettings(): SharedPreferences? = try {
        // Vector keeps these in memory and updates them when the settings screen changes them.
        getRemotePreferences(Settings.GROUP).also { settings = it }
    } catch (t: Throwable) {
        log(Log.WARN, LOG_TAG, "Could not read the settings; the ringtone keeps fading in", t)
        null
    }

    private companion object {
        const val TELECOM_PACKAGE = "com.android.server.telecom"
        const val RINGTONE_PLAYER = "com.android.server.telecom.AbstractAsyncRingtonePlayer"

        // With no tag, Vector writes the lines under its own tag (prefixed with the module package), and only those
        // are kept in the Vector module log; a tag of our own would reach logcat only.
        val LOG_TAG: String? = null
    }
}
