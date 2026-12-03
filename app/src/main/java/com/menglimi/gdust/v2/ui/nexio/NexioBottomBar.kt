package com.menglimi.gdust.v2.ui.nexio

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.haooz.softglass.backdrop.GlassBackdrop
import com.menglimi.gdust.v2.ui.LocalDs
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
        selectedTab == 4 -> 3
        else -> selectedTab.coerceIn(0, 3)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = bottomFloatingPadding()),
        contentAlignment = Alignment.Center,
    ) {
        BottomBar(
            items = items,
            selectedIndex = resolvedIndex,
            onSelect = { index ->
                if (index == 4) onSettings() else onTabSelected(index)
            },
            backdrop = backdrop,
            modifier = Modifier.widthIn(max = 520.dp),
            height = BottomBarDefaults.Height,
            tabWidthFraction = 0.19f,
            iconSize = 21.dp,
            labelFontSize = 10.sp,
            selectedTint = LocalDs.current.accent,
        )
    }
}

@Composable
fun bottomFloatingPadding() =
    maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp, 16.dp)
