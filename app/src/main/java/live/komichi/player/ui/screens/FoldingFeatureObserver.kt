package live.komichi.player.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.collect

/**
 * 折叠屏状态 — 通过 Jetpack WindowManager 监听当前 Activity 的 FoldingFeature.
 *
 * 返回的 FoldState 表达:
 *   - isFoldable: 当前是否处于"半开 / 折叠"状态 (FLAT 时 isFoldable = false)
 *   - orientation: 横折 (HORIZONTAL) / 竖折 (VERTICAL) — 横折 = 上下两半, 竖折 = 左右两半
 *   - isSeparating: 铰链是否真的把屏幕分成了两个逻辑区域 (true 时 pet 跨铰链会被视觉割裂)
 *   - foldBoundsPx: 铰链矩形 (用 px 表达, 内部 Box 在 dp 体系下需要 / density)
 */
data class FoldState(
    val isFoldable: Boolean = false,
    val isSeparating: Boolean = false,
    val orientation: FoldingFeature.Orientation? = null,
    val foldBoundsPx: androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect.Zero
) {
    companion object {
        val Flat = FoldState()
    }
}

@Composable
@SuppressLint("ProduceStateDoesNotAssignValue")
fun rememberFoldState(): State<FoldState> {
    val context = LocalContext.current
    val activity = context as? Activity

    return produceState(initialValue = FoldState.Flat, key1 = activity) {
        value = FoldState.Flat
        if (activity == null) {
            value = FoldState.Flat
            return@produceState
        }
        // activity 一变就重新订阅
        try {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val folding = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                    value = if (folding == null) {
                        FoldState.Flat
                    } else {
                        FoldState(
                            isFoldable = folding.state == FoldingFeature.State.HALF_OPENED,
                            isSeparating = folding.isSeparating,
                            orientation = folding.orientation,
                            foldBoundsPx = androidx.compose.ui.geometry.Rect(
                                left = folding.bounds.left.toFloat(),
                                top = folding.bounds.top.toFloat(),
                                right = folding.bounds.right.toFloat(),
                                bottom = folding.bounds.bottom.toFloat()
                            )
                        )
                    }
                }
        } catch (t: Throwable) {
            // 设备不支持 WindowInfoTracker (老 OS / 没有 window 依赖时) — 静默回退到 Flat
            value = FoldState.Flat
        }
    }
}
