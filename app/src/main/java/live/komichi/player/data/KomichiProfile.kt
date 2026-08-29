package live.komichi.player.data

/**
 * 一条 komichi.cn / moegirl / komichi-vup 公共页面所公布的角色档案.
 */
data class KomichiProfile(
    val heroSloganCn: String,
    val catchphraseCn: String,
    val conceptCn: String,
    val birthday: String,
    val zodiac: String,
    val height: String,
    val age: String,
    val fanName: String,
    val xiaoLuDay: String,
    val supportColorHex: String,
    val bilibiliSpaceUrl: String,
    val bilibiliLiveUrl: String,
    val bilibiliTopicUrl: String,
    val moegirlUrl: String,
    val komichiCnUrl: String,
    val komichiVupUrl: String,
    val live2dModeler: String,
    val debut: String,
    val firstActivity: String,
    val weeklyLive: String,
    val topImageUrl: String,
    val avatarImageUrl: String,
    val characterImageUrl: String,
    val characterSignImageUrl: String,
    // 角色设定 — 扁平字段, 让 JSON 解析更直接
    val noteHairDeco: String,
    val noteBeautyMark: String,
    val noteScarf: String,
    val noteNecklace: String,
    val noteWeapon: String,
    val noteUniform: String,
    val achievements: List<Achievement>,
    val favoriteArtists: List<String>,
    val recentlyLikes: List<String>,
    val moePoints: List<String>,
    val favoriteItems: List<String>,
    val samePeriod: List<String>,
    val favoriteVTuber: List<String>,
    val themeColorPrimaryHex: String,
    val themeColorSecondaryHex: String,
    val themeColorSupportHex: String,
    val themeColorSite1Hex: String,
    val worldClockCities: List<String>,
    val site1: String,
    val site2: String,
    val site3: String,
    // 类型 + 副类型 (从 archetype 提取出来, UI 用)
    val roleCn: String,
    val subRoleCn: String
)

data class Achievement(val date: String, val note: String)