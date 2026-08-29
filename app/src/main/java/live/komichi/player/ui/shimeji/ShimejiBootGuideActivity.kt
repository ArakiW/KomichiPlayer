package live.komichi.player.ui.shimeji

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import live.komichi.player.data.AppPreferences
import live.komichi.player.shimeji.ShimejiService
import live.komichi.player.ui.theme.Asphalt
import live.komichi.player.ui.theme.AsphaltDeep
import live.komichi.player.ui.theme.KomichiBlue
import live.komichi.player.ui.theme.KomichiBlueBright
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.KomichiYellow
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ROM 厂商"保活 / 自启动" 引导页.
 *
 * - 列出当前设备厂商需要申请的几项 (每项独立 actionId)
 * - 每项右侧能手勾 "已授权", 并保存到 prefs.shimejiBootGuideDone (actionId set)
 * - 能用 PowerManager API 检测的项 (电池优化), 会自动显示 "已识别 / 未识别" 状态
 * - 顶部显示 "上次完成于 X", 没有就显示 "还没走过"
 * - 点底部 "我搞定了" 同步 prefs.shimejiBootGuideDoneAt = now
 *
 * 入口: ShimejiPermissionActivity 完成 / MainActivity 启动时 / SettingsSheet "保活设置" 按钮.
 */
class ShimejiBootGuideActivity : live.komichi.player.i18n.LocalizedActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BootGuideScreen(
                onClose = { finish() }
            )
        }
    }
}

@Composable
private fun BootGuideScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val vendor = remember { BatteryOptimizationHelper.detectVendor() }
    val actions = remember { BatteryOptimizationHelper.requiredActions(vendor) }
    val done = remember {
        // 初始化: 从 prefs.shimejiBootGuideDone 读出勾选状态
        val saved = prefs.shimejiBootGuideDone
        mutableStateListOf<Boolean>().apply {
            actions.forEach { spec -> add(saved.contains(spec.actionId)) }
        }
    }
    // 刷新轮度: 点 rescan / 点去设置返回后, 重新读 PowerManager 检测
    var rescanTick by remember { mutableIntStateOf(0) }
    var topRescanTick by remember { mutableIntStateOf(0) }
    val status = remember(rescanTick, done) { BatteryOptimizationHelper.checkWhitelistStatus(context, vendor, prefs.shimejiBootGuideDone) }

    fun writeDoneBack() {
        val set = actions.mapIndexedNotNull { i, spec -> if (done[i]) spec.actionId else null }.toSet()
        prefs.shimejiBootGuideDone = set
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Asphalt)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(40.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "✨ 保活 / 自启动引导",
                        color = KomichiRed,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "检测到你是: ${vendor.displayName}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    // 上次完成时间
                    val lastDoneAt = prefs.shimejiBootGuideDoneAt
                    val lastText = if (lastDoneAt > 0L) {
                        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        "上次完成于 ${sdf.format(Date(lastDoneAt))}"
                    } else {
                        "还没走过这个流程"
                    }
                    Text(lastText, color = TextSecondary, fontSize = 10.sp)
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF222222))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Light)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "请按顺序在每个设置页里允许 KomichiPlayer 后台运行. 能用 API 检测的项会自动显示已识别, 其余手勾“已授权”。全做完点底部“我搞定了”。",
                color = TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(Modifier.height(10.dp))

            // 顶部状态条: 已授权 X/Y + rescan
            val authCount = done.count { it }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AsphaltDeep)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (status.batteryOk) KomichiBlue else KomichiRed)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "电池优化: ${if (status.batteryOk) "已识别" else "未识别"}",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    "已授权 $authCount / ${actions.size} 项",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF333333))
                        .clickable { rescanTick++ ; topRescanTick++ }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        "重新检测",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 18.dp)
            ) {
                items(actions.size) { idx ->
                    val action = actions[idx]
                    val isDone = done[idx]
                    val detected = action.detector?.let { it(context) }
                    BootGuideCard(
                        index = idx + 1,
                        action = action,
                        done = isDone,
                        detected = detected,
                        onOpen = {
                            BatteryOptimizationHelper.openAction(context, action)
                        },
                        onToggleDone = {
                            done[idx] = !done[idx]
                            writeDoneBack()
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(KomichiRed)
                    .clickable {
                        writeDoneBack()
                        prefs.shimejiBootGuideDoneAt = System.currentTimeMillis()
                        // 用户要求: 点 "我搞定了" 直接启动 Shimeji, 不再卡在未检测
                        runCatching { ShimejiService.start(context) }
                        onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "✨ 我搞定了",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "后期可以随时进设置重新走这个流程",
                color = TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun BootGuideCard(
    index: Int,
    action: BatteryOptimizationHelper.RomActionSpec,
    done: Boolean,
    /** null = 不能检测 (依赖手勾); true/false = API 检测结果 */
    detected: Boolean?,
    onOpen: () -> Unit,
    onToggleDone: () -> Unit
) {
    val context = LocalContext.current
    val titleText = context.getString(action.titleRes)
    val descText = context.getString(action.descRes)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (done) KomichiYellow.copy(alpha = 0.12f) else AsphaltDeep)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 步骤号
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (done) KomichiYellow else KomichiRed),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (done) "✓" else "$index",
                color = if (done) Color(0xFF1A1A1A) else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    titleText,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                if (detected != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (detected) KomichiBlue.copy(alpha = 0.22f)
                                else Color(0xFF553333))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            if (detected) "已识别" else "未识别",
                            color = if (detected) KomichiBlueBright else Color(0xFFFF8888.toInt()),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Text(
                descText,
                color = TextSecondary,
                fontSize = 10.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "去设置",
            color = KomichiRed,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onOpen() }
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (done) KomichiYellow else Color(0xFF333333))
                .clickable { onToggleDone() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (done) "✓" else "",
                color = if (done) Color(0xFF1A1A1A) else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
