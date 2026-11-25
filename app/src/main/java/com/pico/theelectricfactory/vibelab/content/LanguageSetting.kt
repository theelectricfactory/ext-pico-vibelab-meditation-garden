package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.pico.theelectricfactory.vibelab.meditation.AppLanguage
import java.util.Locale

/** Where the app's settings are saved, and the key of the language in it. */
internal const val SETTINGS_FILE = "settings"
internal const val LANGUAGE_KEY = "language"

/**
 * The language the app is in, kept across launches. The first time, it is Chinese if the device is in Chinese and
 * English otherwise ([AppLanguage.resolve]); once the user picks one ([choose]) that choice is saved and wins. It is
 * Compose state, so choosing a language rewrites the panel at once, without a restart.
 */
@Stable
internal class LanguageSetting(private val prefs: SharedPreferences, deviceLanguage: String) {
    var language: AppLanguage by mutableStateOf(AppLanguage.resolve(prefs.getString(LANGUAGE_KEY, null), deviceLanguage))
        private set

    fun choose(choice: AppLanguage) {
        if (choice == language && prefs.contains(LANGUAGE_KEY)) return
        language = choice
        prefs.edit().putString(LANGUAGE_KEY, choice.tag).apply()
    }
}

@Composable
internal fun rememberLanguageSetting(): LanguageSetting {
    val context = LocalContext.current
    return remember {
        LanguageSetting(
            prefs = context.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE),
            deviceLanguage = Locale.getDefault().toLanguageTag(),
        )
    }
}
