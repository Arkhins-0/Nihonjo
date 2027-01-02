package com.arkhins.nihonjo.core.theme_manager

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesTheme


open class ThemeManager(
    private val appPreferences: PreferencesContract.AppPreferences,
    dispatcher: CoroutineDispatcher = Dispatchers.Unconfined
) {

    protected val coroutineScope = CoroutineScope(dispatcher)

    private val _currentTheme = mutableStateOf(value = runBlocking { appPreferences.theme.get() })
    val currentTheme: State<PreferencesTheme> = _currentTheme

    private val _useSystemFont = mutableStateOf(value = runBlocking { appPreferences.useSystemFont.get() })

    /** The phone's own font instead of the bundled Noto Sans JP. */
    val useSystemFont: State<Boolean> = _useSystemFont

    private val _accent = mutableStateOf(value = AccentColor.from(runBlocking { appPreferences.accentColor.get() }))

    /** The colour of the main button, the current tab and progress. */
    val accent: State<AccentColor> = _accent

    init {
        appPreferences.theme
            .onModified
            .onEach { invalidate() }
            .launchIn(coroutineScope)
        appPreferences.useSystemFont
            .onModified
            .onEach { _useSystemFont.value = it }
            .launchIn(coroutineScope)
        appPreferences.accentColor
            .onModified
            .onEach { _accent.value = AccentColor.from(it) }
            .launchIn(coroutineScope)
    }

    fun changeUseSystemFont(useSystemFont: Boolean) {
        _useSystemFont.value = useSystemFont
        coroutineScope.launch { appPreferences.useSystemFont.set(useSystemFont) }
    }

    fun changeAccent(accent: AccentColor) {
        _accent.value = accent
        coroutineScope.launch { appPreferences.accentColor.set(accent.key) }
    }

    fun changeTheme(theme: PreferencesTheme) {
        coroutineScope.launch { appPreferences.theme.set(theme) }
    }

    fun invalidate() {
        Logger.logMethod()
        coroutineScope.launch {
            val currentTheme = appPreferences.theme.get()
            _currentTheme.value = currentTheme
            platformInvalidate(currentTheme)
        }
    }

    open fun platformInvalidate(theme: PreferencesTheme) {}

    val isDarkTheme: Boolean
        @Composable
        get() = when (currentTheme.value) {
            PreferencesTheme.System -> isSystemInDarkTheme()
            PreferencesTheme.Light -> false
            PreferencesTheme.Dark, PreferencesTheme.Amoled -> true
        }

    val isAmoledTheme: Boolean
        get() = currentTheme.value == PreferencesTheme.Amoled

}

val LocalThemeManager = compositionLocalOf<ThemeManager> {
    throw IllegalStateException("ThemeManager is not initialized")
}