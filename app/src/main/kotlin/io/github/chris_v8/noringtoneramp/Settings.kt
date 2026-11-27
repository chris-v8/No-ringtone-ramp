// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Chris (chris-v8)

package io.github.chris_v8.noringtoneramp

/** The one setting, shared by the settings screen and the hook. */
object Settings {
    /** Vector's remote preferences group the settings screen writes and the hook reads. */
    const val GROUP = "settings"

    /** true: ring at the set volume straight away. false: leave ColorOS's fade-in alone. */
    const val RAMP_OFF = "ramp_off"

    /** Installing and enabling the module is enough to turn the fade-in off. */
    const val RAMP_OFF_DEFAULT = true
}
