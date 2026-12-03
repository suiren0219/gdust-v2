package com.menglimi.gdust.v2.ui.screens

import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.haooz.nexioui.text.NexioText as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.appwidget.compose
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import com.menglimi.gdust.v2.widget.WidgetPreset
import com.menglimi.gdust.v2.widget.WidgetPresets
import com.menglimi.gdust.v2.widget.WidgetStyle
import com.menglimi.gdust.v2.widget.pinWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 分类预览复用生产 Glance 布局、缓存数据与密度策略。 */
@Composable
fun WidgetPreviewScreen(onBack: () -> Unit) {
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = selectedCategory != null) { selectedCategory = null }
    NexioPageScaffold(
        title = selectedCategory ?: "桌面小部件",
        onBack = { if (selectedCategory != null) selectedCategory = null else onBack() },
    ) { scaffoldPadding, _, _ ->
        Column(
            Modifier
                .fillMaxSize()
                .overScrollVertical()
                .scrollEndHaptic()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = nexioPagePadding())
                .padding(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding()),
        ) {
            val groups = WidgetPresets.ALL.groupBy { it.category }
            val category = selectedCategory
            PageSubtitle(
                if (category == null) "选择一种小部件功能，再挑选适合桌面的尺寸。"
                else "$category · 点击预览添加到桌面。",
                Modifier.padding(bottom = AppUiTokens.CardGap),
            )
            if (category == null) {
                groups.forEach { (name, presets) ->
                    CategoryCard(name, presets.size) { selectedCategory = name }
                }
            } else {
                val presets = groups[category].orEmpty()
                SectionLabel(category)
                presets.forEach { preset -> PresetRow(preset, preset.previewSize) }
            }
        }
    }
}

@Composable
private fun CategoryCard(title: String, count: Int, onClick: () -> Unit) {
    val ds = LocalDs.current
    com.menglimi.gdust.v2.ui.AppCard(
        modifier = Modifier.fillMaxWidth().padding(bottom = AppUiTokens.CardGap),
        insideMargin = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                M3Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = ds.text)
                M3Text("$count 款尺寸 · 选择并添加", fontSize = 13.sp, color = ds.sub,
                    modifier = Modifier.padding(top = 4.dp))
            }
            M3Text("›", fontSize = 24.sp, color = ds.sub, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 28.dp))
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    SectionHeader(title)
}

@Composable
private fun PresetRow(preset: WidgetPreset, preferredSize: DpSize) {
    val ds = LocalDs.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null,
        role = Role.Button, onClickLabel = "添加${preset.label}到桌面",
    ) {
        scope.launch {
            val ok = pinWidget(context, preset)
            Toast.makeText(context, if (ok) "请在桌面确认添加" else "当前桌面不支持一键添加，请长按桌面手动添加", Toast.LENGTH_SHORT).show()
        }
    }) {
        GlancePreview(preset, preferredSize)
        // 预览下方的标签行在卡片外，与分组标题同一左缘；壁纸下加底衬保证可读。
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = AppUiTokens.TextInset - 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            M3Text(preset.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ds.text,
                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp).wallpaperTextSurface().padding(horizontal = 4.dp))
            M3Text("添加到桌面", fontSize = 13.sp, color = ds.accent,
                modifier = Modifier.wallpaperTextSurface().padding(horizontal = 4.dp))
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun GlancePreview(preset: WidgetPreset, preferredSize: DpSize) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val dark = WidgetStyle.isDark(context)
    val row = preferredSize.height < 92.dp && preferredSize.width > preferredSize.height
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 按实际可用宽度重排，不缩放 bitmap，系统大字体也沿用桌面上的降密度规则。
        val size = DpSize(minOf(preferredSize.width, maxWidth), preferredSize.height)
        var remoteViews by remember(context, preset, size, configuration.uiMode, configuration.fontScale) { mutableStateOf<RemoteViews?>(null) }
        var failed by remember(context, preset, size, configuration.uiMode, configuration.fontScale) { mutableStateOf(false) }
        LaunchedEffect(context, preset, size, configuration.uiMode, configuration.fontScale) {
            try {
                val widget = preset.receiver.getDeclaredConstructor().newInstance().glanceAppWidget
                remoteViews = widget.compose(context = context, size = size, state = emptyPreferences())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            }
        }
        Box(Modifier.size(size.width, size.height).clip(RoundedCornerShape(WidgetStyle.radius))
            .background(Color(if (row) WidgetStyle.ROW_CARD else WidgetStyle.card(dark))), contentAlignment = Alignment.Center,
        ) {
            val views = remoteViews
            if (views != null) {
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { viewContext ->
                    object : FrameLayout(viewContext) {
                        // 拒绝传递到 RemoteViews 的 PendingIntent，让 Compose 外层处理添加与滚动。
                        override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
                    }.apply {
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                }, update = { host ->
                    if (host.tag !== views) {
                        host.removeAllViews()
                        host.addView(views.apply(context, host), FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                        host.tag = views
                    }
                })
            } else {
                M3Text(if (failed) "预览暂不可用" else "载入预览", fontSize = WidgetStyle.Type.label.sp,
                    color = WidgetStyle.sub(dark), modifier = Modifier.padding(8.dp))
            }
        }
    }
}
