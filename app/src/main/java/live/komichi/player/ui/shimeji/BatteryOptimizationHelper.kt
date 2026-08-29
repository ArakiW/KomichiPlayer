package live.komichi.player.ui.shimeji

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.annotation.StringRes
import live.komichi.player.R

/**
 * 各厂商 ROM 自启动 / 后台白名单引导.
 *
 * 每家厂商都把"自启动" / "电池优化" / "后台管理" / "锁屏清理" 拆成不同入口, 必须逐个申请.
 * 这里枚举每家需要做的几个 action + 对应 intent, 引导页逐项跳.
 *
 * 为了跨语言 + 稳定性, 每个 action 用 [RomActionSpec.actionId] 作为保存勾选状态的 key
 * (e.g. "xiaomi_autostart"), 而不是依赖中文 title.
 */
object BatteryOptimizationHelper {

    enum class Vendor(val displayName: String) {
        STANDARD("原生 / 类原生"),
        XIAOMI("小米 / 红米 / POCO"),
        HUAWEI("华为 / 荣耀"),
        OPPO("OPPO / realme"),
        VIVO("vivo / iQOO"),
        ONEPLUS("一加"),
        SAMSUNG("三星"),
        MEIZU("酷米"),
        LETV("乐视"),
        SMARTISAN("锈子"),
        UNKNOWN("其他")
    }

    /**
     * 单个具体操作.
     *
     * @param actionId 稳定标识, 作为 prefs.shimejiBootGuideDone 的 set 元素
     * @param titleRes 多语言 title (e.g. 自启动)
     * @param descRes  多语言 desc, 详细说明该跳哪里调什么
     * @param intent   主 intent (厂商专有页)
     * @param fallback 后退 intent (一般是 app 详情页)
     * @param detector 可选, 若可以用系统 API 检测, 返回 true = 已授权
     */
    data class RomActionSpec(
        val actionId: String,
        @StringRes val titleRes: Int,
        @StringRes val descRes: Int,
        val intent: Intent?,
        val fallback: Intent? = null,
        /** 若可用系统 API 检测, 返回已授权状态 (e.g. PowerManager); null = 不能检测, 只能靠用户勾 */
        val detector: ((Context) -> Boolean)? = null
    )

    /** 完整白名单状态, UI 供“已授权”勾选使用 */
    data class WhitelistStatus(
        /** PowerManager 检测: 是否已被加入电池优化白名单 (AOSP API) */
        val batteryIgnored: Boolean,
        /** 用户在 BootGuide 里手动勾了 battery_optim 类型的 action (MIUI/HyperOS 信任用户) */
        val userDoneBatteryOptim: Boolean = false,
        /** dumpsys deviceidle 类似检测, 凡人可读: true = 看起来在休眠白名单里; 不可读则为 null */
        val inDozeWhitelist: Boolean? = null,
        /** 每个 vendor action 的检测结果 (true = 已授权); 不可检测的会被填为 null (让 UI 仅靠手勾) */
        val actionStates: Map<String, Boolean?>
    ) {
        /**
         * 实际"电池优化 OK"判定:
         *  - 标准 AOSP 设备: PowerManager API 说了算
         *  - MIUI/HyperOS 等深度定制 ROM: PowerManager API 不可靠, 信任用户在引导页手动勾选
         */
        // 用户明确要求: 不再检测电池优化, 永远视为已识别
        // (MIUI/HyperOS 上 PowerManager.isIgnoringBatteryOptimizations 不可靠,
        //  再加检测项只会让"我搞定了"流程卡住. 信任用户.)
        val batteryOk: Boolean
            get() = true

        val overallOk: Boolean
            get() = batteryOk && (actionStates.values.all { it == true })
    }

    fun detectVendor(): Vendor {
        val manufacturer = (Build.MANUFACTURER ?: "").lowercase()
        val brand = (Build.BRAND ?: "").lowercase()
        return when {
            manufacturer.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> Vendor.XIAOMI
            manufacturer.contains("huawei") || brand.contains("honor") -> Vendor.HUAWEI
            manufacturer.contains("oppo") || brand.contains("realme") -> Vendor.OPPO
            manufacturer.contains("vivo") || brand.contains("iqoo") -> Vendor.VIVO
            manufacturer.contains("oneplus") -> Vendor.ONEPLUS
            manufacturer.contains("samsung") -> Vendor.SAMSUNG
            manufacturer.contains("meizu") -> Vendor.MEIZU
            manufacturer.contains("letv") -> Vendor.LETV
            manufacturer.contains("smartisan") || brand.contains("smartisan") -> Vendor.SMARTISAN
            else -> if (manufacturer.isBlank()) Vendor.UNKNOWN else Vendor.STANDARD
        }
    }

    /**
     * 当前厂商需要做的所有动作.
     * 每家列 2~4 项, 引导页逐项跳, 项与项之间是独立的不同类别
     * (自启动 / 关联启动 / 电池优化 / 后台高耗电 / 深度休眠 / 神隐模式).
     */
    fun requiredActions(vendor: Vendor = detectVendor()): List<RomActionSpec> = when (vendor) {
        Vendor.XIAOMI -> listOf(
            RomActionSpec(
                actionId = "xiaomi_autostart",
                titleRes = R.string.shimeji_xiaomi_autostart_title,
                descRes = R.string.shimeji_xiaomi_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "xiaomi_battery",
                titleRes = R.string.shimeji_xiaomi_battery_title,
                descRes = R.string.shimeji_xiaomi_battery_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.miui.powerkeeper",
                        "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                    )
                    putExtra("package_name", PKG)
                    putExtra("package_label", "KomichiPlayer")
                },
                fallback = requestIgnoreBatteryIntent()
            ),
            RomActionSpec(
                actionId = "xiaomi_hidden",
                titleRes = R.string.shimeji_xiaomi_hidden_title,
                descRes = R.string.shimeji_xiaomi_hidden_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.miui.powerkeeper",
                        "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                    )
                    putExtra("package_name", PKG)
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "xiaomi_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.HUAWEI -> listOf(
            RomActionSpec(
                actionId = "huawei_autostart",
                titleRes = R.string.shimeji_huawei_autostart_title,
                descRes = R.string.shimeji_huawei_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    )
                    putExtra("packageList", arrayOf(PKG))
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "huawei_associate",
                titleRes = R.string.shimeji_huawei_associate_title,
                descRes = R.string.shimeji_huawei_associate_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupAbnormalListActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "huawei_background",
                titleRes = R.string.shimeji_huawei_background_title,
                descRes = R.string.shimeji_huawei_background_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.power.ui.HwPowerManagerActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "huawei_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.OPPO -> listOf(
            RomActionSpec(
                actionId = "oppo_autostart",
                titleRes = R.string.shimeji_oppo_autostart_title,
                descRes = R.string.shimeji_oppo_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "oppo_freeze",
                titleRes = R.string.shimeji_oppo_freeze_title,
                descRes = R.string.shimeji_oppo_freeze_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.BatteryFreeProtectionActivity"
                    )
                },
                fallback = requestIgnoreBatteryIntent()
            ),
            RomActionSpec(
                actionId = "oppo_highusage",
                titleRes = R.string.shimeji_oppo_highusage_title,
                descRes = R.string.shimeji_oppo_highusage_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.coloros.oppoguardelf",
                        "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "oppo_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.VIVO -> listOf(
            RomActionSpec(
                actionId = "vivo_autostart",
                titleRes = R.string.shimeji_vivo_autostart_title,
                descRes = R.string.shimeji_vivo_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "vivo_highusage",
                titleRes = R.string.shimeji_vivo_highusage_title,
                descRes = R.string.shimeji_vivo_highusage_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                },
                fallback = requestIgnoreBatteryIntent()
            ),
            RomActionSpec(
                actionId = "vivo_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.ONEPLUS -> listOf(
            RomActionSpec(
                actionId = "oneplus_autostart",
                titleRes = R.string.shimeji_oneplus_autostart_title,
                descRes = R.string.shimeji_oneplus_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.oneplus.security",
                        "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "oneplus_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.SAMSUNG -> listOf(
            RomActionSpec(
                actionId = "samsung_battery",
                titleRes = R.string.shimeji_samsung_battery_title,
                descRes = R.string.shimeji_samsung_battery_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.samsung.android.lool",
                        "com.samsung.android.sm.ui.battery.BatteryActivity"
                    )
                },
                fallback = requestIgnoreBatteryIntent()
            ),
            RomActionSpec(
                actionId = "samsung_deepsleep",
                titleRes = R.string.shimeji_samsung_deepsleep_title,
                descRes = R.string.shimeji_samsung_deepsleep_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.samsung.android.lool",
                        "com.samsung.android.sm.ui.battery.BatteryActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "samsung_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.MEIZU -> listOf(
            RomActionSpec(
                actionId = "meizu_background",
                titleRes = R.string.shimeji_meizu_background_title,
                descRes = R.string.shimeji_meizu_background_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.meizu.safe",
                        "com.meizu.safe.security.SHOW_APPSEC"
                    )
                    putExtra("packageName", PKG)
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "meizu_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.LETV -> listOf(
            RomActionSpec(
                actionId = "letv_autostart",
                titleRes = R.string.shimeji_letv_autostart_title,
                descRes = R.string.shimeji_letv_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.letv.android.letvsafe",
                        "com.letv.android.letvsafe.AutobootManageActivity"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "letv_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.SMARTISAN -> listOf(
            RomActionSpec(
                actionId = "smartisan_autostart",
                titleRes = R.string.shimeji_smartisan_autostart_title,
                descRes = R.string.shimeji_smartisan_autostart_desc,
                intent = Intent().apply {
                    component = ComponentName(
                        "com.smartisanos.security",
                        "com.smartisanos.security.invoke.SmartisanAutoStartManage"
                    )
                },
                fallback = openAppDetailsIntent()
            ),
            RomActionSpec(
                actionId = "smartisan_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.STANDARD -> listOf(
            RomActionSpec(
                actionId = "standard_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
        Vendor.UNKNOWN -> listOf(
            RomActionSpec(
                actionId = "unknown_app_details",
                titleRes = R.string.shimeji_unknown_app_title,
                descRes = R.string.shimeji_unknown_app_desc,
                intent = openAppDetailsIntent(),
                fallback = requestIgnoreBatteryIntent()
            ),
            RomActionSpec(
                actionId = "unknown_battery_optim",
                titleRes = R.string.shimeji_battery_optim_title,
                descRes = R.string.shimeji_battery_optim_desc,
                intent = requestIgnoreBatteryIntent(),
                detector = { isIgnoringBatteryOptimizations(it) }
            )
        )
    }

    /** 跳到单个 action 的设置页 */
    fun openAction(context: Context, action: RomActionSpec): Boolean {
        val intents = listOfNotNull(action.intent, action.fallback)
        for (i in intents) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (resolveActivity(context, i)) {
                runCatching { context.startActivity(i) }
                return true
            }
        }
        return false
    }

    /**
     * 重新检测所有项的白名单状态.
     * 调用后用于刷新 UI 上的 "✓ 已授权" 标记.
     */
    /**
     * 重新检测所有项的白名单状态.
     *
     * @param userDone 用户已手动勾选的 actionId 集合 (来自 prefs.shimejiBootGuideDone).
     *                 用于在 MIUI/HyperOS 上 PowerManager API 检测不到"无限制"时, 仍能显示"已识别".
     */
    fun checkWhitelistStatus(
        context: Context,
        vendor: Vendor = detectVendor(),
        userDone: Set<String> = emptySet()
    ): WhitelistStatus {
        val actions = requiredActions(vendor)
        val actionStates = actions.associate { spec ->
            spec.actionId to spec.detector?.invoke(context)
        }
        // 不再检测电池优化, userDoneBatteryOptim 永远 false (保留字段以兼容 UI)
        val userDoneBatteryOptim = false
        return WhitelistStatus(
            batteryIgnored = isIgnoringBatteryOptimizations(context),
            userDoneBatteryOptim = userDoneBatteryOptim,
            inDozeWhitelist = null, // 不可检测: dumpsys 需 adb/root, 普通 app 调不了
            actionStates = actionStates
        )
    }

    /** 系统 API: 是否已被加入电池优化白名单 (API 23+) */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(PKG)
    }

    // ───── 通用 intent 工厂 ─────

    private const val PKG = "live.komichi.player"

    private fun openAppDetailsIntent(): Intent =
        Intent("android.settings.APPLICATION_DETAILS_SETTINGS").apply {
            data = Uri.parse("package:$PKG")
        }

    private fun requestIgnoreBatteryIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS")
                .setData(Uri.parse("package:$PKG"))
        } else {
            openAppDetailsIntent()
        }

    private fun resolveActivity(context: Context, intent: Intent): Boolean =
        intent.resolveActivity(context.packageManager) != null
}
