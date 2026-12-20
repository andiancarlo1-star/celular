package com.chargelink.app.util

import android.util.Log
import com.chargelink.app.BuildConfig

/**
 * Logging estructurado de la aplicación. En Release se silencian los logs
 * verbosos de desarrollo.
 */
object ChargeLog {

    private const val TAG = "ChargeLink"

    fun i(message: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, "[ChargeLink] $message")
    }

    fun d(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, "[ChargeLink] $message")
    }

    fun w(message: String, throwable: Throwable? = null) {
        Log.w(TAG, "[ChargeLink] $message", throwable)
    }

    fun e(message: String, throwable: Throwable? = null) {
        Log.e(TAG, "[ChargeLink] $message", throwable)
    }
}
