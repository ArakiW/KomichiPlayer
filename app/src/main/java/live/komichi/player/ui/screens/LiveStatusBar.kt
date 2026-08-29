package live.komichi.player.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary
import live.komichi.player.util.BilibiliNavigation

/**
 * 小路 B 站直播状态条 —— 显示在播放器首页 TopBar 下方.
 *
 * 直播中: 红色高亮 + 🔴 + 标题 + "点击进入"
 * 未开播: 灰色 + 🕐 + "小路今天还没开播 · 房间 #xxxxx"
 *
 * 点击 → 跳 B 站直播间 live.bilibili.com/{roomId}
 */
@Composable
fun LiveStatusBar(
    isLive: Boolean,
    title: String,
    roomId: Long,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val onClick: () -> Unit = {
        BilibiliNavigation.openLiveRoom(ctx, roomId)
    }

    val bgBrush = if (isLive) {
        Brush.horizontalGradient(
            colors = listOf(
                KomichiRed.copy(alpha = 0.85f),
                KomichiRed.copy(alpha = 0.65f),
                Color(0xFFFF6B6B).copy(alpha = 0.75f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF2A2A35),
                Color(0xFF1A1A22)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgBrush)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isLive) {
                // 红色脉冲圆点 (LIVE)
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "小路正在直播中 · $title",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Rounded.PlayCircle,
                    contentDescription = "进入直播间",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = "未开播",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "当前未开播 · 房间 #$roomId",
                    color = TextPrimary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "进入",
                    color = KomichiRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.30f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
