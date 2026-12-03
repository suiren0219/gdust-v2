package com.menglimi.gdust.v2.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop

private const val THEME_MODE_KEY = "theme_mode"
private const val MONET_ENABLED_KEY = "monet_enabled"
private const val UI_STYLE_KEY = "ui_style"
private const val APPEARANCE_PREFS = "gdust_cache"

/** 当前页面/宿主共享的 SoftGlass 采样层；悬浮底栏、玻璃按钮、分段控件和弹窗统一从这里采样。 */
val LocalPageBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/** 可选主题模式；SYSTEM 保留对 Android 当前深浅色配置的响应。 */
enum class AppThemeMode(val key: String, val label: String, val summary: String) {
    SYSTEM("SYSTEM", "跟随系统", "自动跟随 Android 深色模式切换"),
    LIGHT("LIGHT", "浅色", "始终使用浅色主题"),
    DARK("DARK", "深色", "始终使用深色主题"),
    ;

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

internal data class AppAppearance(
    val themeMode: AppThemeMode,
    val monetEnabled: Boolean,
    val materialStyle: AppMaterialStyle,
)

/** 将系统、浅色和深色选择统一映射为主题状态，供应用与单元测试复用。 */
internal fun resolveDarkTheme(mode: AppThemeMode, systemDark: Boolean): Boolean = when (mode) {
    AppThemeMode.SYSTEM -> systemDark
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
}

/** 将现有的普通偏好监听桥接为 Compose 状态；设置页面与根主题共用相同来源。 */
@Composable
internal fun rememberAppAppearance(): State<AppAppearance> {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.applicationContext.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE)
    }
    val appearance = remember(preferences) {
        mutableStateOf(preferences.readAppAppearance()).also {
            NexioMaterial.level = it.value.materialStyle.level
        }
    }
    DisposableEffect(preferences, appearance) {
        val handler = Handler(Looper.getMainLooper())
        val refresh = Runnable { appearance.value = preferences.readAppAppearance() }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == THEME_MODE_KEY || key == MONET_ENABLED_KEY || key == UI_STYLE_KEY) {
                handler.removeCallbacks(refresh)
                handler.post(refresh)
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
            handler.removeCallbacks(refresh)
        }
    }
    return appearance
}

private fun SharedPreferences.readAppAppearance() = AppAppearance(
    themeMode = AppThemeMode.fromKey(getString(THEME_MODE_KEY, AppThemeMode.SYSTEM.key)),
    monetEnabled = getBoolean(MONET_ENABLED_KEY, false),
    materialStyle = AppMaterialStyle.fromKey(getString(UI_STYLE_KEY, AppMaterialStyle.SOFT.key)),
)

fun persistAppThemeMode(context: Context, mode: AppThemeMode) {
    context.applicationContext.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE)
        .edit().putString(THEME_MODE_KEY, mode.key).apply()
}

fun persistAppMonetEnabled(context: Context, enabled: Boolean) {
    context.applicationContext.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE)
        .edit().putBoolean(MONET_ENABLED_KEY, enabled).apply()
}

/** 创建以给定底色打底的 SoftGlass 采样层，避免边缘或透明区域采样出黑边。 */
@Composable
fun rememberAppBackdrop(baseColor: Color = NexioTheme.colorScheme.surface): LayerBackdrop {
    return rememberLayerBackdrop(
        onDraw = remember(baseColor) {
            {
                drawRect(baseColor)
                drawContent()
            }
        },
    )
}

/** 创建非递归的纯色 SoftGlass 采样层，供页面内联玻璃组件安全采样。 */
@Composable
fun rememberSurfaceBackdrop(color: Color = NexioTheme.colorScheme.surfaceContainerHigh): GlassBackdrop {
    return rememberCanvasBackdrop(
        onDraw = remember(color) {
            { drawRect(color) }
        },
    )
}

/** 获取安全的页面采样层；不回退到祖先覆盖层，避免 RenderNode 递归。 */
@Composable
fun currentPageBackdrop(fallbackColor: Color = NexioTheme.colorScheme.surface): GlassBackdrop {
    val hosted = LocalPageBackdrop.current
    if (hosted != null) return hosted
    return rememberSurfaceBackdrop(fallbackColor)
}

/** 纯 NexioUI 主题宿主：从普通偏好同步读取主题、Monet 与材质，首帧即可使用所选状态。 */
@Composable
fun NexioAppTheme(content: @Composable () -> Unit) {
    val appearance by rememberAppAppearance()
    val systemDark = isSystemInDarkTheme()
    val dark = resolveDarkTheme(appearance.themeMode, systemDark)
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    var systemSeed by remember(context) {
        mutableStateOf(systemAccentSeed(context) ?: Color(0xFF6750A4))
    }
    LaunchedEffect(context, configuration) {
        systemSeed = systemAccentSeed(context) ?: Color(0xFF6750A4)
    }
    val seedColor = systemSeed
    val dsColors = remember(dark, appearance.monetEnabled, seedColor) {
        nexioColors(dark, seedColor.takeIf { appearance.monetEnabled })
    }
    val ds = remember(dark, dsColors) { dsFor(dark, dsColors) }
    val materialNone = appearance.materialStyle == AppMaterialStyle.NONE
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window }

    SideEffect {
        if (NexioMaterial.level != appearance.materialStyle.level) {
            applyNexioMaterial(appearance.materialStyle.key)
        }
    }
    SideEffect {
        window?.let {
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    NexioTheme(isDark = dark, colorScheme = dsColors, isDynamicColor = appearance.monetEnabled) {
        CompositionLocalProvider(
            LocalDs provides ds,
            LocalMaterialNoneEnabled provides materialNone,
        ) {
            WithTypography(ds) {
                Box(Modifier.fillMaxSize().background(ds.bg)) {
                    content()
                }
            }
        }
    }
}

private fun systemAccentSeed(context: Context): Color? =
    runCatching { Color(context.getColor(android.R.color.system_accent1_500)) }.getOrNull()

private fun Context.findActivity(): Activity? {
    var current = this
    while (true) {
        if (current is Activity) return current
        if (current !is ContextWrapper) return null
        val base = current.baseContext
        if (base === current) return null
        current = base
    }
}
