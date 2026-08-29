package live.komichi.player.widget

/**
 * 6 个尺寸的 AppWidgetProvider 子类 (空, 共享 KomichiLiveWidgetProvider 实现).
 * 必须在 AndroidManifest 单独注册 receiver (每个 receiver 指向不同 xml/info).
 */
class LiveWidget1x1Provider : KomichiLiveWidgetProvider()
class LiveWidget1x2Provider : KomichiLiveWidgetProvider()
class LiveWidget2x1Provider : KomichiLiveWidgetProvider()
class LiveWidget2x2Provider : KomichiLiveWidgetProvider()
class LiveWidget4x1Provider : KomichiLiveWidgetProvider()
class LiveWidget4x2Provider : KomichiLiveWidgetProvider()
