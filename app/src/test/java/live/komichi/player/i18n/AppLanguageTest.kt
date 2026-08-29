package live.komichi.player.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test fun englishTranslatesDynamicCounts() {
        val result = AppLanguageManager.translate(
            AppLanguage.ENGLISH,
            "47 首音频  ·  53 首翻唱  ·  2 张推荐"
        )
        assertTrue(result.contains("47 tracks"))
        assertTrue(result.contains("53 covers"))
        assertTrue(result.contains("2 picks"))
    }

    @Test fun japaneseTranslatesSettings() {
        assertEquals("表示設定", AppLanguageManager.translate(AppLanguage.JAPANESE, "显示设置"))
        assertEquals("言語", AppLanguageManager.translate(AppLanguage.JAPANESE, "语言"))
    }

    @Test fun traditionalChineseUsesTraditionalUiTerms() {
        assertEquals("顯示設定", AppLanguageManager.translate(AppLanguage.TRADITIONAL_CHINESE, "显示设置"))
        assertEquals("重新整理歌單", AppLanguageManager.translate(AppLanguage.TRADITIONAL_CHINESE, "刷新歌单"))
    }

    @Test fun simplifiedChinesePreservesSource() {
        assertEquals("小路中心", AppLanguageManager.translate(AppLanguage.SIMPLIFIED_CHINESE, "小路中心"))
    }
}
