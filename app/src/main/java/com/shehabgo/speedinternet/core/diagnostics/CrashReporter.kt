package com.shehabgo.speedinternet.core.diagnostics

import android.content.Context

/**
 * Local-only diagnostics stub. All remote crash reporting has been removed.
 */
object CrashReporter {
    fun initialize(context: Context) = Unit

    fun log(message: String) = Unit

    fun recordException(throwable: Throwable) = Unit

    fun setCustomKey(key: String, value: String) = Unit
}
