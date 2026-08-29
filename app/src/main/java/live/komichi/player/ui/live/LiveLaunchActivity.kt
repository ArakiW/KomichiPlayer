package live.komichi.player.ui.live

import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import live.komichi.player.ui.theme.Asphalt
import live.komichi.player.ui.theme.KomichiPlayerTheme
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary
import live.komichi.player.util.BilibiliNavigation

/** 锁屏直播提醒页。付费、关注等账号动作仍交给官方 B 站 App 确认。 */
class LiveLaunchActivity : live.komichi.player.i18n.LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val roomId = intent.getLongExtra(EXTRA_ROOM_ID, BilibiliNavigation.KOMICHI_ROOM_ID)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "四时小路正在直播" }
        setContent {
            KomichiPlayerTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF2B0D18), Asphalt, Color(0xFF101225))
                            )
                        )
                        .padding(horizontal = 28.dp, vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("🔴 LIVE", color = KomichiRed, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(18.dp))
                    Text(
                        title,
                        color = TextPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("B 站直播间 #$roomId", color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = {
                            BilibiliNavigation.openLiveRoom(this@LiveLaunchActivity, roomId)
                            finish()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KomichiRed)
                    ) {
                        Text("进入直播间", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { finish() }) {
                        Text("稍后再看", color = TextSecondary)
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_ROOM_ID = "room_id"
        const val EXTRA_TITLE = "live_title"
    }
}
