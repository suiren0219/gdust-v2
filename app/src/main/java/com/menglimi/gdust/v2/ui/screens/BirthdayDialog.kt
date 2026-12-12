package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.R
import com.menglimi.gdust.v2.ui.AppUiTokens

/** 贺图不含固定姓名或年龄；只在已取得生日的当天打开。 */
@Composable
internal fun BirthdayDialog(onDismiss: () -> Unit) {
    NexioDialog(
        show = true,
        title = "生日快乐",
        summary = "今天，给你留一份祝福",
        onDismiss = onDismiss,
    ) {
        NexioDialogText("愿新的一岁，有热爱的事，也有好好休息的时间。")
        Image(
            painter = painterResource(R.drawable.birthday_gift),
            contentDescription = "两位角色为你送上生日祝福",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().aspectRatio(1080f / 714f)
                .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner)),
        )
        NexioDialogText("今天的课程可以照常安排，快乐也记得留给自己。")
        NexioActionButton("收下祝福", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}
