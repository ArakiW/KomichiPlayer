package live.komichi.player.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import live.komichi.player.i18n.AppLanguage
import live.komichi.player.i18n.AppLanguageManager

/**
 * 全局用户偏好 (字号 / 列表布局 / 桌面小人 / 闹钟 / ...).
 *
 * 我们用 SharedPreferences 而不是 DataStore, 保持依赖最小化.
 * 同步读, 但所有读到的结果都在 ViewModel 里 collectAsState.
 */
class AppPreferences(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * 注册 SharedPreferences 变化监听器.
     * 调用者负责在不再需要时调 [unregisterListener] 卸载.
     */
    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    /** 字号缩放 (0.85 - 1.5), 默认 1.0 */
    var fontScale: Float
        get() = prefs.getFloat(KEY_FONT_SCALE, DEFAULT_FONT_SCALE)
        set(value) {
            prefs.edit { putFloat(KEY_FONT_SCALE, value.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)) }
        }

    /** 是否启用紧凑模式 (对老款/小屏手机友好, 减小间距) */
    var compactMode: Boolean
        get() = prefs.getBoolean(KEY_COMPACT, false)
        set(value) { prefs.edit { putBoolean(KEY_COMPACT, value) } }

    val language: AppLanguage get() = AppLanguageManager.current(appContext)
    val hasSelectedLanguage: Boolean get() = AppLanguageManager.hasSelected(appContext)
    fun selectLanguage(language: AppLanguage) = AppLanguageManager.select(appContext, language)

    // ───── 桌面小人 (小路) 设置 ─────

    /** 总开关: 是否启用小路桌面小人 */
    var petEnabled: Boolean
        get() = prefs.getBoolean(KEY_PET_ENABLED, true)
        set(value) { prefs.edit { putBoolean(KEY_PET_ENABLED, value) } }

    /** 数量 (0~5), 0 = 不显示任何 mascot, 默认 1 */
    var petCount: Int
        get() = prefs.getInt(KEY_PET_COUNT, DEFAULT_PET_COUNT)
        set(value) { prefs.edit { putInt(KEY_PET_COUNT, value.coerceIn(MIN_PET_COUNT, MAX_PET_COUNT)) } }

    /**
     * 显示范围:
     *   0 = 全部屏 (包含抽屉弹出时也跑)
     *   1 = 仅主屏 (播放控制屏; 弹出抽屉 / 切到"小路中心"时暂停)
     */
    var petScope: Int
        get() = prefs.getInt(KEY_PET_SCOPE, 0)
        set(value) { prefs.edit { putInt(KEY_PET_SCOPE, value.coerceIn(0, 1)) } }

    /**
     * 折叠屏分屏选择:
     *   0 = 双屏都跑 (铰链两侧都能走, 跨铰链不会被裁)
     *   1 = 仅上/左半 (横折 = 仅上屏; 竖折 = 仅左屏)
     *   2 = 仅下/右半 (横折 = 仅下屏; 竖折 = 仅右屏)
     *   3 = 自动 (默认: 不强制半屏, 在铰链两侧都走; 折叠屏特有的"避开铰链"留给未来)
     */
    var petFoldableSide: Int
        get() = prefs.getInt(KEY_PET_FOLDABLE_SIDE, 0)
        set(value) { prefs.edit { putInt(KEY_PET_FOLDABLE_SIDE, value.coerceIn(0, 3)) } }

    /** 走路速度 (px / 秒), 范围 30~300, 默认 110 */
    var petWalkSpeed: Float
        get() = prefs.getFloat(KEY_PET_WALK_SPEED, DEFAULT_PET_WALK_SPEED)
        set(value) { prefs.edit { putFloat(KEY_PET_WALK_SPEED, value.coerceIn(MIN_PET_WALK_SPEED, MAX_PET_WALK_SPEED)) } }

    /** sprite 渲染大小 (dp), 范围 60~260, 默认 130 */
    var petSpriteDp: Int
        get() = prefs.getInt(KEY_PET_SPRITE_DP, DEFAULT_PET_SPRITE_DP)
        set(value) { prefs.edit { putInt(KEY_PET_SPRITE_DP, value.coerceIn(MIN_PET_SPRITE_DP, MAX_PET_SPRITE_DP)) } }

    /**
     * 小路样式:
     *   0 = 正常版 (komichi_walk_sheet.png, 4 帧走路动画)
     *   1 = Q 版表情 (komichi_qver_sheet.png, 6x3=18 帧表情包, 走/静都按 phase 轮换)
     */
    var petStyle: Int
        get() = prefs.getInt(KEY_PET_STYLE, DEFAULT_PET_STYLE)
        set(value) { prefs.edit { putInt(KEY_PET_STYLE, value.coerceIn(0, 1)) } }

    /**
     * 边缘吸附 (px). 小路走到屏幕边缘时, 中心不会贴到 x=0 (否则半透明区太大点不到),
     * 而是保留 [edgeInsetPx] 的内边距. WALK/CLIMB/拖动都遵守这个值.
     * 默认 spriteP * 0.18. 在 spriteP=180dp=675px 时约 120px, sprite 中心离屏幕边
     * 大约 1/3 spriteP, 既显得"贴边"又能用普通 tap 命中.
     */
    var petEdgeInsetDp: Int
        get() = prefs.getInt(KEY_PET_EDGE_INSET_DP, DEFAULT_PET_EDGE_INSET_DP)
        set(value) { prefs.edit { putInt(KEY_PET_EDGE_INSET_DP, value.coerceIn(MIN_PET_EDGE_INSET_DP, MAX_PET_EDGE_INSET_DP)) } }

    // ───── B 站动态同步 ─────

    /** 是否开启后台动态同步 + 通知推送 */
    var dynamicSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_SYNC, true)
        set(value) { prefs.edit { putBoolean(KEY_DYNAMIC_SYNC, value) } }

    /** 上一次成功轮询到的真实直播状态，用来只在“未开播 -> 开播”时通知一次。 */
    var lastKnownLive: Boolean
        get() = prefs.getBoolean(KEY_LAST_KNOWN_LIVE, false)
        set(value) { prefs.edit { putBoolean(KEY_LAST_KNOWN_LIVE, value) } }

    /** 上次同步时间 (ms) — 用于 UI 显示 "最后同步于 X 分钟前" */
    var lastDynamicSyncAt: Long
        get() = prefs.getLong(KEY_DYNAMIC_LAST_AT, 0L)
        set(value) { prefs.edit { putLong(KEY_DYNAMIC_LAST_AT, value) } }

    /**
     * 已推送通知的动态 id 集合 (StringSet).
     * WorkManager 比对差集后只对"新"动态发通知, 避免重复推送.
     */
    var notifiedDynamicIds: Set<String>
        get() = prefs.getStringSet(KEY_DYNAMIC_NOTIFIED, emptySet()) ?: emptySet()
        set(value) {
            // 限制最多 200 个, 防止 SharedPreferences 膨胀
            val trimmed = if (value.size > 200) value.toList().takeLast(200).toSet() else value
            prefs.edit { putStringSet(KEY_DYNAMIC_NOTIFIED, trimmed) }
        }

    /**
     * 各动态的回复计数 Map: dynamic_id -> count.
     * WorkManager 每次拉回复数后写入; 比对旧值, 增加就推通知.
     */
    var replyCountByDynamic: Map<String, Int>
        get() {
            val raw = prefs.getString(KEY_REPLY_COUNTS, "") ?: ""
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                raw.split(';').mapNotNull { kv ->
                    val parts = kv.split(':', limit = 2)
                    if (parts.size == 2) {
                        val k = parts[0]
                        val v = parts[1].toIntOrNull()
                        if (k.isNotBlank() && v != null) k to v else null
                    } else null
                }.toMap()
            }.getOrDefault(emptyMap())
        }
        set(value) {
            // 限制 100 条; 序列化: id1:count1;id2:count2
            val str = value.entries.toList().takeLast(100).joinToString(";") { "${it.key}:${it.value}" }
            prefs.edit { putString(KEY_REPLY_COUNTS, str) }
        }

    /** 已通知过的回复 rpid 集合 (避免重复推) */
    var notifiedReplyRpids: Set<String>
        get() = prefs.getStringSet(KEY_REPLY_NOTIFIED, emptySet()) ?: emptySet()
        set(value) {
            val trimmed = if (value.size > 500) value.toList().takeLast(500).toSet() else value
            prefs.edit { putStringSet(KEY_REPLY_NOTIFIED, trimmed) }
        }

    // ───── Shimeji 引导完成状态 ─────

    /** 用户点过"我搞定了"的时间戳. 0 = 还没走过引导. */
    var shimejiBootGuideDoneAt: Long
        get() = prefs.getLong(KEY_SHIMEJI_GUIDE_DONE_AT, 0L)
        set(value) { prefs.edit { putLong(KEY_SHIMEJI_GUIDE_DONE_AT, value) } }

    /**
     * 用户在引导页勾选的"已完成"项 — key = RomAction title (稳定标识), value = boolean.
     * 重新进入引导页时, 已勾的会显示 ✓ (持久化).
     */
    var shimejiBootGuideDone: Set<String>
        get() = prefs.getStringSet(KEY_SHIMEJI_GUIDE_DONE, emptySet()) ?: emptySet()
        set(value) { prefs.edit { putStringSet(KEY_SHIMEJI_GUIDE_DONE, value) } }

    /** Shimeji 服务的"上次心跳时间". 由 ShimejiHeartbeatJob 每 15 分钟写一次. */
    var shimejiLastHeartbeatAt: Long
        get() = prefs.getLong(KEY_SHIMEJI_HEARTBEAT, 0L)
        set(value) { prefs.edit { putLong(KEY_SHIMEJI_HEARTBEAT, value) } }

    /** B 站 SESSDATA (登录态 cookie). 用户在设置里手动填, 用于拉 B 站动态 API. */
    var bilibiliSessdata: String
        get() = prefs.getString(KEY_BILIBILI_SESSDATA, "") ?: ""
        set(value) { prefs.edit { putString(KEY_BILIBILI_SESSDATA, value) } }

    /** 用户是否 dismiss 过 B 站授权 Dialog. true 后不再弹 */
    var biliAuthDismissed: Boolean
        get() = prefs.getBoolean(KEY_BILI_AUTH_DISMISSED, false)
        set(value) { prefs.edit { putBoolean(KEY_BILI_AUTH_DISMISSED, value) } }

    companion object {
        // 给 BilibiliDynamicRepository 静态访问 (无需 Context)
        @JvmStatic var sBilibiliSessdata: String = ""

        private const val PREFS = "komichi_app_prefs"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_COMPACT = "compact_mode"
        private const val KEY_PET_ENABLED = "pet_enabled"
        const val KEY_PET_COUNT = "pet_count"
        private const val KEY_PET_SCOPE = "pet_scope"
        private const val KEY_PET_FOLDABLE_SIDE = "pet_foldable_side"
        const val KEY_PET_WALK_SPEED = "pet_walk_speed"
        const val KEY_PET_SPRITE_DP = "pet_sprite_dp"
        const val KEY_PET_STYLE = "pet_style"
        const val KEY_PET_EDGE_INSET_DP = "pet_edge_inset_dp"
        private const val KEY_DYNAMIC_SYNC = "dynamic_sync_enabled"
        private const val KEY_LAST_KNOWN_LIVE = "last_known_live"
        private const val KEY_DYNAMIC_LAST_AT = "dynamic_last_sync_at"
        private const val KEY_DYNAMIC_NOTIFIED = "dynamic_notified_ids"
        private const val KEY_REPLY_COUNTS = "reply_counts"
        private const val KEY_REPLY_NOTIFIED = "reply_notified_rpids"

        // ── Shimeji 引导 / 心跳 (见 BatteryOptimizationHelper / ShimejiHeartbeatJob) ──
        private const val KEY_SHIMEJI_GUIDE_DONE_AT = "shimeji_guide_done_at"
        private const val KEY_SHIMEJI_GUIDE_DONE = "shimeji_guide_done"
        private const val KEY_SHIMEJI_HEARTBEAT = "shimeji_heartbeat"
        private const val KEY_BILIBILI_SESSDATA = "bilibili_sessdata"
        private const val KEY_BILI_AUTH_DISMISSED = "bili_auth_dismissed"

        const val DEFAULT_FONT_SCALE = 1.0f
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.50f

        /** 预设档位, 5 档 */
        val FONT_SCALE_PRESETS = listOf(0.85f, 1.0f, 1.15f, 1.30f, 1.50f)

        /** 桌面小人数量档位 */
        val PET_COUNT_PRESETS = listOf(0, 1, 2, 3, 4, 5)
        const val DEFAULT_PET_COUNT = 1
        const val MIN_PET_COUNT = 0
        const val MAX_PET_COUNT = 5

        const val DEFAULT_PET_WALK_SPEED = 110f
        const val MIN_PET_WALK_SPEED = 30f
        const val MAX_PET_WALK_SPEED = 300f

        // 默认 180dp: 让头部 (792x1344 sprite 顶部 ~25%) 在大多数设备上 ~80px,
        // 脸部细节 (紫眼/嘴/皮肤) 在屏幕上一眼能看清. 之前 130dp 时头部只 ~50px,
        // 脸部细节被缩成"一坨",看起来像"脸没了"——其实 sprite 本体一直有脸.
        const val DEFAULT_PET_SPRITE_DP = 180
        const val MIN_PET_SPRITE_DP = 80
        const val MAX_PET_SPRITE_DP = 320

        /** petStyle 默认值: 0=正常版 */
        const val DEFAULT_PET_STYLE = 0

        /** 边缘吸附: 0 ~ spriteP 的一半, 默认 0.18 * spriteP. 0 = 完全贴边, spriteP/2 = 中心永远在屏幕中央 */
        const val DEFAULT_PET_EDGE_INSET_DP = 32  // 32dp = spriteP(180dp) 的 18%
        const val MIN_PET_EDGE_INSET_DP = 0
        const val MAX_PET_EDGE_INSET_DP = 100
    }
}
