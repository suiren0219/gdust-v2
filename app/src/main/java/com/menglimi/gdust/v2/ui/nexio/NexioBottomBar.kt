package com.menglimi.gdust.v2.ui.nexio

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarDefaults
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Album
import com.haooz.nexioui.icon.extended.BankCards
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.theme.LocalNexioColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.hasActiveWallpaper
import com.menglimi.gdust.v2.ui.rememberSurfaceBackdrop

/** 五页签悬浮底栏；AI 学习助手入口归入待办。 */
@Composable
fun NexioBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onSettings: () -> Unit,
    settingsSelected: Boolean = false,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop = rememberSurfaceBackdrop(LocalDs.current.bg),
) {
    val items = remember {
        listOf(
            BottomBarItem(icon = NexioIcons.Album, label = "今日"),
            BottomBarItem(icon = NexioIcons.Months, label = "课表"),
            BottomBarItem(icon = NexioIcons.BankCards, label = "电费"),
            BottomBarItem(icon = NexioIcons.Tasks, label = "待办"),
            BottomBarItem(icon = NexioIcons.Settings, label = "设置"),
        )
    }
    val resolvedIndex = when {
        settingsSelected -> 4
        selectedTab in 0..3 -> selectedTab
        else -> 3
    }
    val showSelection = settingsSelected || selectedTab in 0..3
    val fontScale = LocalDensity.current.fontScale
    val barHeight = bottomBarHeight()
    val labelSize = if (fontScale > 1.3f) 10.sp else BottomBarDefaults.LabelFontSize

    // 未选中图标使用主题正文色，透明度由 BottomBar 统一处理。
    val colors = NexioTheme.colorScheme
    val chromeColors = remember(colors) {
        colors.copy(onSurfaceContainer = colors.onSurface.copy(alpha = 1f))
    }
    val hasWallpaper = hasActiveWallpaper()
    val tint = colors.surfaceContainer.copy(alpha = if (hasWallpaper) 0.72f else 0f)
    val contrastBackdrop = rememberCanvasBackdrop(
        onDraw = remember(tint) { { drawRect(tint) } },
    )
    // 只合成壁纸与主题底衬，不录制底栏自身；明暗图片下使用同一套前景色。
    val chromeBackdrop = rememberCombinedBackdrop(backdrop, contrastBackdrop)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = bottomFloatingPadding()),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalNexioColorScheme provides chromeColors) {
            // 手势与高光持有主题相关闭包，主题切换时重建，避免沿用旧明暗状态。
            androidx.compose.runtime.key(NexioTheme.isDark) {
                BottomBar(
                    items = items,
                    selectedIndex = resolvedIndex,
                    onSelect = { index ->
                        if (index == 4) onSettings() else onTabSelected(index)
                    },
                    backdrop = chromeBackdrop,
                    modifier = Modifier.widthIn(max = 520.dp),
                    height = barHeight,
                    tabWidthFraction = 1f / items.size,
                    iconSize = BottomBarDefaults.IconSize,
                    labelFontSize = labelSize,
                    selectedTint = LocalDs.current.accent,
                    showSelection = showSelection,
                )
            }
        }
    }
}

@Composable
fun bottomFloatingPadding() =
    maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 2.dp, 22.dp)

@Composable
fun bottomBarHeight(): Dp =
    if (LocalDensity.current.fontScale > 1.3f) 64.dp else BottomBarDefaults.Height

/** 统一全站悬浮底栏避让高度，手势导航与三键导航精确匹配实际占用。 */
@Composable
fun bottomBarClearance(extraGap: Dp = 16.dp): Dp =
    bottomBarHeight() + bottomFloatingPadding() + extraGap
