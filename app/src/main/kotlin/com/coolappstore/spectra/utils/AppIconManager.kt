// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches the launcher icon by enabling exactly one `<activity-alias>` declared in the manifest.
 * All variants are Material You adaptive icons (dynamic accent colors + monochrome themed layer).
 */
object AppIconManager {

    enum class Variant(
        val alias: String,
        val label: String,
        val mipmap: Int,
        val isDefault: Boolean = false,
    ) {
        PRISM("IconPrism", "Prism", com.coolappstore.spectra.R.mipmap.ic_launcher, isDefault = true),
        MONOGRAM("IconMonogram", "Monogram", com.coolappstore.spectra.R.mipmap.ic_launcher_monogram),
        PINWHEEL("IconPinwheel", "Pinwheel", com.coolappstore.spectra.R.mipmap.ic_launcher_pinwheel),
    }

    // Alias class names are resolved against the manifest namespace, not the (possibly suffixed) applicationId.
    private const val NAMESPACE = "com.coolappstore.spectra"

    private fun component(context: Context, v: Variant) =
        ComponentName(context.packageName, "$NAMESPACE.${v.alias}")

    fun current(context: Context): Variant {
        val pm = context.packageManager
        return Variant.entries.firstOrNull {
            when (pm.getComponentEnabledSetting(component(context, it))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> it.isDefault
                else -> false
            }
        } ?: Variant.PRISM
    }

    fun set(context: Context, variant: Variant) {
        val pm = context.packageManager
        // Enable the new one first so there is never a moment without a launcher entry.
        pm.setComponentEnabledSetting(
            component(context, variant),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        Variant.entries.filter { it != variant }.forEach {
            pm.setComponentEnabledSetting(
                component(context, it),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
