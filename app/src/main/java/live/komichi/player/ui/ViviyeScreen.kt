package live.komichi.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import live.komichi.player.data.LocalMediaScanner
import live.komichi.player.data.LocalViviClip
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.NavyDark
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary

/**
 * viviye (前世) 全屏神秘页面 ——
 * 入口: 点击主页面标题 10 次解锁.
 *
 * 展示 17 个 mp4 网格 (按文件大小倒序), 点一个 → 全屏 ExoPlayer 播放.
 * 背景: 深紫黑 + 神秘文字, 整体氛围"前世的回响".
 */
@Composable
fun ViviyeScreen(
    scanner: LocalMediaScanner,
    onClose: () -> Unit
) {
    var clips by remember { mutableStateOf<List<LocalViviClip>>(emptyList()) }
    var playingClip by remember { mutableStateOf<LocalViviClip?>(null) }
    var dirExists by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        clips = scanner.scanViviClips()
        dirExists = scanner.viviDirPath().let { java.io.File(it).exists() }
    }

    // 全屏播放态
    playingClip?.let { clip ->
        ViviClipPlayerScreen(clip = clip, onClose = { playingClip = null })
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B0B14), Color(0xFF1A0A1F), Color(0xFF0B0B14))
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部 bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                }
                Spacer(Modifier.size(8.dp))
                Column {
                    Text(
                        "前世 · viviye",
                        color = KomichiRed,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${clips.size} 段未名记忆 · ${scanner.formatSize(clips.sumOf { it.sizeBytes })}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            // 神秘文字
            Surface(
                color = Color(0x33DC3F51),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    "这里存放着一些没有标题的片段。它们来自某个你不曾记得的人。\n点击其中任何一段, 你会暂时回到她曾经存在过的某一刻。",
                    color = TextPrimary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (clips.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!dirExists) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("目录不存在", color = TextSecondary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(scanner.viviDirPath(), color = TextSecondary.copy(alpha = 0.6f), fontSize = 10.sp)
                            Spacer(Modifier.height(16.dp))
                            Text("用媒体包工具安装加密的 .kve 文件后，重新打开此页", color = TextSecondary.copy(alpha = 0.6f), fontSize = 11.sp)
                        }
                    } else {
                        Text("目录为空", color = TextSecondary, fontSize = 14.sp)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(clips, key = { it.fileName }) { clip ->
                        ViviClipCard(clip = clip, onClick = { playingClip = clip })
                    }
                }
            }
        }
    }
}

@Composable
private fun ViviClipCard(clip: LocalViviClip, onClick: () -> Unit) {
    Surface(
        color = Color(0x22FFFFFF),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            // 占位背景: 黑 + 神秘纹理
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A0F1F), Color(0xFF0B0510))
                        )
                    )
            )
            // 中央播放图标
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
            )
            // 底部信息
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = "片段 ${clip.fileName.take(6)}…",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = live.komichi.player.data.LocalMediaScanner::class.java.let {
                        // formatSize 静态调用: 写到全局 helper 里
                        // 这里直接拼一个 KB/MB 字符串避免循环依赖
                        val b = clip.sizeBytes
                        when {
                            b < 1024 -> "$b B"
                            b < 1024 * 1024 -> String.format("%.1f KB", b / 1024.0)
                            b < 1024L * 1024 * 1024 -> String.format("%.1f MB", b / 1024.0 / 1024.0)
                            else -> String.format("%.2f GB", b / 1024.0 / 1024.0 / 1024.0)
                        }
                    },
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 9.sp
                )
            }
        }
    }
}
