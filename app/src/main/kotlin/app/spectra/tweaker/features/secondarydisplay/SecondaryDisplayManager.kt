// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.secondarydisplay

import android.app.ActivityOptions
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the active external [Presentation] outside Compose lifecycle so rotating or navigating
 * away from SecondaryDisplayScreen does not kill the external display.
 */
object SecondaryDisplayManager {

    private val _activeDisplayId = MutableStateFlow<Int?>(null)
    val activeDisplayId: StateFlow<Int?> = _activeDisplayId.asStateFlow()

    private var activePresentation: Presentation? = null

    fun getPresentationDisplays(dm: DisplayManager): List<Display> {
        val pres = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).toList()
        if (pres.isNotEmpty()) return pres
        return dm.displays.filter { it.displayId != Display.DEFAULT_DISPLAY }
    }

    fun showPresentation(
        context: Context,
        targetDisplay: Display,
        mode: String,
        content: String,
        bgColorHex: String,
    ) {
        dismiss()
        val app = context.applicationContext
        val displayCtx = app.createDisplayContext(targetDisplay)
        val bgArgb = runCatching { Color.parseColor(bgColorHex) }
            .getOrDefault(Color.parseColor("#1A1A2E"))
        val textToDraw = if (mode == "clock") content else content.ifEmpty { "Spectra" }

        val presentation = object : Presentation(displayCtx, targetDisplay) {
            private val scrollHandler = Handler(Looper.getMainLooper())
            private var scrollRunnable: Runnable? = null

            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                when (mode) {
                    "clock" -> {
                        val col = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setBackgroundColor(bgArgb)
                            setPadding(48, 48, 48, 48)
                        }
                        val clock = TextClock(context).apply {
                            format12Hour = "hh:mm"
                            format24Hour = "HH:mm"
                            textSize = 84f
                            setTextColor(Color.WHITE)
                            gravity = Gravity.CENTER
                            typeface = Typeface.DEFAULT_BOLD
                        }
                        val date = TextClock(context).apply {
                            format12Hour = "EEEE, MMM d"
                            format24Hour = "EEEE, MMM d"
                            textSize = 28f
                            setTextColor(Color.LTGRAY)
                            gravity = Gravity.CENTER
                        }
                        col.addView(clock)
                        col.addView(date)
                        if (textToDraw.isNotBlank()) {
                            val sub = TextView(context).apply {
                                text = textToDraw
                                textSize = 22f
                                setTextColor(Color.GRAY)
                                gravity = Gravity.CENTER
                                setPadding(0, 24, 0, 0)
                            }
                            col.addView(sub)
                        }
                        setContentView(col)
                    }
                    "teleprompter" -> {
                        val scroll = ScrollView(context).apply { setBackgroundColor(bgArgb) }
                        val tv = TextView(context).apply {
                            text = "$textToDraw\n\n\n"
                            textSize = 44f
                            setTextColor(Color.WHITE)
                            setPadding(64, 120, 64, 240)
                        }
                        scroll.addView(tv)
                        setContentView(scroll)
                        val r = object : Runnable {
                            override fun run() {
                                if (scroll.canScrollVertically(1)) {
                                    scroll.scrollBy(0, 2)
                                    scrollHandler.postDelayed(this, 30L)
                                }
                            }
                        }
                        scrollRunnable = r
                        scrollHandler.postDelayed(r, 800L)
                    }
                    else -> {
                        val root = FrameLayout(context).apply { setBackgroundColor(bgArgb) }
                        val tv = TextView(context).apply {
                            text = textToDraw
                            textSize = 48f
                            setTextColor(Color.WHITE)
                            gravity = Gravity.CENTER
                            typeface = Typeface.DEFAULT_BOLD
                        }
                        root.addView(
                            tv,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT,
                            ),
                        )
                        setContentView(root)
                    }
                }
            }

            override fun dismiss() {
                scrollRunnable?.let { scrollHandler.removeCallbacks(it) }
                scrollRunnable = null
                super.dismiss()
            }
        }
        presentation.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        presentation.show()
        activePresentation = presentation
        _activeDisplayId.value = targetDisplay.displayId
    }

    fun dismiss() {
        runCatching { activePresentation?.dismiss() }
        activePresentation = null
        _activeDisplayId.value = null
    }

    fun launchAppOnDisplay(context: Context, packageName: String, displayId: Int): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val opts = ActivityOptions.makeBasic().setLaunchDisplayId(displayId)
        return runCatching {
            context.startActivity(intent, opts.toBundle())
            true
        }.getOrDefault(false)
    }

    fun resetDisplayOverrides(displayId: Int): Boolean {
        val a = ShizukuProcessHelper.runCommand("wm size reset -d $displayId")
        val b = ShizukuProcessHelper.runCommand("wm density reset -d $displayId")
        return a || b
    }
}
