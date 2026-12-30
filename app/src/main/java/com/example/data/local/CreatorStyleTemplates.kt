package com.example.data.local

import com.example.core.common.CanvasPresets
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.GradientScrimMode
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.MemeLayer
import com.example.domain.model.MemeTemplate
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TemplateCategory
import com.example.domain.model.TemplatePhotoSlot
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer

/**
 * Seven signature, copyright-safe, fully editable meme layout templates inspired by classic
 * South Indian / Telugu creator page formats:
 * wide dialogue frames, white story headers, 2×2 progression grids, post-notice reaction cards,
 * 2-panel Telugu dialogues & interview quotes, and top-bar stacked gang-walk memes.
 *
 * All captions, backgrounds, and @YourHandle badges are editable placeholders — zero copyrighted
 * stills, third-party watermarks, personal branding, or profanity are bundled.
 */
object CreatorStyleTemplates {

    private const val GLOW_YELLOW = 0xFFFFE02AL
    private const val PURE_WHITE = 0xFFFFFFFFL
    private const val PURE_BLACK = 0xFF000000L
    private const val BADGE_DARK = 0xE60B0E17L
    private const val BADGE_ACCENT_RED = 0xFFCC2020L

    private fun glowText(
        name: String,
        text: String,
        x: Float,
        y: Float,
        fontSizePx: Float,
        colorHex: Long = PURE_WHITE,
        fontId: String = "plus_jakarta_sans",
        strokeWidthPx: Float = 3f,
        shadowRadiusPx: Float = 24f,
        alignment: TextAlignMode = TextAlignMode.CENTER,
        maxWidthFraction: Float = 0.90f,
        isAllCaps: Boolean = false,
        lineHeightMultiplier: Float = 1.12f
    ): TextLayer = TextLayer(
        name = name,
        text = text,
        x = x,
        y = y,
        fontId = fontId,
        fontSizePx = fontSizePx,
        fontWeight = 700,
        isAllCaps = isAllCaps,
        textColorHex = colorHex,
        strokeColorHex = PURE_BLACK,
        strokeWidthPx = strokeWidthPx,
        shadowEnabled = true,
        shadowColorHex = PURE_BLACK,
        shadowRadiusPx = shadowRadiusPx,
        shadowOffsetX = 0f,
        shadowOffsetY = 0f,
        alignment = alignment,
        maxWidthFraction = maxWidthFraction,
        lineHeightMultiplier = lineHeightMultiplier,
        letterSpacingEm = 0.01f
    )

    private fun flatHeaderText(
        name: String,
        text: String,
        x: Float,
        y: Float,
        fontSizePx: Float,
        colorHex: Long = 0xFF262626L,
        fontId: String = "plus_jakarta_sans",
        fontWeight: Int = 700,
        alignment: TextAlignMode = TextAlignMode.CENTER,
        maxWidthFraction: Float = 0.92f,
        lineHeightMultiplier: Float = 1.18f
    ): TextLayer = TextLayer(
        name = name,
        text = text,
        x = x,
        y = y,
        fontId = fontId,
        fontSizePx = fontSizePx,
        fontWeight = fontWeight,
        textColorHex = colorHex,
        strokeWidthPx = 0f,
        shadowEnabled = false,
        alignment = alignment,
        maxWidthFraction = maxWidthFraction,
        lineHeightMultiplier = lineHeightMultiplier,
        letterSpacingEm = 0.0f
    )

    private fun handlePill(
        x: Float,
        y: Float,
        rotationDeg: Float = 0f,
        fontSizePx: Float = 24f
    ): TextLayer = TextLayer(
        name = "Creator Handle",
        text = "@YourHandle",
        x = x,
        y = y,
        rotationDeg = rotationDeg,
        fontId = "plus_jakarta_sans",
        fontSizePx = fontSizePx,
        fontWeight = 700,
        textColorHex = PURE_WHITE,
        strokeWidthPx = 0f,
        shadowEnabled = false,
        backgroundColorHex = BADGE_DARK,
        backgroundCornerPx = 10f,
        backgroundPaddingPx = 12f,
        alignment = TextAlignMode.CENTER,
        maxWidthFraction = 0.45f,
        letterSpacingEm = 0.04f
    )

    private fun angledBadgeLayers(x: Float, y: Float, heightFraction: Float = 0.050f): List<MemeLayer> = listOf(
        ShapeLayer(
            name = "Handle Accent",
            kind = ShapeKind.ROUNDED_RECT,
            x = x,
            y = y,
            rotationDeg = -9f,
            widthFraction = 0.22f,
            heightFraction = heightFraction,
            fillColorHex = BADGE_ACCENT_RED,
            strokeWidthPx = 0f
        ),
        handlePill(x = x, y = y, rotationDeg = -8f, fontSizePx = 22f)
    )

    val templates: List<MemeTemplate> = listOf(
        // 1. Wide Cinema Reaction (16:9 landscape)
        MemeTemplate(
            id = "tpl_cs_style_wide_dialogue",
            title = "Wide Cinema Dialogue",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "wide", "cinema", "dialogue", "tag", "glow"),
            languageHint = "EN",
            canvasPresetId = "yt_thumb",
            primaryBgHex = 0xFF3E2D24L,
            secondaryBgHex = 0xFF1A1412L,
            accentHex = GLOW_YELLOW,
            buildDocument = {
                val preset = CanvasPresets.byId("yt_thumb")
                ImageProjectDocument(
                    title = "Wide Cinema Dialogue",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.GRADIENT_LINEAR,
                    backgroundColorHex = 0xFF4A372CL,
                    backgroundEndColorHex = 0xFF1B1513L,
                    photoSlots = listOf(
                        TemplatePhotoSlot(
                            id = "main",
                            label = "Cinema Frame",
                            left = 0f,
                            top = 0f,
                            right = 1f,
                            bottom = 1f,
                            placeholderColorHex = 0xFF3E2D24L
                        )
                    ),
                    baseAdjustments = ImageAdjustments(
                        vignette = 0.36f,
                        scrimMode = GradientScrimMode.BOTTOM,
                        scrimIntensity = 0.55f
                    ),
                    layers = listOf(
                        glowText(
                            name = "Role Tag",
                            text = "*Character",
                            x = 0.50f,
                            y = 0.11f,
                            fontSizePx = 56f,
                            colorHex = GLOW_YELLOW,
                            shadowRadiusPx = 22f
                        ),
                        handlePill(x = 0.80f, y = 0.50f, fontSizePx = 24f),
                        glowText(
                            name = "Bottom Punchline",
                            text = "When *it goes wrong, how is*\n*that my fault bro...*",
                            x = 0.50f,
                            y = 0.84f,
                            fontSizePx = 56f,
                            colorHex = PURE_WHITE
                        )
                    )
                )
            }
        ),

        // 2. White Header Story + Reaction (1:1)
        MemeTemplate(
            id = "tpl_cs_style_white_header",
            title = "Header Story Reaction",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "header", "story", "dialogue", "reaction", "white-bar"),
            languageHint = "EN",
            canvasPresetId = "ig_square",
            primaryBgHex = 0xFFFFFFFFL,
            secondaryBgHex = 0xFF2B221EL,
            accentHex = GLOW_YELLOW,
            buildDocument = {
                val preset = CanvasPresets.byId("ig_square")
                val layers = mutableListOf<MemeLayer>(
                    flatHeaderText(
                        name = "Story Title",
                        text = "Me After Making Plans",
                        x = 0.50f,
                        y = 0.068f,
                        fontSizePx = 50f,
                        colorHex = 0xFF242424L
                    ),
                    flatHeaderText(
                        name = "Setup Line 1",
                        text = "Me on call: Bro where are you?",
                        x = 0.50f,
                        y = 0.165f,
                        fontSizePx = 38f,
                        colorHex = 0xFF2E2E2EL,
                        alignment = TextAlignMode.LEFT,
                        maxWidthFraction = 0.90f
                    ),
                    flatHeaderText(
                        name = "Setup Line 2",
                        text = "Friends right now:",
                        x = 0.50f,
                        y = 0.252f,
                        fontSizePx = 38f,
                        colorHex = 0xFF2E2E2EL,
                        alignment = TextAlignMode.LEFT,
                        maxWidthFraction = 0.90f
                    )
                )
                layers.addAll(angledBadgeLayers(x = 0.83f, y = 0.31f, heightFraction = 0.052f))
                layers.add(
                    glowText(
                        name = "Bottom Punchline",
                        text = "Leave all that, tell me\nwhere the party is..",
                        x = 0.50f,
                        y = 0.875f,
                        fontSizePx = 54f,
                        colorHex = PURE_WHITE
                    )
                )
                ImageProjectDocument(
                    title = "Header Story Reaction",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.GRADIENT_LINEAR,
                    backgroundColorHex = 0xFF4D3E36L,
                    backgroundEndColorHex = 0xFF1F1815L,
                    headerBarHeightFraction = 0.31f,
                    headerBarColorHex = PURE_WHITE,
                    photoSlots = listOf(
                        TemplatePhotoSlot(
                            id = "main",
                            label = "Reaction Photo",
                            left = 0f,
                            top = 0.31f,
                            right = 1f,
                            bottom = 1f,
                            placeholderColorHex = 0xFF4D3E36L
                        )
                    ),
                    baseAdjustments = ImageAdjustments(
                        vignette = 0.30f,
                        scrimMode = GradientScrimMode.BOTTOM,
                        scrimIntensity = 0.48f
                    ),
                    layers = layers
                )
            }
        ),

        // 3. 2×2 Progression Grid (1:1)
        MemeTemplate(
            id = "tpl_cs_style_grid_2x2",
            title = "2×2 Progression Grid",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "grid", "4-panel", "progression", "reaction", "glow"),
            languageHint = "EN",
            canvasPresetId = "ig_square",
            primaryBgHex = 0xFF334155L,
            secondaryBgHex = 0xFF1E293BL,
            accentHex = GLOW_YELLOW,
            buildDocument = {
                val preset = CanvasPresets.byId("ig_square")
                ImageProjectDocument(
                    title = "2×2 Progression Grid",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.SOLID,
                    backgroundColorHex = 0xFF1E293BL,
                    photoSlots = listOf(
                        TemplatePhotoSlot(id = "tl", label = "Top Left", left = 0f, top = 0f, right = 0.50f, bottom = 0.50f, placeholderColorHex = 0xFF334155L),
                        TemplatePhotoSlot(id = "tr", label = "Top Right", left = 0.50f, top = 0f, right = 1f, bottom = 0.50f, placeholderColorHex = 0xFF3F4E66L),
                        TemplatePhotoSlot(id = "bl", label = "Bottom Left", left = 0f, top = 0.50f, right = 0.50f, bottom = 1f, placeholderColorHex = 0xFF2D394BL),
                        TemplatePhotoSlot(id = "br", label = "Bottom Right", left = 0.50f, top = 0.50f, right = 1f, bottom = 1f, placeholderColorHex = 0xFF253040L)
                    ),
                    layers = listOf(
                        glowText(
                            name = "Top Label",
                            text = "*Everyone",
                            x = 0.34f,
                            y = 0.068f,
                            fontSizePx = 42f,
                            colorHex = GLOW_YELLOW,
                            shadowRadiusPx = 20f
                        ),
                        glowText(
                            name = "Mid Caption",
                            text = "No matter *how tough* the task..",
                            x = 0.50f,
                            y = 0.455f,
                            fontSizePx = 50f,
                            colorHex = PURE_WHITE
                        ),
                        handlePill(x = 0.50f, y = 0.575f, fontSizePx = 24f),
                        glowText(
                            name = "Bottom Punchline",
                            text = "We say \"Easy Scene bro..\"",
                            x = 0.50f,
                            y = 0.90f,
                            fontSizePx = 52f,
                            colorHex = GLOW_YELLOW
                        )
                    )
                )
            }
        ),

        // 4. Dark Post / Notice Card + Reaction (4:5 portrait)
        MemeTemplate(
            id = "tpl_cs_style_notice_react",
            title = "Post Notice + Reaction",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "notice", "post", "screenshot", "news", "reaction"),
            languageHint = "EN",
            canvasPresetId = "ig_portrait",
            primaryBgHex = 0xFF1E1E20L,
            secondaryBgHex = 0xFF3A2922L,
            accentHex = GLOW_YELLOW,
            buildDocument = {
                val preset = CanvasPresets.byId("ig_portrait")
                val layers = mutableListOf<MemeLayer>(
                    flatHeaderText(
                        name = "Post Headline",
                        text = "Official Update:\nWeekend Plan Status",
                        x = 0.50f,
                        y = 0.105f,
                        fontSizePx = 50f,
                        colorHex = 0xFFEF4444L,
                        alignment = TextAlignMode.LEFT,
                        maxWidthFraction = 0.78f,
                        lineHeightMultiplier = 1.20f
                    ),
                    flatHeaderText(
                        name = "Post Subhead",
                        text = "Reason:",
                        x = 0.50f,
                        y = 0.225f,
                        fontSizePx = 30f,
                        colorHex = 0xFFF3F4F6L,
                        alignment = TextAlignMode.LEFT,
                        maxWidthFraction = 0.78f
                    ),
                    flatHeaderText(
                        name = "Post Body",
                        text = "Tap the card slot to drop a screenshot, or edit this text directly.\n\nHide sample text in Layers if you insert a screenshot post.",
                        x = 0.50f,
                        y = 0.39f,
                        fontSizePx = 32f,
                        fontId = "open_sans",
                        fontWeight = 400,
                        colorHex = 0xFFD1D5DBL,
                        alignment = TextAlignMode.LEFT,
                        maxWidthFraction = 0.78f,
                        lineHeightMultiplier = 1.32f
                    )
                )
                layers.addAll(angledBadgeLayers(x = 0.16f, y = 0.58f, heightFraction = 0.044f))
                layers.add(
                    glowText(
                        name = "Bottom Punchline",
                        text = "DON'T BE SO SERIOUS\nABOUT IT BRO..",
                        x = 0.50f,
                        y = 0.90f,
                        fontSizePx = 56f,
                        colorHex = GLOW_YELLOW,
                        isAllCaps = true,
                        shadowRadiusPx = 26f
                    )
                )
                ImageProjectDocument(
                    title = "Post Notice + Reaction",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.SOLID,
                    backgroundColorHex = 0xFFF3F4F6L,
                    photoSlots = listOf(
                        TemplatePhotoSlot(
                            id = "post",
                            label = "Post / Screenshot",
                            left = 0.06f,
                            top = 0.02f,
                            right = 0.94f,
                            bottom = 0.57f,
                            placeholderColorHex = 0xFF1E1E20L
                        ),
                        TemplatePhotoSlot(
                            id = "reaction",
                            label = "Reaction Photo",
                            left = 0f,
                            top = 0.58f,
                            right = 1f,
                            bottom = 1f,
                            placeholderColorHex = 0xFF3B2B23L
                        )
                    ),
                    layers = layers
                )
            }
        ),

        // 5. 2-Panel Telugu Dialogue (1:1)
        MemeTemplate(
            id = "tpl_cs_style_te_dialogue",
            title = "2-Panel Telugu Dialogue",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "telugu", "2-panel", "dialogue", "split", "glow"),
            languageHint = "TE",
            canvasPresetId = "ig_square",
            primaryBgHex = 0xFF283A52L,
            secondaryBgHex = 0xFF31222AL,
            accentHex = GLOW_YELLOW,
            panelColors = listOf(0xFF283A52L, 0xFF31222AL),
            buildDocument = {
                val preset = CanvasPresets.byId("ig_square")
                val layers = mutableListOf<MemeLayer>(
                    glowText(
                        name = "Top Telugu Dialogue",
                        text = "ఎక్కువ కాలం ప్లాన్ చేస్తే,\nఉత్సాహం తగ్గిపోతుంది..",
                        x = 0.50f,
                        y = 0.39f,
                        fontSizePx = 46f,
                        fontId = "noto_sans_telugu",
                        colorHex = GLOW_YELLOW,
                        lineHeightMultiplier = 1.24f
                    )
                )
                layers.addAll(angledBadgeLayers(x = 0.15f, y = 0.50f, heightFraction = 0.052f))
                layers.add(
                    glowText(
                        name = "Bottom Telugu Punch",
                        text = "మన గ్యాంగ్ కి ఆ *విషయం*,\nఇప్పుడే *అర్థమైంది..*",
                        x = 0.50f,
                        y = 0.87f,
                        fontSizePx = 46f,
                        fontId = "noto_sans_telugu",
                        colorHex = PURE_WHITE,
                        lineHeightMultiplier = 1.24f
                    )
                )
                ImageProjectDocument(
                    title = "2-Panel Telugu Dialogue",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.SOLID,
                    backgroundColorHex = 0xFF283A52L,
                    photoSlots = listOf(
                        TemplatePhotoSlot(id = "top", label = "Top Scene", left = 0f, top = 0f, right = 1f, bottom = 0.50f, placeholderColorHex = 0xFF283A52L),
                        TemplatePhotoSlot(id = "bottom", label = "Bottom Scene", left = 0f, top = 0.50f, right = 1f, bottom = 1f, placeholderColorHex = 0xFF31222AL)
                    ),
                    layers = layers
                )
            }
        ),

        // 6. 2-Panel Telugu Interview Quote (1:1)
        MemeTemplate(
            id = "tpl_cs_style_te_interview",
            title = "2-Panel Interview Quote",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "telugu", "interview", "quote", "2-panel", "glow"),
            languageHint = "TE",
            canvasPresetId = "ig_square",
            primaryBgHex = 0xFF3F2329L,
            secondaryBgHex = 0xFF26181EL,
            accentHex = GLOW_YELLOW,
            panelColors = listOf(0xFF3F2329L, 0xFF26181EL),
            buildDocument = {
                val preset = CanvasPresets.byId("ig_square")
                val layers = mutableListOf<MemeLayer>(
                    glowText(
                        name = "Top Quote",
                        text = "ఇలాంటి *మాస్ క్రియేటర్స్*\nమన దగ్గర తక్కువ మంది..",
                        x = 0.50f,
                        y = 0.39f,
                        fontSizePx = 46f,
                        fontId = "noto_sans_telugu",
                        colorHex = PURE_WHITE,
                        lineHeightMultiplier = 1.22f
                    )
                )
                layers.addAll(angledBadgeLayers(x = 0.15f, y = 0.50f, heightFraction = 0.052f))
                layers.add(
                    glowText(
                        name = "Bottom Quote",
                        text = "ముందు *ప్లాన్ వేసాం* కానీ\n*ఇంకా టైమ్* పట్టేలా ఉంది..\nమన బడ్జెట్ *సరిపోతే చాలు..*",
                        x = 0.50f,
                        y = 0.83f,
                        fontSizePx = 40f,
                        fontId = "noto_sans_telugu",
                        colorHex = PURE_WHITE,
                        maxWidthFraction = 0.92f,
                        lineHeightMultiplier = 1.26f
                    )
                )
                ImageProjectDocument(
                    title = "2-Panel Interview Quote",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.SOLID,
                    backgroundColorHex = 0xFF3F2329L,
                    photoSlots = listOf(
                        TemplatePhotoSlot(id = "top", label = "Top Quote Photo", left = 0f, top = 0f, right = 1f, bottom = 0.50f, placeholderColorHex = 0xFF3F2329L),
                        TemplatePhotoSlot(id = "bottom", label = "Bottom Quote Photo", left = 0f, top = 0.50f, right = 1f, bottom = 1f, placeholderColorHex = 0xFF26181EL)
                    ),
                    layers = layers
                )
            }
        ),

        // 7. Top Bar + 2-Panel Gang Walk (1:1)
        MemeTemplate(
            id = "tpl_cs_style_header_2panel",
            title = "Top Bar + 2-Panel Walk",
            category = TemplateCategory.CREATOR_STYLES,
            tags = listOf("creator-style", "header", "2-panel", "gang", "before-after", "glow"),
            languageHint = "EN",
            canvasPresetId = "ig_square",
            primaryBgHex = 0xFFFFFFFFL,
            secondaryBgHex = 0xFF2C4246L,
            accentHex = GLOW_YELLOW,
            buildDocument = {
                val preset = CanvasPresets.byId("ig_square")
                ImageProjectDocument(
                    title = "Top Bar + 2-Panel Walk",
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.SOLID,
                    backgroundColorHex = 0xFF233538L,
                    headerBarHeightFraction = 0.14f,
                    headerBarColorHex = PURE_WHITE,
                    photoSlots = listOf(
                        TemplatePhotoSlot(id = "top", label = "Top Scene", left = 0f, top = 0.14f, right = 1f, bottom = 0.57f, placeholderColorHex = 0xFF2E474CL),
                        TemplatePhotoSlot(id = "bottom", label = "Bottom Scene", left = 0f, top = 0.57f, right = 1f, bottom = 1f, placeholderColorHex = 0xFF223539L)
                    ),
                    layers = listOf(
                        glowText(
                            name = "Header Banner",
                            text = "ME AND MY GANG AFTER FINALLY\nCOMPLETING ONE SMALL TASK",
                            x = 0.50f,
                            y = 0.07f,
                            fontSizePx = 42f,
                            colorHex = PURE_WHITE,
                            isAllCaps = true,
                            strokeWidthPx = 5f,
                            shadowRadiusPx = 26f,
                            maxWidthFraction = 0.94f,
                            lineHeightMultiplier = 1.18f
                        ),
                        glowText(
                            name = "Mid Punchline",
                            text = "Come on bro *snacks are ready*\n*in the next* canteen..",
                            x = 0.50f,
                            y = 0.57f,
                            fontSizePx = 46f,
                            colorHex = PURE_WHITE,
                            lineHeightMultiplier = 1.15f
                        ),
                        handlePill(x = 0.72f, y = 0.84f, fontSizePx = 24f)
                    )
                )
            }
        )
    )
}
