package live.komichi.player.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 凌晨四点计算器.
 *
 * 这是从 komichi-vup.com /four-am 复刻的小工具:
 *   - 用户输入北京时间 (HH:mm)
 *   - 计算此刻世界其他城市处于什么当地时间
 *   - 找出 "现在正在 04:00" 的城市 — 小路在那个十字路口等着你
 *
 * 服务端实现了一个更精美的世界时区地图, 这里做的是 "文字版" 替代品,
 * 但行为和站点保持一致 (使用固定的 +08 → UTC 偏移映射).
 */
object WorldClock {

    data class CityState(
        val nameCn: String,
        val timezoneId: String,
        val offsetHours: Int
    )

    /** 与站点 hero / four-am 的世界时钟顺序一致 */
    val CITIES = listOf(
        CityState("重慶", "Asia/Shanghai", +8),
        CityState("滋賀", "Asia/Tokyo", +9),
        CityState("盛岡", "Asia/Tokyo", +9),
        CityState("横浜", "Asia/Tokyo", +9),
        CityState("京都", "Asia/Tokyo", +9),
        CityState("札幌", "Asia/Tokyo", +9),
        CityState("京都", "Asia/Tokyo", +9),
        CityState("高知", "Asia/Tokyo", +9),
        CityState("東京", "Asia/Tokyo", +9),
        CityState("上海", "Asia/Shanghai", +8),
        CityState("台北", "Asia/Taipei", +8),
        CityState("香港", "Asia/Hong_Kong", +8),
        CityState("新加坡", "Asia/Singapore", +8),
        CityState("曼谷", "Asia/Bangkok", +7),
        CityState("首尔", "Asia/Seoul", +9),
        CityState("迪拜", "Asia/Dubai", +4),
        CityState("柏林", "Europe/Berlin", +1),
        CityState("巴黎", "Europe/Paris", +1),
        CityState("伦敦", "Europe/London", 0),
        CityState("纽约", "America/New_York", -5),
        CityState("洛杉矶", "America/Los_Angeles", -8),
        CityState("悉尼", "Australia/Sydney", +11)
    )

    data class CityAtFourAm(
        val city: CityState,
        val localTime: String,
        val isCurrentlyFourAm: Boolean
    )

    /**
     * @param beijingHourHourMinute "13:25"
     * @return 当此刻世界上每个城市的本地时间, 标记是否 = 04:00
     */
    fun compute(beijingHourHourMinute: String): List<CityAtFourAm> {
        val parts = beijingHourHourMinute.split(":")
        if (parts.size != 2) return emptyList()
        val hh = parts[0].toIntOrNull() ?: return emptyList()
        val mm = parts[1].toIntOrNull() ?: return emptyList()
        if (hh !in 0..23 || mm !in 0..59) return emptyList()
        val beijingMinutesFromMidnight = hh * 60 + mm

        return CITIES.distinctBy { it.timezoneId }.map { city ->
            val cityMinutesFromMidnight = beijingMinutesFromMidnight + (city.offsetHours - 8) * 60
            val norm = ((cityMinutesFromMidnight % (24 * 60)) + 24 * 60) % (24 * 60)
            val localHh = norm / 60
            val localMm = norm % 60
            val text = String.format(Locale.CHINA, "%02d:%02d", localHh, localMm)
            CityAtFourAm(
                city = city,
                localTime = text,
                isCurrentlyFourAm = localHh == 4 && localMm == 0
            )
        }
    }

    /** 当前北京时间 HH:mm */
    fun nowBeijing(): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.CHINA).apply {
            timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        }
        return fmt.format(Date())
    }
}