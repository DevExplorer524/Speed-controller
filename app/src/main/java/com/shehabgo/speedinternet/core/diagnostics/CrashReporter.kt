package com.shehabgo.speedinternet.core.diagnostics

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.shehabgo.speedinternet.BuildConfig

/**
 * Safe wrapper around Firebase Crashlytics (Java/Kotlin + NDK).
 *
 * Gracefully no-ops when `google-services.json` is absent (e.g. open-source local builds
 * or PR CI runs) and disables crash telemetry in debug builds.
 */
object CrashReporter {
    @Volatile
    private var isInitialized: Boolean = false

    fun initialize(context: Context) {
        val hasFirebase = runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)

        isInitialized = hasFirebase
        if (!hasFirebase) return

        runCatching {
            FirebaseCrashlytics.getInstance().apply {
                isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
                setCustomKey("version_name", BuildConfig.VERSION_NAME)
                setCustomKey("version_code", BuildConfig.VERSION_CODE)
            }
        }
    }

    fun log(message: String) {
        if (!isInitialized) return
        runCatching {
            FirebaseCrashlytics.getInstance().log(message)
        }
    }

    fun recordException(throwable: Throwable) {
        if (!isInitialized) return
        runCatching {
            FirebaseCrashlytics.getInstance().recordException(throwable)
        }
    }

    fun setCustomKey(key: String, value: String) {
        if (!isInitialized) return
        runCatching {
            FirebaseCrashlytics.getInstance().setCustomKey(key, value)
        }
    }
}
