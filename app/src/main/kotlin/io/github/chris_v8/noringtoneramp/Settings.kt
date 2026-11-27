// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Chris (chris-v8)

package io.github.chris_v8.noringtoneramp

/** The one setting, shared by the settings screen and the hook. */
object Settings {
    /**
     * Vector remote file holding the setting: one character, `1` to ring at the set volume straight away, `0` to
     * leave ColorOS's fade-in alone. The settings screen writes it and the hook reads it on every incoming call.
     *
     * A file rather than Vector's remote preferences: system server reads those once and relies on Vector to send
     * changes, and Vector v2.2 stops sending them to system server once it refreshes its module list after boot.
     */
    const val FILE = "ramp_off"

    const val ON = '1'
    const val OFF = '0'

    /** Installing and enabling the module is enough to turn the fade-in off. */
    const val RAMP_OFF_DEFAULT = true
}
