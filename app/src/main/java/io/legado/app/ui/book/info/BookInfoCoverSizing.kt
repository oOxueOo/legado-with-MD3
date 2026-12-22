package io.legado.app.ui.book.info

internal const val BOOK_INFO_COVER_WIDTH_DP = 112f
internal const val BOOK_INFO_COVER_DEFAULT_ASPECT_RATIO = 5f / 7f
// 详情页顶部固定展示区高度：横版/竖版封面都在这个区域内 contain 居中，书名位置不随封面比例跳动。
internal const val BOOK_INFO_COVER_STAGE_HEIGHT_DP = 220f

// clamp 上下限由搜索列表的 80~140dp 按 72→112 宽度等比换算而来：
// 同一张封面在列表与详情页即使同时触底 clamp，两端宽高比仍一致，
// 共享元素转场飞行中不会出现比例形变。改搜索列表区间时同步改这里。
private const val REFERENCE_COVER_WIDTH_DP = 72f
private const val REFERENCE_MIN_COVER_HEIGHT_DP = 80f
private const val REFERENCE_MAX_COVER_HEIGHT_DP = 140f

internal fun bookInfoCoverHeightDp(aspectRatio: Float): Float {
    val safeAspectRatio =
        if (aspectRatio.isFinite() && aspectRatio > 0f) aspectRatio
        else BOOK_INFO_COVER_DEFAULT_ASPECT_RATIO
    val minHeight = REFERENCE_MIN_COVER_HEIGHT_DP * BOOK_INFO_COVER_WIDTH_DP / REFERENCE_COVER_WIDTH_DP
    val maxHeight = REFERENCE_MAX_COVER_HEIGHT_DP * BOOK_INFO_COVER_WIDTH_DP / REFERENCE_COVER_WIDTH_DP
    return (BOOK_INFO_COVER_WIDTH_DP / safeAspectRatio).coerceIn(minHeight, maxHeight)
}

/**
 * 详情页顶部动态封面尺寸：在 [maxWidthDp] × [maxHeightDp] 的固定展示区内按真实宽高比
 * 完整 contain，不裁切；返回 Pair(宽, 高)，单位 dp。
 */
internal fun bookInfoCoverDisplaySizeDp(
    aspectRatio: Float,
    maxWidthDp: Float,
    maxHeightDp: Float,
): Pair<Float, Float> {
    val safeAspectRatio =
        if (aspectRatio.isFinite() && aspectRatio > 0f) aspectRatio
        else BOOK_INFO_COVER_DEFAULT_ASPECT_RATIO
    val safeMaxWidth = maxWidthDp.coerceAtLeast(0f)
    val safeMaxHeight = maxHeightDp.coerceAtLeast(0f)
    val widthAtMaxHeight = safeMaxHeight * safeAspectRatio
    return if (widthAtMaxHeight <= safeMaxWidth) {
        widthAtMaxHeight to safeMaxHeight
    } else {
        safeMaxWidth to (safeMaxWidth / safeAspectRatio)
    }
}
