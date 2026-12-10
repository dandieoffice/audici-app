package com.metrolist.android.onboarding

import android.content.Context
import androidx.core.content.edit

class OnboardingManager(
    context: Context,
    hasLegacyInstallation: Boolean,
    hasExistingLibrary: Boolean = false,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    init {
        when {
            // A genuine pre-KMP library must pass through the migration onboarding,
            // even when setup was completed before that library appeared.
            hasLegacyInstallation -> writeComplete(false)
            // A current library on disk proves the app was already used, so a missing
            // flag (for example reset by the old legacy misdetection) must not force
            // setup again. A fresh install has no library and still sees onboarding.
            hasExistingLibrary && !isComplete -> writeComplete(true)
        }
    }

    val isComplete: Boolean
        get() = preferences.getBoolean(KEY_COMPLETE, false)

    fun complete() {
        writeComplete(true)
    }

    private fun writeComplete(complete: Boolean) {
        // SharedPreferences in the app data directory survive an update install;
        // commit so the flag is on disk before the process can be closed.
        preferences.edit(commit = true) { putBoolean(KEY_COMPLETE, complete) }
    }

    companion object {
        private const val PREFERENCES_NAME = "metrolist_onboarding"
        private const val KEY_COMPLETE = "completed_v1"
    }
}
