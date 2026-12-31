// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import java.util.Calendar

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
        val seasonal: Boolean = false,
    ) {
        PRISM("IconPrism", "Prism", app.spectra.tweaker.R.mipmap.ic_launcher, isDefault = true),
        MONOGRAM("IconMonogram", "Light Loop", app.spectra.tweaker.R.mipmap.ic_launcher_monogram),
        PINWHEEL("IconPinwheel", "Pinwheel", app.spectra.tweaker.R.mipmap.ic_launcher_pinwheel),
        FROST("IconFrost", "Frost Prism", app.spectra.tweaker.R.mipmap.ic_launcher_frost, seasonal = true),
        CHRISTMAS("IconChristmas", "Christmas", app.spectra.tweaker.R.mipmap.ic_launcher_christmas, seasonal = true),
    }

    // Alias class names are resolved against the manifest namespace, not the (possibly suffixed) applicationId.
    private const val NAMESPACE = "app.spectra.tweaker"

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

    private fun prefs(context: Context) = context.getSharedPreferences("spectra_app_icon", Context.MODE_PRIVATE)

    /** Christmas (Santa cap) from 20 Dec to 1 Jan, Frost Prism (snow cap) from 1–19 Dec and 2 Jan to end of February. */
    fun seasonFor(today: Calendar = Calendar.getInstance()): Variant? = when (today.get(Calendar.MONTH)) {
        Calendar.DECEMBER -> if (today.get(Calendar.DAY_OF_MONTH) >= 20) Variant.CHRISTMAS else Variant.FROST
        Calendar.JANUARY -> if (today.get(Calendar.DAY_OF_MONTH) == 1) Variant.CHRISTMAS else Variant.FROST
        Calendar.FEBRUARY -> Variant.FROST
        else -> null
    }

    fun seasonalEnabled(context: Context) = prefs(context).getBoolean("seasonal", true)

    fun setSeasonalEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("seasonal", enabled).apply()
        applySeason(context)
    }

    /**
     * Switches to the season's icon, or back to the user's own once it ends. Call when the app leaves the
     * screen: changing the launcher alias while it is open can close it on some phones.
     */
    fun applySeason(context: Context) {
        val now = current(context)
        if (!now.seasonal) prefs(context).edit().putString("chosen", now.name).apply()
        val chosen = Variant.entries.firstOrNull { it.name == prefs(context).getString("chosen", null) }
            ?: Variant.PRISM
        val target = seasonFor().takeIf { seasonalEnabled(context) } ?: chosen
        if (target != now) set(context, target)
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
