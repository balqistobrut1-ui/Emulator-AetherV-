package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.AspectRatioMode
import com.example.model.CycleSkipMode
import com.example.model.DeviceHardwareProfile
import com.example.model.EmulatorSettings
import com.example.model.GraphicsBackend
import com.example.model.HardwareDownloadMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aetherVDataStore: DataStore<Preferences> by preferencesDataStore(name = "aetherv_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CUSTOM_BG_URI = stringPreferencesKey("custom_bg_uri")
        val USE_BUILT_IN_BACKDROP = booleanPreferencesKey("use_built_in_backdrop")
        val BG_DIM_ALPHA = floatPreferencesKey("bg_dim_alpha")
        val BG_BLUR_DP = floatPreferencesKey("bg_blur_dp")
        val CARD_GLASS_ALPHA = floatPreferencesKey("card_glass_alpha")

        val GRAPHICS_BACKEND = stringPreferencesKey("graphics_backend")
        val RESOLUTION_SCALE = floatPreferencesKey("resolution_scale")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val EE_CYCLE_RATE = intPreferencesKey("ee_cycle_rate")
        val CYCLE_SKIP = stringPreferencesKey("cycle_skip")
        val MTVU_ENABLED = booleanPreferencesKey("mtvu_enabled")
        val ASYNC_SHADER = booleanPreferencesKey("async_shader")
        val HW_DOWNLOAD_MODE = stringPreferencesKey("hw_download_mode")
        val FRAME_LIMITER = booleanPreferencesKey("frame_limiter")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val THERMAL_GUARD = booleanPreferencesKey("thermal_guard")
        val WIDESCREEN_PATCH = booleanPreferencesKey("widescreen_patch")
        val FPS_60_PATCH = booleanPreferencesKey("fps_60_patch")
        val ANISOTROPIC_LEVEL = intPreferencesKey("anisotropic_level")
        val SHOW_PERF_HUD = booleanPreferencesKey("show_perf_hud")

        val TOUCH_OPACITY = floatPreferencesKey("touch_opacity")
        val TOUCH_SCALE = floatPreferencesKey("touch_scale")
        val TOUCH_HAPTIC = booleanPreferencesKey("touch_haptic")
        val AUTO_HIDE_TOUCH = booleanPreferencesKey("auto_hide_touch")
        val FAST_FORWARD_SPEED = intPreferencesKey("fast_forward_speed")

        val DPAD_OFFSET_X = floatPreferencesKey("dpad_offset_x")
        val DPAD_OFFSET_Y = floatPreferencesKey("dpad_offset_y")
        val FACE_OFFSET_X = floatPreferencesKey("face_offset_x")
        val FACE_OFFSET_Y = floatPreferencesKey("face_offset_y")
        val LSTICK_OFFSET_X = floatPreferencesKey("lstick_offset_x")
        val LSTICK_OFFSET_Y = floatPreferencesKey("lstick_offset_y")
        val RSTICK_OFFSET_X = floatPreferencesKey("rstick_offset_x")
        val RSTICK_OFFSET_Y = floatPreferencesKey("rstick_offset_y")
        val TOUCH_BUTTON_SCALE = stringPreferencesKey("touch_button_scale")
        val TOUCH_BUTTON_OPACITY = stringPreferencesKey("touch_button_opacity")
        val TOUCH_BUTTON_OFFSET_X = stringPreferencesKey("touch_button_offset_x")
        val TOUCH_BUTTON_OFFSET_Y = stringPreferencesKey("touch_button_offset_y")
        val LAST_AUTO_TUNED = longPreferencesKey("last_auto_tuned")
    }

    val settingsFlow: Flow<EmulatorSettings> = context.aetherVDataStore.data.map { prefs ->
        EmulatorSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.BLACK,
            customBackgroundUri = prefs[Keys.CUSTOM_BG_URI],
            useBuiltInBackdrop = prefs[Keys.USE_BUILT_IN_BACKDROP] ?: true,
            backgroundDimAlpha = prefs[Keys.BG_DIM_ALPHA] ?: 0.55f,
            backgroundBlurDp = prefs[Keys.BG_BLUR_DP] ?: 4f,
            cardGlassAlpha = prefs[Keys.CARD_GLASS_ALPHA] ?: 0.84f,
            graphicsBackend = prefs[Keys.GRAPHICS_BACKEND]?.let { runCatching { GraphicsBackend.valueOf(it) }.getOrNull() }
                ?: GraphicsBackend.AUTO,
            resolutionScale = prefs[Keys.RESOLUTION_SCALE] ?: 1.0f,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { runCatching { AspectRatioMode.valueOf(it) }.getOrNull() }
                ?: AspectRatioMode.RATIO_16_9,
            eeCycleRate = prefs[Keys.EE_CYCLE_RATE] ?: 100,
            cycleSkip = prefs[Keys.CYCLE_SKIP]?.let { runCatching { CycleSkipMode.valueOf(it) }.getOrNull() }
                ?: CycleSkipMode.OFF,
            mtvuEnabled = prefs[Keys.MTVU_ENABLED] ?: true,
            asyncShaderCompilation = prefs[Keys.ASYNC_SHADER] ?: true,
            hwDownloadMode = prefs[Keys.HW_DOWNLOAD_MODE]?.let { runCatching { HardwareDownloadMode.valueOf(it) }.getOrNull() }
                ?: HardwareDownloadMode.UNSYNCHRONIZED,
            frameLimiterEnabled = prefs[Keys.FRAME_LIMITER] ?: true,
            targetFps = prefs[Keys.TARGET_FPS] ?: 60,
            thermalGuardEnabled = prefs[Keys.THERMAL_GUARD] ?: true,
            widescreenPatch = prefs[Keys.WIDESCREEN_PATCH] ?: true,
            fps60Patch = prefs[Keys.FPS_60_PATCH] ?: false,
            anisotropicLevel = prefs[Keys.ANISOTROPIC_LEVEL] ?: 2,
            showPerformanceHud = prefs[Keys.SHOW_PERF_HUD] ?: true,
            touchOpacity = prefs[Keys.TOUCH_OPACITY] ?: 0.72f,
            touchScale = prefs[Keys.TOUCH_SCALE] ?: 1.0f,
            touchHapticEnabled = prefs[Keys.TOUCH_HAPTIC] ?: true,
            autoHideTouchOnGamepad = prefs[Keys.AUTO_HIDE_TOUCH] ?: true,
            fastForwardSpeed = prefs[Keys.FAST_FORWARD_SPEED] ?: 2,
            dpadOffsetX = prefs[Keys.DPAD_OFFSET_X] ?: 0f,
            dpadOffsetY = prefs[Keys.DPAD_OFFSET_Y] ?: 0f,
            faceOffsetX = prefs[Keys.FACE_OFFSET_X] ?: 0f,
            faceOffsetY = prefs[Keys.FACE_OFFSET_Y] ?: 0f,
            leftStickOffsetX = prefs[Keys.LSTICK_OFFSET_X] ?: 0f,
            leftStickOffsetY = prefs[Keys.LSTICK_OFFSET_Y] ?: 0f,
            rightStickOffsetX = prefs[Keys.RSTICK_OFFSET_X] ?: 0f,
            rightStickOffsetY = prefs[Keys.RSTICK_OFFSET_Y] ?: 0f,
            touchButtonScale = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_SCALE]),
            touchButtonOpacity = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_OPACITY]),
            touchButtonOffsetX = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_OFFSET_X]),
            touchButtonOffsetY = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_OFFSET_Y]),
            lastAutoTunedAtMillis = prefs[Keys.LAST_AUTO_TUNED] ?: 0L
        )
    }

    suspend fun updateSettings(transform: (EmulatorSettings) -> EmulatorSettings) {
        context.aetherVDataStore.edit { prefs ->
            val current = EmulatorSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.BLACK,
                customBackgroundUri = prefs[Keys.CUSTOM_BG_URI],
                useBuiltInBackdrop = prefs[Keys.USE_BUILT_IN_BACKDROP] ?: true,
                backgroundDimAlpha = prefs[Keys.BG_DIM_ALPHA] ?: 0.55f,
                backgroundBlurDp = prefs[Keys.BG_BLUR_DP] ?: 4f,
                cardGlassAlpha = prefs[Keys.CARD_GLASS_ALPHA] ?: 0.84f,
                graphicsBackend = prefs[Keys.GRAPHICS_BACKEND]?.let { runCatching { GraphicsBackend.valueOf(it) }.getOrNull() } ?: GraphicsBackend.AUTO,
                resolutionScale = prefs[Keys.RESOLUTION_SCALE] ?: 1.0f,
                aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { runCatching { AspectRatioMode.valueOf(it) }.getOrNull() } ?: AspectRatioMode.RATIO_16_9,
                eeCycleRate = prefs[Keys.EE_CYCLE_RATE] ?: 100,
                cycleSkip = prefs[Keys.CYCLE_SKIP]?.let { runCatching { CycleSkipMode.valueOf(it) }.getOrNull() } ?: CycleSkipMode.OFF,
                mtvuEnabled = prefs[Keys.MTVU_ENABLED] ?: true,
                asyncShaderCompilation = prefs[Keys.ASYNC_SHADER] ?: true,
                hwDownloadMode = prefs[Keys.HW_DOWNLOAD_MODE]?.let { runCatching { HardwareDownloadMode.valueOf(it) }.getOrNull() } ?: HardwareDownloadMode.UNSYNCHRONIZED,
                frameLimiterEnabled = prefs[Keys.FRAME_LIMITER] ?: true,
                targetFps = prefs[Keys.TARGET_FPS] ?: 60,
                thermalGuardEnabled = prefs[Keys.THERMAL_GUARD] ?: true,
                widescreenPatch = prefs[Keys.WIDESCREEN_PATCH] ?: true,
                fps60Patch = prefs[Keys.FPS_60_PATCH] ?: false,
                anisotropicLevel = prefs[Keys.ANISOTROPIC_LEVEL] ?: 2,
                showPerformanceHud = prefs[Keys.SHOW_PERF_HUD] ?: true,
                touchOpacity = prefs[Keys.TOUCH_OPACITY] ?: 0.72f,
                touchScale = prefs[Keys.TOUCH_SCALE] ?: 1.0f,
                touchHapticEnabled = prefs[Keys.TOUCH_HAPTIC] ?: true,
                autoHideTouchOnGamepad = prefs[Keys.AUTO_HIDE_TOUCH] ?: true,
                fastForwardSpeed = prefs[Keys.FAST_FORWARD_SPEED] ?: 2,
                dpadOffsetX = prefs[Keys.DPAD_OFFSET_X] ?: 0f,
                dpadOffsetY = prefs[Keys.DPAD_OFFSET_Y] ?: 0f,
                faceOffsetX = prefs[Keys.FACE_OFFSET_X] ?: 0f,
                faceOffsetY = prefs[Keys.FACE_OFFSET_Y] ?: 0f,
                leftStickOffsetX = prefs[Keys.LSTICK_OFFSET_X] ?: 0f,
                leftStickOffsetY = prefs[Keys.LSTICK_OFFSET_Y] ?: 0f,
                rightStickOffsetX = prefs[Keys.RSTICK_OFFSET_X] ?: 0f,
                rightStickOffsetY = prefs[Keys.RSTICK_OFFSET_Y] ?: 0f,
                touchButtonScale = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_SCALE]),
                touchButtonOpacity = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_OPACITY]),
                touchButtonOffsetX = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_OFFSET_X]),
                touchButtonOffsetY = decodeFloatMap(prefs[Keys.TOUCH_BUTTON_OFFSET_Y]),
                lastAutoTunedAtMillis = prefs[Keys.LAST_AUTO_TUNED] ?: 0L
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            if (updated.customBackgroundUri != null) {
                prefs[Keys.CUSTOM_BG_URI] = updated.customBackgroundUri
            } else {
                prefs.remove(Keys.CUSTOM_BG_URI)
            }
            prefs[Keys.USE_BUILT_IN_BACKDROP] = updated.useBuiltInBackdrop
            prefs[Keys.BG_DIM_ALPHA] = updated.backgroundDimAlpha
            prefs[Keys.BG_BLUR_DP] = updated.backgroundBlurDp
            prefs[Keys.CARD_GLASS_ALPHA] = updated.cardGlassAlpha
            prefs[Keys.GRAPHICS_BACKEND] = updated.graphicsBackend.name
            prefs[Keys.RESOLUTION_SCALE] = updated.resolutionScale
            prefs[Keys.ASPECT_RATIO] = updated.aspectRatio.name
            prefs[Keys.EE_CYCLE_RATE] = updated.eeCycleRate
            prefs[Keys.CYCLE_SKIP] = updated.cycleSkip.name
            prefs[Keys.MTVU_ENABLED] = updated.mtvuEnabled
            prefs[Keys.ASYNC_SHADER] = updated.asyncShaderCompilation
            prefs[Keys.HW_DOWNLOAD_MODE] = updated.hwDownloadMode.name
            prefs[Keys.FRAME_LIMITER] = updated.frameLimiterEnabled
            prefs[Keys.TARGET_FPS] = updated.targetFps
            prefs[Keys.THERMAL_GUARD] = updated.thermalGuardEnabled
            prefs[Keys.WIDESCREEN_PATCH] = updated.widescreenPatch
            prefs[Keys.FPS_60_PATCH] = updated.fps60Patch
            prefs[Keys.ANISOTROPIC_LEVEL] = updated.anisotropicLevel
            prefs[Keys.SHOW_PERF_HUD] = updated.showPerformanceHud
            prefs[Keys.TOUCH_OPACITY] = updated.touchOpacity
            prefs[Keys.TOUCH_SCALE] = updated.touchScale
            prefs[Keys.TOUCH_HAPTIC] = updated.touchHapticEnabled
            prefs[Keys.AUTO_HIDE_TOUCH] = updated.autoHideTouchOnGamepad
            prefs[Keys.FAST_FORWARD_SPEED] = updated.fastForwardSpeed
            prefs[Keys.DPAD_OFFSET_X] = updated.dpadOffsetX
            prefs[Keys.DPAD_OFFSET_Y] = updated.dpadOffsetY
            prefs[Keys.FACE_OFFSET_X] = updated.faceOffsetX
            prefs[Keys.FACE_OFFSET_Y] = updated.faceOffsetY
            prefs[Keys.LSTICK_OFFSET_X] = updated.leftStickOffsetX
            prefs[Keys.LSTICK_OFFSET_Y] = updated.leftStickOffsetY
            prefs[Keys.RSTICK_OFFSET_X] = updated.rightStickOffsetX
            prefs[Keys.RSTICK_OFFSET_Y] = updated.rightStickOffsetY
            prefs[Keys.TOUCH_BUTTON_SCALE] = encodeFloatMap(updated.touchButtonScale)
            prefs[Keys.TOUCH_BUTTON_OPACITY] = encodeFloatMap(updated.touchButtonOpacity)
            prefs[Keys.TOUCH_BUTTON_OFFSET_X] = encodeFloatMap(updated.touchButtonOffsetX)
            prefs[Keys.TOUCH_BUTTON_OFFSET_Y] = encodeFloatMap(updated.touchButtonOffsetY)
            prefs[Keys.LAST_AUTO_TUNED] = updated.lastAutoTunedAtMillis
        }
    }

    suspend fun applyAutoTune(profile: DeviceHardwareProfile) {
        updateSettings { current ->
            current.copy(
                graphicsBackend = profile.recommendedBackend,
                resolutionScale = profile.recommendedResolutionScale,
                eeCycleRate = profile.recommendedEeCycleRate,
                cycleSkip = profile.recommendedCycleSkip,
                mtvuEnabled = profile.recommendedMtvu,
                asyncShaderCompilation = profile.recommendedAsyncShader,
                hwDownloadMode = profile.recommendedHwDownload,
                thermalGuardEnabled = true,
                lastAutoTunedAtMillis = System.currentTimeMillis()
            )
        }
    }
}


private fun decodeFloatMap(raw: String?): Map<String, Float> = raw.orEmpty().split(';').mapNotNull { item -> val p=item.split('=',limit=2); if(p.size!=2) null else p[0].takeIf{it.isNotBlank()}?.let{k->p[1].toFloatOrNull()?.let{v->k to v}} }.toMap()
private fun encodeFloatMap(values: Map<String, Float>): String = values.entries.joinToString(";") { "${it.key}=${it.value}" }
