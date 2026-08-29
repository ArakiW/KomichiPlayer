@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package live.komichi.player.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import live.komichi.player.data.LocalRecording
import live.komichi.player.data.LocalViviClip
import live.komichi.player.data.EncryptedMedia
import java.io.File

/**
 * 本地视频播放器 ——
 * 用 ExoPlayer 播本地 mp4 (file:// URI).
 *
 * ## ass 字幕说明
 * 4016 录播带 .ass 字幕, ExoPlayer 不原生支持 ass. 完整实现要:
 *   1. 引入 exoplayer-ffmpeg 或自己写 ass 解析器
 *   2. 用 SubtitleView 渲染
 * 这次只播视频, ass 字幕暂时忽略 (用户说 exo_native 但不强制 ass).
 *
 * ## 来源
 *   - 录播: [LocalRecording] (有 Cover + 多段视频 + 字幕)
 *   - viviye: [LocalViviClip] (单 mp4)
 */
@OptIn(UnstableApi::class)
@Composable
fun LocalRecordingPlayerScreen(
    recording: LocalRecording,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val videoPath = recording.firstVideo ?: run {
        // 退路: 没视频就关
        onClose()
        return
    }

    val exoPlayer = rememberVideoPlayer(context, videoPath)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ExoPlayer view
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 顶部 bar: 返回 + 标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(recording.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(recording.dateLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ViviClipPlayerScreen(
    clip: LocalViviClip,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var playableFile by remember(clip.videoPath) { mutableStateOf<File?>(null) }
    var decryptError by remember(clip.videoPath) { mutableStateOf<String?>(null) }
    LaunchedEffect(clip.videoPath) {
        runCatching {
            if (clip.encrypted) EncryptedMedia.decryptForPlayback(context, File(clip.videoPath))
            else File(clip.videoPath)
        }.onSuccess { playableFile = it }
            .onFailure { decryptError = it.message ?: "解密失败" }
    }
    DisposableEffect(clip.videoPath) {
        onDispose { if (clip.encrypted) EncryptedMedia.removePlaybackCopy(playableFile) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        playableFile?.let { file ->
            val exoPlayer = rememberVideoPlayer(context, file.absolutePath)
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } ?: Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (decryptError == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text("正在安全解密…", color = Color.White)
                }
            } else {
                Text(decryptError ?: "解密失败", color = Color.White)
            }
        }

        // 顶部 bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text("前世 · ${clip.fileName.take(8)}…", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("viviye · 加密媒体", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun rememberVideoPlayer(context: Context, videoPath: String): ExoPlayer {
    val exoPlayer = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            val uri = Uri.fromFile(File(videoPath))
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(videoPath) {
        onDispose {
            exoPlayer.release()
        }
    }
    return exoPlayer
}
