package io.github.carrombot

/** Pixel geometry for the recorded portrait board and the vertical right-lane input crop. */
internal object PullRulerGeometry {
    const val SCREEN_WIDTH = 1084
    const val SCREEN_HEIGHT = 2412
    const val BASE_ROW = 1549
    const val TOLERANCE = 4

    private const val LEVEL_ONE = 63
    private const val LEVEL_TWO = 103
    private const val LEVEL_THREE = 134
    private const val LEVEL_FOUR = 164

    val targets = listOf(LEVEL_ONE, LEVEL_TWO, LEVEL_THREE, LEVEL_FOUR)

    // The measurement includes both the base and tip rows.
    fun tipRow(length: Int): Int = BASE_ROW - length + 1

    fun targetRows(length: Int): IntRange = tipRow(length + TOLERANCE)..tipRow(length - TOLERANCE)

    fun supports(
        width: Int,
        height: Int,
        rotation: Int,
    ): Boolean = width == SCREEN_WIDTH && height == SCREEN_HEIGHT && rotation == 0
}
