// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.utils

import android.util.Log

object SpectraLog {
    private const val DEFAULT_TAG = "Spectra"

    fun w(tag: String = DEFAULT_TAG, msg: String, tr: Throwable? = null) {
        if (tr != null) Log.w(tag, msg, tr) else Log.w(tag, msg)
    }

    fun e(tag: String = DEFAULT_TAG, msg: String, tr: Throwable? = null) {
        if (tr != null) Log.e(tag, msg, tr) else Log.e(tag, msg)
    }
}
