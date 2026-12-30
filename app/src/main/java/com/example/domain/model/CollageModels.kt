package com.example.domain.model

import com.example.core.common.newId

/** Normalized [0..1] rectangle defining one photo slot inside a collage grid. */
data class CollageSlotRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class CollageLayout(
    val id: String,
    val label: String,
    val photoCount: Int,
    val slots: List<CollageSlotRect>
)

/** Decorative frame styles supported in both Grid and Freestyle Scrapbook collages. */
enum class CollageFrameStyle(val label: String) {
    CLASSIC("Classic"),
    SHADOW_CARD("Shadow"),
    POLAROID("Polaroid"),
    FILM("Film Strip"),
    COMIC("Comic")
}

/** One editable photo cell inside a CollageProjectDocument. */
data class CollageCell(
    val id: String = newId("ccell"),
    val imagePath: String? = null,
    val panX: Float = 0f,       // normalized fraction -1..1
    val panY: Float = 0f,       // normalized fraction -1..1
    val zoom: Float = 1f,       // 1f..4f
    val brightness: Float = 0f, // -0.6f..0.6f
    val filterPreset: ImageFilterPreset = ImageFilterPreset.NONE,
    val freeX: Float = 0.5f,          // normalized 0..1 center in Freestyle Scrapbook mode
    val freeY: Float = 0.5f,          // normalized 0..1 center in Freestyle Scrapbook mode
    val freeScale: Float = 0.44f,     // width fraction of canvas in Freestyle Scrapbook mode
    val freeRotationDeg: Float = 0f,  // degrees -180..180 in Freestyle Scrapbook mode
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val borderWidthPx: Float = 0f,    // per-cell border width 0..24px
    val borderColorHex: Long = 0xFFFFFFFFL,
    val cropLeft: Float = 0f,         // normalized 0..1 freehand crop rect
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f
)

/** Editable text caption overlay rendered on top of a collage grid. */
data class CollageCaption(
    val id: String = newId("ccap"),
    val text: String = "COLLAGE CAPTION",
    val x: Float = 0.5f,          // normalized 0..1
    val y: Float = 0.88f,         // normalized 0..1
    val fontId: String = "anton",
    val fontSizeSp: Float = 44f,
    val textColorHex: Long = 0xFFFFFFFFL,
    val strokeColorHex: Long = 0xFF000000L,
    val bgColorHex: Long = 0x00000000L,
    val scale: Float = 1f
)

data class CollageProjectDocument(
    val schemaVersion: Int = 1,
    val projectId: String = newId("colproj"),
    val title: String = "Brahmi Collage",
    val canvasPresetId: String = "ig_square",
    val canvasWidthPx: Int = 1080,
    val canvasHeightPx: Int = 1080,
    val layoutId: String = "c2_lr",
    val isFreestyle: Boolean = false,
    val frameStyle: CollageFrameStyle = CollageFrameStyle.CLASSIC,
    val cells: List<CollageCell> = List(2) { CollageCell() },
    val borderWidthPx: Float = 16f,
    val spacingPx: Float = 12f,
    val cornerRadiusPx: Float = 20f,
    val backgroundColorHex: Long = 0xFF0E1320,
    val backgroundEndColorHex: Long = 0xFF281F4A,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.SOLID,
    val backgroundImagePath: String? = null,
    val captions: List<CollageCaption> = emptyList()
)

/** Rich built-in geometric layout catalog supporting 2, 3, 4, 5, 6, 7, 8, and 9 photos. */
object CollageLayoutCatalog {

    val allLayouts: List<CollageLayout> = listOf(
        // 2 photos
        CollageLayout("c2_lr", "2 Split H", 2, listOf(
            CollageSlotRect(0f, 0f, 0.5f, 1f),
            CollageSlotRect(0.5f, 0f, 1f, 1f)
        )),
        CollageLayout("c2_tb", "2 Split V", 2, listOf(
            CollageSlotRect(0f, 0f, 1f, 0.5f),
            CollageSlotRect(0f, 0.5f, 1f, 1f)
        )),
        CollageLayout("c2_hero_l", "2 Focus L", 2, listOf(
            CollageSlotRect(0f, 0f, 0.65f, 1f),
            CollageSlotRect(0.65f, 0f, 1f, 1f)
        )),

        // 3 photos
        CollageLayout("c3_l_2r", "3 Hero L", 3, listOf(
            CollageSlotRect(0f, 0f, 0.55f, 1f),
            CollageSlotRect(0.55f, 0f, 1f, 0.5f),
            CollageSlotRect(0.55f, 0.5f, 1f, 1f)
        )),
        CollageLayout("c3_t_2b", "3 Hero Top", 3, listOf(
            CollageSlotRect(0f, 0f, 1f, 0.55f),
            CollageSlotRect(0f, 0.55f, 0.5f, 1f),
            CollageSlotRect(0.5f, 0.55f, 1f, 1f)
        )),
        CollageLayout("c3_cols", "3 Columns", 3, grid(3, 1)),
        CollageLayout("c3_rows", "3 Rows", 3, grid(1, 3)),

        // 4 photos
        CollageLayout("c4_grid", "4 Grid", 4, grid(2, 2)),
        CollageLayout("c4_t_3b", "4 Top + 3", 4, listOf(
            CollageSlotRect(0f, 0f, 1f, 0.55f),
            CollageSlotRect(0f, 0.55f, 0.333f, 1f),
            CollageSlotRect(0.333f, 0.55f, 0.666f, 1f),
            CollageSlotRect(0.666f, 0.55f, 1f, 1f)
        )),
        CollageLayout("c4_l_3r", "4 Left + 3", 4, listOf(
            CollageSlotRect(0f, 0f, 0.6f, 1f),
            CollageSlotRect(0.6f, 0f, 1f, 0.333f),
            CollageSlotRect(0.6f, 0.333f, 1f, 0.666f),
            CollageSlotRect(0.6f, 0.666f, 1f, 1f)
        )),

        // 5 photos
        CollageLayout("c5_2t_3b", "5 (2 + 3)", 5, listOf(
            CollageSlotRect(0f, 0f, 0.5f, 0.5f),
            CollageSlotRect(0.5f, 0f, 1f, 0.5f),
            CollageSlotRect(0f, 0.5f, 0.333f, 1f),
            CollageSlotRect(0.333f, 0.5f, 0.666f, 1f),
            CollageSlotRect(0.666f, 0.5f, 1f, 1f)
        )),
        CollageLayout("c5_1t_4b", "5 Hero + 4", 5, listOf(
            CollageSlotRect(0f, 0f, 1f, 0.5f),
            CollageSlotRect(0f, 0.5f, 0.5f, 0.75f),
            CollageSlotRect(0.5f, 0.5f, 1f, 0.75f),
            CollageSlotRect(0f, 0.75f, 0.5f, 1f),
            CollageSlotRect(0.5f, 0.75f, 1f, 1f)
        )),

        // 6 photos
        CollageLayout("c6_3x2", "6 Grid 3×2", 6, grid(3, 2)),
        CollageLayout("c6_2x3", "6 Grid 2×3", 6, grid(2, 3)),
        CollageLayout("c6_feat", "6 Feature", 6, listOf(
            CollageSlotRect(0f, 0f, 0.666f, 0.666f),
            CollageSlotRect(0.666f, 0f, 1f, 0.333f),
            CollageSlotRect(0.666f, 0.333f, 1f, 0.666f),
            CollageSlotRect(0f, 0.666f, 0.333f, 1f),
            CollageSlotRect(0.333f, 0.666f, 0.666f, 1f),
            CollageSlotRect(0.666f, 0.666f, 1f, 1f)
        )),

        // 7 photos
        CollageLayout("c7_3t_4b", "7 (3 + 4)", 7, listOf(
            CollageSlotRect(0f, 0f, 0.333f, 0.5f),
            CollageSlotRect(0.333f, 0f, 0.666f, 0.5f),
            CollageSlotRect(0.666f, 0f, 1f, 0.5f),
            CollageSlotRect(0f, 0.5f, 0.25f, 1f),
            CollageSlotRect(0.25f, 0.5f, 0.5f, 1f),
            CollageSlotRect(0.5f, 0.5f, 0.75f, 1f),
            CollageSlotRect(0.75f, 0.5f, 1f, 1f)
        )),

        // 8 photos
        CollageLayout("c8_4x2", "8 Grid 4×2", 8, grid(4, 2)),
        CollageLayout("c8_2x4", "8 Grid 2×4", 8, grid(2, 4)),

        // 9 photos
        CollageLayout("c9_3x3", "9 Grid 3×3", 9, grid(3, 3))
    )

    fun layoutsForCount(count: Int): List<CollageLayout> {
        val clamped = count.coerceIn(2, 9)
        return allLayouts.filter { it.photoCount == clamped }
            .ifEmpty { listOf(byId("c9_3x3")) }
    }

    fun byId(id: String): CollageLayout =
        allLayouts.firstOrNull { it.id == id } ?: allLayouts.first()

    private fun grid(cols: Int, rows: Int): List<CollageSlotRect> {
        val list = mutableListOf<CollageSlotRect>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                list.add(
                    CollageSlotRect(
                        left = c.toFloat() / cols,
                        top = r.toFloat() / rows,
                        right = (c + 1).toFloat() / cols,
                        bottom = (r + 1).toFloat() / rows
                    )
                )
            }
        }
        return list
    }
}
