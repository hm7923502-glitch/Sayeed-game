package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.ControlElementId
import com.example.model.ControlPreset
import com.example.model.CustomControlsConfig
import com.example.model.GameAspectMode
import com.example.model.GraphicsPreset
import com.example.model.HudControlTransform
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.kuroganeDataStore: DataStore<Preferences> by preferencesDataStore(name = "kurogane_prefs")

class ControlsPreferencesRepository(private val context: Context) {

    private object Keys {
        val PRESET = stringPreferencesKey("control_preset")
        val SENSITIVITY = floatPreferencesKey("aim_sensitivity")
        val AUTO_FIRE = booleanPreferencesKey("auto_fire")
        val AIM_ASSIST = booleanPreferencesKey("aim_assist")
        val GRAPHICS = stringPreferencesKey("graphics_preset")
        val ASPECT_MODE = stringPreferencesKey("game_aspect_mode")
        val LANGUAGE = stringPreferencesKey("app_language")

        fun xKey(id: ControlElementId) = floatPreferencesKey("ctrl_${id.name}_x")
        fun yKey(id: ControlElementId) = floatPreferencesKey("ctrl_${id.name}_y")
        fun scaleKey(id: ControlElementId) = floatPreferencesKey("ctrl_${id.name}_s")
        fun alphaKey(id: ControlElementId) = floatPreferencesKey("ctrl_${id.name}_a")
    }

    private fun defaultLanguage(): AppLanguage {
        val sysLang = Locale.getDefault().language
        return if (sysLang == "ja") AppLanguage.JA else AppLanguage.EN
    }

    val controlsConfigFlow: Flow<CustomControlsConfig> = context.kuroganeDataStore.data.map { prefs ->
        val presetName = prefs[Keys.PRESET] ?: ControlPreset.TWO_THUMB.id
        val preset = ControlPreset.entries.firstOrNull { it.id == presetName } ?: ControlPreset.TWO_THUMB
        val defaults = CustomControlsConfig.defaultControlMap(preset)
        val elements = ControlElementId.entries.associateWith { id ->
            val fallback = defaults.getValue(id)
            HudControlTransform(
                xFraction = (prefs[Keys.xKey(id)] ?: fallback.xFraction).coerceIn(0.06f, 0.94f),
                yFraction = (prefs[Keys.yKey(id)] ?: fallback.yFraction).coerceIn(0.12f, 0.90f),
                scale = (prefs[Keys.scaleKey(id)] ?: fallback.scale).coerceIn(0.7f, 1.5f),
                alpha = (prefs[Keys.alphaKey(id)] ?: fallback.alpha).coerceIn(0.3f, 1.0f)
            )
        }
        CustomControlsConfig(
            preset = preset,
            aimSensitivity = (prefs[Keys.SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.2f),
            autoFire = prefs[Keys.AUTO_FIRE] ?: false,
            aimAssist = prefs[Keys.AIM_ASSIST] ?: true,
            elements = elements
        )
    }

    val graphicsPresetFlow: Flow<GraphicsPreset> = context.kuroganeDataStore.data.map { prefs ->
        GraphicsPreset.fromId(prefs[Keys.GRAPHICS] ?: GraphicsPreset.ULTRA.id)
    }

    val aspectModeFlow: Flow<GameAspectMode> = context.kuroganeDataStore.data.map { prefs ->
        GameAspectMode.fromId(prefs[Keys.ASPECT_MODE] ?: GameAspectMode.RATIO_16_19.id)
    }

    val languageFlow: Flow<AppLanguage> = context.kuroganeDataStore.data.map { prefs ->
        val saved = prefs[Keys.LANGUAGE]
        if (saved != null) AppLanguage.fromCode(saved) else defaultLanguage()
    }

    suspend fun saveControlsConfig(config: CustomControlsConfig) {
        context.kuroganeDataStore.edit { prefs ->
            prefs[Keys.PRESET] = config.preset.id
            prefs[Keys.SENSITIVITY] = config.aimSensitivity
            prefs[Keys.AUTO_FIRE] = config.autoFire
            prefs[Keys.AIM_ASSIST] = config.aimAssist
            config.elements.forEach { (id, transform) ->
                prefs[Keys.xKey(id)] = transform.xFraction
                prefs[Keys.yKey(id)] = transform.yFraction
                prefs[Keys.scaleKey(id)] = transform.scale
                prefs[Keys.alphaKey(id)] = transform.alpha
            }
        }
    }

    suspend fun applyPreset(preset: ControlPreset) {
        val defaults = CustomControlsConfig.defaultControlMap(preset)
        context.kuroganeDataStore.edit { prefs ->
            prefs[Keys.PRESET] = preset.id
            defaults.forEach { (id, transform) ->
                prefs[Keys.xKey(id)] = transform.xFraction
                prefs[Keys.yKey(id)] = transform.yFraction
                prefs[Keys.scaleKey(id)] = transform.scale
                prefs[Keys.alphaKey(id)] = transform.alpha
            }
        }
    }

    suspend fun saveGraphicsPreset(preset: GraphicsPreset) {
        context.kuroganeDataStore.edit { prefs ->
            prefs[Keys.GRAPHICS] = preset.id
        }
    }

    suspend fun saveAspectMode(mode: GameAspectMode) {
        context.kuroganeDataStore.edit { prefs ->
            prefs[Keys.ASPECT_MODE] = mode.id
        }
    }

    suspend fun saveLanguage(language: AppLanguage) {
        context.kuroganeDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }
}
