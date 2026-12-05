package com.juegoclue.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Instancia única de DataStore para guardar preferencias y mini-estadísticas localmente
private val Context.clueDataStore: DataStore<Preferences> by preferencesDataStore(name = "juego_clue_prefs")

/**
 * Estilos visuales intercambiables de la aplicación.
 */
enum class AppThemeStyle {
    CLASSIC_MANSION,
    MODERN_CLEAN
}

/**
 * Modo de apariencia (Oscuro o Claro).
 */
enum class AppThemeMode {
    DARK,
    LIGHT
}

/**
 * Estado persistido de ajustes de usuario y mini-estadísticas de detective.
 */
data class UserPreferences(
    val themeStyle: AppThemeStyle = AppThemeStyle.CLASSIC_MANSION,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val autoMarkNotes: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val smartCamera: Boolean = true,
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val winStreak: Int = 0,
    val favoriteSuspectId: String = "escarlata"
)

/**
 * Repositorio de preferencias locales con Jetpack DataStore.
 */
class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_MARK_NOTES = booleanPreferencesKey("auto_mark_notes")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val SMART_CAMERA = booleanPreferencesKey("smart_camera")
        val GAMES_PLAYED = intPreferencesKey("games_played")
        val GAMES_WON = intPreferencesKey("games_won")
        val WIN_STREAK = intPreferencesKey("win_streak")
        val FAVORITE_SUSPECT = stringPreferencesKey("favorite_suspect")
    }

    val preferencesFlow: Flow<UserPreferences> = context.clueDataStore.data.map { prefs ->
        val style = runCatching {
            AppThemeStyle.valueOf(prefs[Keys.THEME_STYLE] ?: AppThemeStyle.CLASSIC_MANSION.name)
        }.getOrDefault(AppThemeStyle.CLASSIC_MANSION)

        val mode = runCatching {
            AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK.name)
        }.getOrDefault(AppThemeMode.DARK)

        UserPreferences(
            themeStyle = style,
            themeMode = mode,
            autoMarkNotes = prefs[Keys.AUTO_MARK_NOTES] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            smartCamera = prefs[Keys.SMART_CAMERA] ?: true,
            gamesPlayed = prefs[Keys.GAMES_PLAYED] ?: 0,
            gamesWon = prefs[Keys.GAMES_WON] ?: 0,
            winStreak = prefs[Keys.WIN_STREAK] ?: 0,
            favoriteSuspectId = prefs[Keys.FAVORITE_SUSPECT] ?: "escarlata"
        )
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        context.clueDataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.clueDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoMarkNotes(enabled: Boolean) {
        context.clueDataStore.edit { it[Keys.AUTO_MARK_NOTES] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.clueDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.clueDataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setSmartCamera(enabled: Boolean) {
        context.clueDataStore.edit { it[Keys.SMART_CAMERA] = enabled }
    }

    /**
     * Registra el resultado de una partida finalizada en las mini-estadísticas locales.
     */
    suspend fun recordMatchResult(won: Boolean, suspectId: String) {
        context.clueDataStore.edit { prefs ->
            val played = (prefs[Keys.GAMES_PLAYED] ?: 0) + 1
            val wins = (prefs[Keys.GAMES_WON] ?: 0) + if (won) 1 else 0
            val streak = if (won) (prefs[Keys.WIN_STREAK] ?: 0) + 1 else 0
            prefs[Keys.GAMES_PLAYED] = played
            prefs[Keys.GAMES_WON] = wins
            prefs[Keys.WIN_STREAK] = streak
            prefs[Keys.FAVORITE_SUSPECT] = suspectId
        }
    }
}

