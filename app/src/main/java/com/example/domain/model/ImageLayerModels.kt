package com.example.domain.model

import com.example.core.common.newId

enum class TextAlignMode(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class ImageFilterPreset(val label: String) {
    NONE("Original"),
    GRAYSCALE("Grayscale"),
    WARM("Warm"),
    COOL("Cool"),
    DRAMATIC("Dramatic"),
    VINTAGE("Vintage"),
    VIVID("Vivid"),
    NOIR("Noir"),
    DEEP_FRIED("Deep Fried"),
    RED_RAGE("Red Rage"),
    TEAL_ORANGE("Teal&Gold"),
    SEPIA_GOLD("Sepia"),
    INVERT("Invert")
}

enum class ShapeKind(val label: String) {
    RECTANGLE("Rect"),
    ROUNDED_RECT("Card"),
    CIRCLE("Circle"),
    STAR("Star"),
    BADGE("Burst"),
    ARROW_RIGHT("Arrow"),
    SPEECH_ROUND("Speech"),
    SPEECH_THOUGHT("Thought"),
    SPEECH_SHOUT("Shout")
}

enum class BackgroundStyle {
    SOLID,
    GRADIENT_LINEAR,
    GRADIENT_RADIAL,
    CHECKERBOARD
}

enum class CropMaskShape(val label: String) {
    NONE("Free"),
    SQUARE("1:1"),
    PORTRAIT_4_5("4:5"),
    LANDSCAPE_16_9("16:9"),
    CIRCLE("Circle"),
    ROUNDED("Rounded")
}

enum class BubbleTailDir(val label: String) {
    BOTTOM_LEFT("Left"),
    BOTTOM_CENTER("Center"),
    BOTTOM_RIGHT("Right"),
    TOP_LEFT("Top")
}

enum class GradientScrimMode(val label: String) {
    NONE("Off"),
    BOTTOM("Bottom"),
    TOP("Top"),
    BOTH("Top & Btm"),
    LEFT("Left"),
    RIGHT("Right")
}

enum class SafeAreaPreset(val label: String) {
    NONE("Off"),
    IG_REEL("IG Reel"),
    YOUTUBE("YT Thumb"),
    WHATSAPP("WA Status")
}

/** Image adjustment values applied non-destructively to the base photo and image overlays. */
data class ImageAdjustments(
    val brightness: Float = 0f,     // -1f..1f
    val contrast: Float = 1f,       // 0.3f..2.2f
    val saturation: Float = 1f,     // 0f..2.2f
    val warmth: Float = 0f,         // -1f..1f (cool..warm)
    val tint: Float = 0f,           // -1f..1f (green..magenta)
    val highlights: Float = 0f,     // -1f..1f
    val shadows: Float = 0f,        // -1f..1f
    val sharpen: Float = 0f,        // 0f..1f (clarity/sharpen)
    val fade: Float = 0f,           // 0f..1f (matte black lift)
    val vignette: Float = 0f,       // 0f..1f
    val grain: Float = 0f,          // 0f..1f
    val blurRadius: Float = 0f,     // 0f..25f
    val filterPreset: ImageFilterPreset = ImageFilterPreset.NONE,
    val filterStrength: Float = 1f, // 0f..1f
    val scrimMode: GradientScrimMode = GradientScrimMode.NONE,
    val scrimIntensity: Float = 0.65f, // 0.1f..1f
    val scrimColorHex: Long = 0xFF000000L,
    val cropLeft: Float = 0f,       // normalized 0..1
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val rotationQuarterTurns: Int = 0, // 0,1,2,3
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropMaskShape: CropMaskShape = CropMaskShape.NONE,
    val straightenAngleDeg: Float = 0f, // -45f..45f free-angle straighten
    val blurFillBackground: Boolean = false,
    val blurFillStrength: Float = 0.65f, // 0.15f..1f
    val duotoneEnabled: Boolean = false,
    val duotoneDarkHex: Long = 0xFF1A0933L,
    val duotoneLightHex: Long = 0xFFFFD43BL,
    val colorPopEnabled: Boolean = false,
    val colorPopHueDeg: Float = 0f,     // 0f..360f
    val colorPopToleranceDeg: Float = 32f, // 10f..90f
    val curvesMaster: String = "",
    val curvesRed: String = "",
    val curvesGreen: String = "",
    val curvesBlue: String = ""
)

/**
 * Editable layer hierarchy for the Image Meme Editor.
 * Positions (x, y) are normalized to canvas width/height (0.5f, 0.5f = center).
 */
sealed class MemeLayer {
    abstract val id: String
    abstract val name: String
    abstract val x: Float
    abstract val y: Float
    abstract val scale: Float
    abstract val rotationDeg: Float
    abstract val opacity: Float
    abstract val isVisible: Boolean
    abstract val isLocked: Boolean
    abstract val groupId: String?

    abstract fun withTransform(
        x: Float = this.x,
        y: Float = this.y,
        scale: Float = this.scale,
        rotationDeg: Float = this.rotationDeg,
        opacity: Float = this.opacity
    ): MemeLayer

    abstract fun withVisibility(visible: Boolean): MemeLayer
    abstract fun withLock(locked: Boolean): MemeLayer
    abstract fun withName(name: String): MemeLayer
    abstract fun withGroup(groupId: String?): MemeLayer
    abstract fun duplicateWithNewId(): MemeLayer
}

data class TextLayer(
    override val id: String = newId("txt"),
    override val name: String = "Text",
    val text: String = "TOP TEXT",
    override val x: Float = 0.5f,
    override val y: Float = 0.14f,
    override val scale: Float = 1f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val isVisible: Boolean = true,
    override val isLocked: Boolean = false,
    override val groupId: String? = null,
    val fontId: String = "anton",
    val fontSizePx: Float = 74f,
    val fontWeight: Int = 700,
    val isItalic: Boolean = false,
    val isAllCaps: Boolean = false,
    val textColorHex: Long = 0xFFFFFFFF,
    val highlightColorHex: Long = 0xFFFFE02AL,
    val gradientEnabled: Boolean = false,
    val gradientEndColorHex: Long = 0xFF00D2FF,
    val strokeColorHex: Long = 0xFF000000,
    val strokeWidthPx: Float = 8f,
    val shadowEnabled: Boolean = true,
    val shadowColorHex: Long = 0xAA000000,
    val shadowRadiusPx: Float = 8f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 4f,
    val backgroundColorHex: Long = 0x00000000,
    val backgroundCornerPx: Float = 18f,
    val backgroundPaddingPx: Float = 18f,
    val letterSpacingEm: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.12f,
    val alignment: TextAlignMode = TextAlignMode.CENTER,
    val maxWidthFraction: Float = 0.90f,
    // PixelLab-style typography & perspective upgrades
    val depth3dPx: Float = 0f,
    val depth3dColorHex: Long = 0xFF141828,
    val depth3dAngleDeg: Float = 53f, // default down-right (matching ~0.75x, 1.0y)
    val curveDeg: Float = 0f, // -180f..180f (0 = straight)
    val reflectionEnabled: Boolean = false,
    val reflectionOpacity: Float = 0.35f,
    val innerShadowEnabled: Boolean = false,
    val innerShadowColorHex: Long = 0xBB000000,
    val innerShadowRadiusPx: Float = 5f,
    val textureImagePath: String? = null,
    val skewX: Float = 0f, // -0.6f..0.6f
    val skewY: Float = 0f, // -0.4f..0.4f
    val isUnderline: Boolean = false,
    val isHollow: Boolean = false,
    val isVertical: Boolean = false
) : MemeLayer() {
    override fun withTransform(
        x: Float, y: Float, scale: Float, rotationDeg: Float, opacity: Float
    ): MemeLayer = copy(
        x = x.coerceIn(-0.2f, 1.2f),
        y = y.coerceIn(-0.2f, 1.2f),
        scale = scale.coerceIn(0.2f, 5f),
        rotationDeg = rotationDeg,
        opacity = opacity.coerceIn(0f, 1f)
    )

    override fun withVisibility(visible: Boolean): MemeLayer = copy(isVisible = visible)
    override fun withLock(locked: Boolean): MemeLayer = copy(isLocked = locked)
    override fun withName(name: String): MemeLayer = copy(name = name)
    override fun withGroup(groupId: String?): MemeLayer = copy(groupId = groupId)
    override fun duplicateWithNewId(): MemeLayer = copy(
        id = newId("txt"),
        name = "$name Copy",
        groupId = null,
        x = (x + 0.04f).coerceAtMost(0.95f),
        y = (y + 0.04f).coerceAtMost(0.95f)
    )
}

data class StickerLayer(
    override val id: String = newId("stk"),
    override val name: String = "Sticker",
    val stickerId: String,
    override val x: Float = 0.5f,
    override val y: Float = 0.5f,
    override val scale: Float = 1f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val isVisible: Boolean = true,
    override val isLocked: Boolean = false,
    override val groupId: String? = null,
    val baseSizeFraction: Float = 0.22f
) : MemeLayer() {
    override fun withTransform(
        x: Float, y: Float, scale: Float, rotationDeg: Float, opacity: Float
    ): MemeLayer = copy(
        x = x.coerceIn(-0.2f, 1.2f),
        y = y.coerceIn(-0.2f, 1.2f),
        scale = scale.coerceIn(0.2f, 5f),
        rotationDeg = rotationDeg,
        opacity = opacity.coerceIn(0f, 1f)
    )

    override fun withVisibility(visible: Boolean): MemeLayer = copy(isVisible = visible)
    override fun withLock(locked: Boolean): MemeLayer = copy(isLocked = locked)
    override fun withName(name: String): MemeLayer = copy(name = name)
    override fun withGroup(groupId: String?): MemeLayer = copy(groupId = groupId)
    override fun duplicateWithNewId(): MemeLayer = copy(
        id = newId("stk"),
        name = "$name Copy",
        groupId = null,
        x = (x + 0.05f).coerceAtMost(0.95f),
        y = (y + 0.05f).coerceAtMost(0.95f)
    )
}

data class ShapeLayer(
    override val id: String = newId("shp"),
    override val name: String = "Shape",
    val kind: ShapeKind = ShapeKind.SPEECH_ROUND,
    override val x: Float = 0.5f,
    override val y: Float = 0.5f,
    override val scale: Float = 1f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val isVisible: Boolean = true,
    override val isLocked: Boolean = false,
    override val groupId: String? = null,
    val widthFraction: Float = 0.36f,
    val heightFraction: Float = 0.18f,
    val fillColorHex: Long = 0xFFFFFFFF,
    val strokeColorHex: Long = 0xFF111520,
    val strokeWidthPx: Float = 6f,
    val labelText: String = "",
    val tailDir: BubbleTailDir = BubbleTailDir.BOTTOM_LEFT,
    val labelColorHex: Long = 0x00000000L, // 0 = auto-contrast / match stroke
    val labelFontId: String = "noto_sans_telugu"
) : MemeLayer() {
    override fun withTransform(
        x: Float, y: Float, scale: Float, rotationDeg: Float, opacity: Float
    ): MemeLayer = copy(
        x = x.coerceIn(-0.2f, 1.2f),
        y = y.coerceIn(-0.2f, 1.2f),
        scale = scale.coerceIn(0.2f, 5f),
        rotationDeg = rotationDeg,
        opacity = opacity.coerceIn(0f, 1f)
    )

    override fun withVisibility(visible: Boolean): MemeLayer = copy(isVisible = visible)
    override fun withLock(locked: Boolean): MemeLayer = copy(isLocked = locked)
    override fun withName(name: String): MemeLayer = copy(name = name)
    override fun withGroup(groupId: String?): MemeLayer = copy(groupId = groupId)
    override fun duplicateWithNewId(): MemeLayer = copy(
        id = newId("shp"),
        name = "$name Copy",
        groupId = null,
        x = (x + 0.05f).coerceAtMost(0.95f),
        y = (y + 0.05f).coerceAtMost(0.95f)
    )
}

enum class BlendModeOption(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    SOFT_LIGHT("Soft Light")
}

enum class OverlayMaskShape(val label: String) {
    ROUNDED_RECT("Rect"),
    CIRCLE("Circle"),
    OVAL("Oval"),
    HEART("Heart"),
    STAR("Star"),
    DIAMOND("Diamond"),
    HEXAGON("Hex")
}

data class ImageOverlayLayer(
    override val id: String = newId("img"),
    override val name: String = "Image Overlay",
    val imageUriOrPath: String,
    override val x: Float = 0.5f,
    override val y: Float = 0.5f,
    override val scale: Float = 1f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val isVisible: Boolean = true,
    override val isLocked: Boolean = false,
    override val groupId: String? = null,
    val widthFraction: Float = 0.38f,
    val cornerRadiusPx: Float = 16f,
    val borderColorHex: Long = 0x00000000,
    val borderWidthPx: Float = 0f,
    val outlineWidthPx: Float = 0f,
    val outlineColorHex: Long = 0xFFFFFFFFL,
    val maskShape: OverlayMaskShape = OverlayMaskShape.ROUNDED_RECT,
    val shadowEnabled: Boolean = false,
    val shadowColorHex: Long = 0xAA000000L,
    val shadowRadiusPx: Float = 14f,
    val shadowOffsetY: Float = 6f,
    val blendMode: BlendModeOption = BlendModeOption.NORMAL,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val blurRadius: Float = 0f,
    val filterPreset: ImageFilterPreset = ImageFilterPreset.NONE,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val maskFeatherPx: Float = 0f,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val eraseStrokes: List<DrawingStroke> = emptyList()
) : MemeLayer() {
    override fun withTransform(
        x: Float, y: Float, scale: Float, rotationDeg: Float, opacity: Float
    ): MemeLayer = copy(
        x = x.coerceIn(-0.2f, 1.2f),
        y = y.coerceIn(-0.2f, 1.2f),
        scale = scale.coerceIn(0.2f, 5f),
        rotationDeg = rotationDeg,
        opacity = opacity.coerceIn(0f, 1f)
    )

    override fun withVisibility(visible: Boolean): MemeLayer = copy(isVisible = visible)
    override fun withLock(locked: Boolean): MemeLayer = copy(isLocked = locked)
    override fun withName(name: String): MemeLayer = copy(name = name)
    override fun withGroup(groupId: String?): MemeLayer = copy(groupId = groupId)
    override fun duplicateWithNewId(): MemeLayer = copy(
        id = newId("img"),
        name = "$name Copy",
        groupId = null,
        x = (x + 0.05f).coerceAtMost(0.95f),
        y = (y + 0.05f).coerceAtMost(0.95f)
    )
}

enum class BrushStyle(val label: String) {
    PEN("Pen"),
    NEON_GLOW("Neon"),
    HIGHLIGHTER("Highlighter"),
    LINE("Line"),
    ARROW("Arrow"),
    CIRCLE("Circle"),
    RECTANGLE("Box"),
    ERASER("Eraser"),
    CENSOR_MOSAIC("Mosaic"),
    CENSOR_BLUR("Blur"),
    CENSOR_REDACT("Redact"),
    SPOT_HEAL("Heal")
}

data class StrokePoint(val x: Float, val y: Float)

data class DrawingStroke(
    val style: BrushStyle = BrushStyle.PEN,
    val colorHex: Long = 0xFFFFD43BL,
    val widthFraction: Float = 0.016f,
    val points: List<StrokePoint> = emptyList(),
    val opacity: Float = 1f
)

data class DrawingLayer(
    override val id: String = newId("drw"),
    override val name: String = "Ink & Censor",
    val strokes: List<DrawingStroke> = emptyList(),
    override val x: Float = 0.5f,
    override val y: Float = 0.5f,
    override val scale: Float = 1f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val isVisible: Boolean = true,
    override val isLocked: Boolean = false,
    override val groupId: String? = null
) : MemeLayer() {
    override fun withTransform(
        x: Float, y: Float, scale: Float, rotationDeg: Float, opacity: Float
    ): MemeLayer = copy(
        x = x.coerceIn(-0.2f, 1.2f),
        y = y.coerceIn(-0.2f, 1.2f),
        scale = scale.coerceIn(0.2f, 5f),
        rotationDeg = rotationDeg,
        opacity = opacity.coerceIn(0f, 1f)
    )

    override fun withVisibility(visible: Boolean): MemeLayer = copy(isVisible = visible)
    override fun withLock(locked: Boolean): MemeLayer = copy(isLocked = locked)
    override fun withName(name: String): MemeLayer = copy(name = name)
    override fun withGroup(groupId: String?): MemeLayer = copy(groupId = groupId)
    override fun duplicateWithNewId(): MemeLayer = copy(
        id = newId("drw"),
        name = "$name Copy",
        groupId = null
    )
}

/**
 * Normalized rectangular photo slot inside a multi-panel or story template.
 * Users can tap a slot to fill, replace, zoom, pan, swap, or clear photos without disturbing captions.
 */
data class TemplatePhotoSlot(
    val id: String = newId("slot"),
    val label: String = "Photo",
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val placeholderColorHex: Long = 0xFF283448L,
    val imagePath: String? = null,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f
)

/**
 * Complete versioned document for the Image Meme Editor.
 */
data class ImageProjectDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val projectId: String = newId("imgproj"),
    val title: String = "Untitled Meme",
    val canvasPresetId: String = "ig_square",
    val canvasWidthPx: Int = 1080,
    val canvasHeightPx: Int = 1080,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.GRADIENT_LINEAR,
    val backgroundColorHex: Long = 0xFF131826,
    val backgroundEndColorHex: Long = 0xFF281F4A,
    val baseImagePath: String? = null,
    val baseDrawableName: String? = null,
    val basePanelSplitColors: List<Long> = emptyList(),
    val photoSlots: List<TemplatePhotoSlot> = emptyList(),
    val baseAdjustments: ImageAdjustments = ImageAdjustments(),
    val frameWidthPx: Float = 0f,
    val frameColorHex: Long = 0xFFFFFFFFL,
    val headerBarHeightFraction: Float = 0f,
    val headerBarColorHex: Long = 0xFFFFFFFFL,
    val layers: List<MemeLayer> = emptyList(),
    val showSafeArea: Boolean = false,
    val safeAreaPreset: SafeAreaPreset = SafeAreaPreset.NONE,
    val panelGapPx: Float = 0f,
    val panelCornerRadiusPx: Float = 0f
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
