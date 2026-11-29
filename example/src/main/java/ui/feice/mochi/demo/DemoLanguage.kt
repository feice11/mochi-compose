// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal object DemoLanguage {
    private var preferences: SharedPreferences? = null
    var english by mutableStateOf(true)
        private set

    fun initialize(context: Context) {
        preferences = context.applicationContext.getSharedPreferences("demo_language", Context.MODE_PRIVATE)
        english = preferences?.getBoolean("english", true) ?: true
    }

    fun select(useEnglish: Boolean) {
        preferences?.edit()?.putBoolean("english", useEnglish)?.apply()
        english = useEnglish
    }
}

private val englishStrings by lazy {
    demoStringsCore + demoStringsControls + demoStringsEffects + demoStringsLists +
        demoStringsNavigation + demoStringsInputs + demoStringsAbout
}

internal fun tr(chinese: String): String = if (DemoLanguage.english) englishStrings[chinese] ?: chinese else chinese

internal fun tr(chinese: String, english: String): String = if (DemoLanguage.english) english else chinese
