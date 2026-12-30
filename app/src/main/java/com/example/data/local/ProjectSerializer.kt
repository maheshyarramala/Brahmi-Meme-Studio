package com.example.data.local

import com.example.domain.model.AudioClip
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.BlendModeOption
import com.example.domain.model.BrushStyle
import com.example.domain.model.BubbleTailDir
import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.CollageCaption
import com.example.domain.model.CollageCell
import com.example.domain.model.CollageFrameStyle
import com.example.domain.model.CollageProjectDocument
import com.example.domain.model.CropMaskShape
import com.example.domain.model.DrawingLayer
import com.example.domain.model.DrawingStroke
import com.example.domain.model.GradientScrimMode
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.ImageOverlayLayer
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.Keyframe
import com.example.domain.model.KeyframeEasing
import com.example.domain.model.MemeLayer
import com.example.domain.model.OverlayMaskShape
import com.example.domain.model.SafeAreaPreset
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StickerLayer
import com.example.domain.model.StrokePoint
import com.example.domain.model.TemplatePhotoSlot
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer
import com.example.domain.model.TextOverlayClip
import com.example.domain.model.TrackType
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VideoTrack
import com.example.domain.model.VoiceEffectPreset
import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON serializer/deserializer for ImageProjectDocument and VideoProjectDocument.
 * Uses Android's built-in org.json so there are zero runtime reflection issues or plugin conflicts.
 * Designed so older schema versions cleanly migrate forward with safe defaults.
 */
object ProjectSerializer {

    fun encodeImageProject(doc: ImageProjectDocument): String {
        val root = JSONObject()
        root.put("schemaVersion", doc.schemaVersion)
        root.put("projectId", doc.projectId)
        root.put("title", doc.title)
        root.put("canvasPresetId", doc.canvasPresetId)
        root.put("canvasWidthPx", doc.canvasWidthPx)
        root.put("canvasHeightPx", doc.canvasHeightPx)
        root.put("backgroundStyle", doc.backgroundStyle.name)
        root.put("backgroundColorHex", doc.backgroundColorHex)
        root.put("backgroundEndColorHex", doc.backgroundEndColorHex)
        root.put("baseImagePath", doc.baseImagePath ?: JSONObject.NULL)
        root.put("baseDrawableName", doc.baseDrawableName ?: JSONObject.NULL)
        root.put("basePanelSplitColors", JSONArray(doc.basePanelSplitColors))
        val slotsArr = JSONArray()
        doc.photoSlots.forEach { slot ->
            slotsArr.put(JSONObject().apply {
                put("id", slot.id)
                put("label", slot.label)
                put("left", slot.left.toDouble())
                put("top", slot.top.toDouble())
                put("right", slot.right.toDouble())
                put("bottom", slot.bottom.toDouble())
                put("placeholderColorHex", slot.placeholderColorHex)
                put("imagePath", slot.imagePath ?: JSONObject.NULL)
                put("zoom", slot.zoom.toDouble())
                put("panX", slot.panX.toDouble())
                put("panY", slot.panY.toDouble())
            })
        }
        root.put("photoSlots", slotsArr)
        root.put("frameWidthPx", doc.frameWidthPx.toDouble())
        root.put("frameColorHex", doc.frameColorHex)
        root.put("headerBarHeightFraction", doc.headerBarHeightFraction.toDouble())
        root.put("headerBarColorHex", doc.headerBarColorHex)
        root.put("showSafeArea", doc.showSafeArea)
        root.put("safeAreaPreset", doc.safeAreaPreset.name)
        root.put("panelGapPx", doc.panelGapPx.toDouble())
        root.put("panelCornerRadiusPx", doc.panelCornerRadiusPx.toDouble())

        val adj = JSONObject().apply {
            put("brightness", doc.baseAdjustments.brightness.toDouble())
            put("contrast", doc.baseAdjustments.contrast.toDouble())
            put("saturation", doc.baseAdjustments.saturation.toDouble())
            put("warmth", doc.baseAdjustments.warmth.toDouble())
            put("tint", doc.baseAdjustments.tint.toDouble())
            put("highlights", doc.baseAdjustments.highlights.toDouble())
            put("shadows", doc.baseAdjustments.shadows.toDouble())
            put("sharpen", doc.baseAdjustments.sharpen.toDouble())
            put("fade", doc.baseAdjustments.fade.toDouble())
            put("vignette", doc.baseAdjustments.vignette.toDouble())
            put("grain", doc.baseAdjustments.grain.toDouble())
            put("blurRadius", doc.baseAdjustments.blurRadius.toDouble())
            put("filterPreset", doc.baseAdjustments.filterPreset.name)
            put("filterStrength", doc.baseAdjustments.filterStrength.toDouble())
            put("scrimMode", doc.baseAdjustments.scrimMode.name)
            put("scrimIntensity", doc.baseAdjustments.scrimIntensity.toDouble())
            put("scrimColorHex", doc.baseAdjustments.scrimColorHex)
            put("cropLeft", doc.baseAdjustments.cropLeft.toDouble())
            put("cropTop", doc.baseAdjustments.cropTop.toDouble())
            put("cropRight", doc.baseAdjustments.cropRight.toDouble())
            put("cropBottom", doc.baseAdjustments.cropBottom.toDouble())
            put("rotationQuarterTurns", doc.baseAdjustments.rotationQuarterTurns)
            put("flipHorizontal", doc.baseAdjustments.flipHorizontal)
            put("flipVertical", doc.baseAdjustments.flipVertical)
            put("cropMaskShape", doc.baseAdjustments.cropMaskShape.name)
            put("straightenAngleDeg", doc.baseAdjustments.straightenAngleDeg.toDouble())
            put("blurFillBackground", doc.baseAdjustments.blurFillBackground)
            put("blurFillStrength", doc.baseAdjustments.blurFillStrength.toDouble())
            put("duotoneEnabled", doc.baseAdjustments.duotoneEnabled)
            put("duotoneDarkHex", doc.baseAdjustments.duotoneDarkHex)
            put("duotoneLightHex", doc.baseAdjustments.duotoneLightHex)
            put("colorPopEnabled", doc.baseAdjustments.colorPopEnabled)
            put("colorPopHueDeg", doc.baseAdjustments.colorPopHueDeg.toDouble())
            put("colorPopToleranceDeg", doc.baseAdjustments.colorPopToleranceDeg.toDouble())
            if (doc.baseAdjustments.curvesMaster.isNotBlank()) put("curvesMaster", doc.baseAdjustments.curvesMaster)
            if (doc.baseAdjustments.curvesRed.isNotBlank()) put("curvesRed", doc.baseAdjustments.curvesRed)
            if (doc.baseAdjustments.curvesGreen.isNotBlank()) put("curvesGreen", doc.baseAdjustments.curvesGreen)
            if (doc.baseAdjustments.curvesBlue.isNotBlank()) put("curvesBlue", doc.baseAdjustments.curvesBlue)
        }
        root.put("baseAdjustments", adj)

        val layersArr = JSONArray()
        doc.layers.forEach { layer ->
            val obj = JSONObject()
            obj.put("id", layer.id)
            obj.put("name", layer.name)
            obj.put("x", layer.x.toDouble())
            obj.put("y", layer.y.toDouble())
            obj.put("scale", layer.scale.toDouble())
            obj.put("rotationDeg", layer.rotationDeg.toDouble())
            obj.put("opacity", layer.opacity.toDouble())
            obj.put("isVisible", layer.isVisible)
            obj.put("isLocked", layer.isLocked)
            if (!layer.groupId.isNullOrBlank()) obj.put("groupId", layer.groupId)
            when (layer) {
                is TextLayer -> {
                    obj.put("layerType", "TEXT")
                    obj.put("text", layer.text)
                    obj.put("fontId", layer.fontId)
                    obj.put("fontSizePx", layer.fontSizePx.toDouble())
                    obj.put("fontWeight", layer.fontWeight)
                    obj.put("isItalic", layer.isItalic)
                    obj.put("isAllCaps", layer.isAllCaps)
                    obj.put("isUnderline", layer.isUnderline)
                    obj.put("isHollow", layer.isHollow)
                    obj.put("isVertical", layer.isVertical)
                    obj.put("textColorHex", layer.textColorHex)
                    obj.put("highlightColorHex", layer.highlightColorHex)
                    obj.put("gradientEnabled", layer.gradientEnabled)
                    obj.put("gradientEndColorHex", layer.gradientEndColorHex)
                    obj.put("strokeColorHex", layer.strokeColorHex)
                    obj.put("strokeWidthPx", layer.strokeWidthPx.toDouble())
                    obj.put("shadowEnabled", layer.shadowEnabled)
                    obj.put("shadowColorHex", layer.shadowColorHex)
                    obj.put("shadowRadiusPx", layer.shadowRadiusPx.toDouble())
                    obj.put("shadowOffsetX", layer.shadowOffsetX.toDouble())
                    obj.put("shadowOffsetY", layer.shadowOffsetY.toDouble())
                    obj.put("backgroundColorHex", layer.backgroundColorHex)
                    obj.put("backgroundCornerPx", layer.backgroundCornerPx.toDouble())
                    obj.put("backgroundPaddingPx", layer.backgroundPaddingPx.toDouble())
                    obj.put("letterSpacingEm", layer.letterSpacingEm.toDouble())
                    obj.put("lineHeightMultiplier", layer.lineHeightMultiplier.toDouble())
                    obj.put("alignment", layer.alignment.name)
                    obj.put("maxWidthFraction", layer.maxWidthFraction.toDouble())
                    obj.put("depth3dPx", layer.depth3dPx.toDouble())
                    obj.put("depth3dColorHex", layer.depth3dColorHex)
                    obj.put("depth3dAngleDeg", layer.depth3dAngleDeg.toDouble())
                    obj.put("curveDeg", layer.curveDeg.toDouble())
                    obj.put("reflectionEnabled", layer.reflectionEnabled)
                    obj.put("reflectionOpacity", layer.reflectionOpacity.toDouble())
                    obj.put("innerShadowEnabled", layer.innerShadowEnabled)
                    obj.put("innerShadowColorHex", layer.innerShadowColorHex)
                    obj.put("innerShadowRadiusPx", layer.innerShadowRadiusPx.toDouble())
                    obj.put("textureImagePath", layer.textureImagePath ?: JSONObject.NULL)
                    obj.put("skewX", layer.skewX.toDouble())
                    obj.put("skewY", layer.skewY.toDouble())
                }
                is StickerLayer -> {
                    obj.put("layerType", "STICKER")
                    obj.put("stickerId", layer.stickerId)
                    obj.put("baseSizeFraction", layer.baseSizeFraction.toDouble())
                }
                is ShapeLayer -> {
                    obj.put("layerType", "SHAPE")
                    obj.put("kind", layer.kind.name)
                    obj.put("widthFraction", layer.widthFraction.toDouble())
                    obj.put("heightFraction", layer.heightFraction.toDouble())
                    obj.put("fillColorHex", layer.fillColorHex)
                    obj.put("strokeColorHex", layer.strokeColorHex)
                    obj.put("strokeWidthPx", layer.strokeWidthPx.toDouble())
                    obj.put("labelText", layer.labelText)
                    obj.put("tailDir", layer.tailDir.name)
                    obj.put("labelColorHex", layer.labelColorHex)
                    obj.put("labelFontId", layer.labelFontId)
                }
                is ImageOverlayLayer -> {
                    obj.put("layerType", "IMAGE")
                    obj.put("imageUriOrPath", layer.imageUriOrPath)
                    obj.put("widthFraction", layer.widthFraction.toDouble())
                    obj.put("cornerRadiusPx", layer.cornerRadiusPx.toDouble())
                    obj.put("borderColorHex", layer.borderColorHex)
                    obj.put("borderWidthPx", layer.borderWidthPx.toDouble())
                    obj.put("outlineWidthPx", layer.outlineWidthPx.toDouble())
                    obj.put("outlineColorHex", layer.outlineColorHex)
                    obj.put("maskShape", layer.maskShape.name)
                    obj.put("shadowEnabled", layer.shadowEnabled)
                    obj.put("shadowColorHex", layer.shadowColorHex)
                    obj.put("shadowRadiusPx", layer.shadowRadiusPx.toDouble())
                    obj.put("shadowOffsetY", layer.shadowOffsetY.toDouble())
                    obj.put("blendMode", layer.blendMode.name)
                    obj.put("brightness", layer.brightness.toDouble())
                    obj.put("contrast", layer.contrast.toDouble())
                    obj.put("saturation", layer.saturation.toDouble())
                    obj.put("warmth", layer.warmth.toDouble())
                    obj.put("blurRadius", layer.blurRadius.toDouble())
                    obj.put("filterPreset", layer.filterPreset.name)
                    obj.put("flipHorizontal", layer.flipHorizontal)
                    obj.put("flipVertical", layer.flipVertical)
                    obj.put("maskFeatherPx", layer.maskFeatherPx.toDouble())
                    obj.put("skewX", layer.skewX.toDouble())
                    obj.put("skewY", layer.skewY.toDouble())
                    obj.put("cropLeft", layer.cropLeft.toDouble())
                    obj.put("cropTop", layer.cropTop.toDouble())
                    obj.put("cropRight", layer.cropRight.toDouble())
                    obj.put("cropBottom", layer.cropBottom.toDouble())
                    if (layer.eraseStrokes.isNotEmpty()) {
                        val eraseArr = JSONArray()
                        layer.eraseStrokes.forEach { s ->
                            val ptsArr = JSONArray()
                            s.points.forEach { pt ->
                                ptsArr.put(JSONObject().apply {
                                    put("x", pt.x.toDouble())
                                    put("y", pt.y.toDouble())
                                })
                            }
                            eraseArr.put(JSONObject().apply {
                                put("style", s.style.name)
                                put("widthFraction", s.widthFraction.toDouble())
                                put("points", ptsArr)
                            })
                        }
                        obj.put("eraseStrokes", eraseArr)
                    }
                }
                is DrawingLayer -> {
                    obj.put("layerType", "DRAWING")
                    val strokesArr = JSONArray()
                    layer.strokes.forEach { s ->
                        val ptsArr = JSONArray()
                        s.points.forEach { pt ->
                            ptsArr.put(JSONObject().apply {
                                put("x", pt.x.toDouble())
                                put("y", pt.y.toDouble())
                            })
                        }
                        strokesArr.put(JSONObject().apply {
                            put("style", s.style.name)
                            put("colorHex", s.colorHex)
                            put("widthFraction", s.widthFraction.toDouble())
                            put("opacity", s.opacity.toDouble())
                            put("points", ptsArr)
                        })
                    }
                    obj.put("strokes", strokesArr)
                }
            }
            layersArr.put(obj)
        }
        root.put("layers", layersArr)
        return root.toString()
    }

    fun decodeImageProject(json: String): ImageProjectDocument {
        val root = JSONObject(json)
        val splitColors = mutableListOf<Long>()
        val splitArr = root.optJSONArray("basePanelSplitColors")
        if (splitArr != null) {
            for (i in 0 until splitArr.length()) splitColors.add(splitArr.optLong(i))
        }
        val photoSlots = mutableListOf<TemplatePhotoSlot>()
        val slotsJson = root.optJSONArray("photoSlots")
        if (slotsJson != null) {
            for (i in 0 until slotsJson.length()) {
                val s = slotsJson.optJSONObject(i) ?: continue
                photoSlots.add(
                    TemplatePhotoSlot(
                        id = s.optString("id", "slot_$i"),
                        label = s.optString("label", "Photo ${i + 1}"),
                        left = s.optDouble("left", 0.0).toFloat(),
                        top = s.optDouble("top", 0.0).toFloat(),
                        right = s.optDouble("right", 1.0).toFloat(),
                        bottom = s.optDouble("bottom", 1.0).toFloat(),
                        placeholderColorHex = s.optLong("placeholderColorHex", 0xFF283044L),
                        imagePath = s.optString("imagePath").takeIf { it.isNotBlank() && it != "null" },
                        zoom = s.optDouble("zoom", 1.0).toFloat().coerceIn(1f, 4f),
                        panX = s.optDouble("panX", 0.0).toFloat().coerceIn(-1f, 1f),
                        panY = s.optDouble("panY", 0.0).toFloat().coerceIn(-1f, 1f)
                    )
                )
            }
        }
        val adjObj = root.optJSONObject("baseAdjustments")
        val adjustments = if (adjObj != null) {
            ImageAdjustments(
                brightness = adjObj.optDouble("brightness", 0.0).toFloat(),
                contrast = adjObj.optDouble("contrast", 1.0).toFloat(),
                saturation = adjObj.optDouble("saturation", 1.0).toFloat(),
                warmth = adjObj.optDouble("warmth", 0.0).toFloat(),
                tint = adjObj.optDouble("tint", 0.0).toFloat(),
                highlights = adjObj.optDouble("highlights", 0.0).toFloat(),
                shadows = adjObj.optDouble("shadows", 0.0).toFloat(),
                sharpen = adjObj.optDouble("sharpen", 0.0).toFloat(),
                fade = adjObj.optDouble("fade", 0.0).toFloat(),
                vignette = adjObj.optDouble("vignette", 0.0).toFloat(),
                grain = adjObj.optDouble("grain", 0.0).toFloat(),
                blurRadius = adjObj.optDouble("blurRadius", 0.0).toFloat(),
                filterPreset = enumOrDefault(adjObj.optString("filterPreset"), ImageFilterPreset.NONE),
                filterStrength = adjObj.optDouble("filterStrength", 1.0).toFloat().coerceIn(0f, 1f),
                scrimMode = enumOrDefault(adjObj.optString("scrimMode"), GradientScrimMode.NONE),
                scrimIntensity = adjObj.optDouble("scrimIntensity", 0.65).toFloat(),
                scrimColorHex = adjObj.optLong("scrimColorHex", 0xFF000000L),
                cropLeft = adjObj.optDouble("cropLeft", 0.0).toFloat(),
                cropTop = adjObj.optDouble("cropTop", 0.0).toFloat(),
                cropRight = adjObj.optDouble("cropRight", 1.0).toFloat(),
                cropBottom = adjObj.optDouble("cropBottom", 1.0).toFloat(),
                rotationQuarterTurns = adjObj.optInt("rotationQuarterTurns", 0),
                flipHorizontal = adjObj.optBoolean("flipHorizontal", false),
                flipVertical = adjObj.optBoolean("flipVertical", false),
                cropMaskShape = enumOrDefault(adjObj.optString("cropMaskShape"), CropMaskShape.NONE),
                straightenAngleDeg = adjObj.optDouble("straightenAngleDeg", 0.0).toFloat().coerceIn(-45f, 45f),
                blurFillBackground = adjObj.optBoolean("blurFillBackground", false),
                blurFillStrength = adjObj.optDouble("blurFillStrength", 0.65).toFloat().coerceIn(0.15f, 1f),
                duotoneEnabled = adjObj.optBoolean("duotoneEnabled", false),
                duotoneDarkHex = adjObj.optLong("duotoneDarkHex", 0xFF1A0933L),
                duotoneLightHex = adjObj.optLong("duotoneLightHex", 0xFFFFD43BL),
                colorPopEnabled = adjObj.optBoolean("colorPopEnabled", false),
                colorPopHueDeg = adjObj.optDouble("colorPopHueDeg", 0.0).toFloat().coerceIn(0f, 360f),
                colorPopToleranceDeg = adjObj.optDouble("colorPopToleranceDeg", 32.0).toFloat().coerceIn(10f, 90f),
                curvesMaster = adjObj.optString("curvesMaster", ""),
                curvesRed = adjObj.optString("curvesRed", ""),
                curvesGreen = adjObj.optString("curvesGreen", ""),
                curvesBlue = adjObj.optString("curvesBlue", "")
            )
        } else ImageAdjustments()

        val layers = mutableListOf<MemeLayer>()
        val layersArr = root.optJSONArray("layers")
        if (layersArr != null) {
            for (i in 0 until layersArr.length()) {
                val obj = layersArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name", "Layer")
                val x = obj.optDouble("x", 0.5).toFloat()
                val y = obj.optDouble("y", 0.5).toFloat()
                val scale = obj.optDouble("scale", 1.0).toFloat()
                val rot = obj.optDouble("rotationDeg", 0.0).toFloat()
                val opacity = obj.optDouble("opacity", 1.0).toFloat()
                val vis = obj.optBoolean("isVisible", true)
                val locked = obj.optBoolean("isLocked", false)
                val groupId = obj.optString("groupId", "").takeIf { it.isNotBlank() && it != "null" }
                when (obj.optString("layerType")) {
                    "TEXT" -> layers.add(
                        TextLayer(
                            id = id, name = name, text = obj.optString("text", ""),
                            x = x, y = y, scale = scale, rotationDeg = rot, opacity = opacity,
                            isVisible = vis, isLocked = locked, groupId = groupId,
                            fontId = obj.optString("fontId", "anton"),
                            fontSizePx = obj.optDouble("fontSizePx", 72.0).toFloat(),
                            fontWeight = obj.optInt("fontWeight", 700),
                            isItalic = obj.optBoolean("isItalic", false),
                            isAllCaps = obj.optBoolean("isAllCaps", false),
                            isUnderline = obj.optBoolean("isUnderline", false),
                            isHollow = obj.optBoolean("isHollow", false),
                            isVertical = obj.optBoolean("isVertical", false),
                            textColorHex = obj.optLong("textColorHex", 0xFFFFFFFF),
                            highlightColorHex = obj.optLong("highlightColorHex", 0xFFFFE02AL),
                            gradientEnabled = obj.optBoolean("gradientEnabled", false),
                            gradientEndColorHex = obj.optLong("gradientEndColorHex", 0xFF00D2FF),
                            strokeColorHex = obj.optLong("strokeColorHex", 0xFF000000),
                            strokeWidthPx = obj.optDouble("strokeWidthPx", 8.0).toFloat(),
                            shadowEnabled = obj.optBoolean("shadowEnabled", true),
                            shadowColorHex = obj.optLong("shadowColorHex", 0xAA000000),
                            shadowRadiusPx = obj.optDouble("shadowRadiusPx", 8.0).toFloat(),
                            shadowOffsetX = obj.optDouble("shadowOffsetX", 0.0).toFloat(),
                            shadowOffsetY = obj.optDouble("shadowOffsetY", 4.0).toFloat(),
                            backgroundColorHex = obj.optLong("backgroundColorHex", 0L),
                            backgroundCornerPx = obj.optDouble("backgroundCornerPx", 18.0).toFloat(),
                            backgroundPaddingPx = obj.optDouble("backgroundPaddingPx", 18.0).toFloat(),
                            letterSpacingEm = obj.optDouble("letterSpacingEm", 0.02).toFloat(),
                            lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.12).toFloat(),
                            alignment = enumOrDefault(obj.optString("alignment"), TextAlignMode.CENTER),
                            maxWidthFraction = obj.optDouble("maxWidthFraction", 0.90).toFloat(),
                            depth3dPx = obj.optDouble("depth3dPx", 0.0).toFloat(),
                            depth3dColorHex = obj.optLong("depth3dColorHex", 0xFF141828),
                            depth3dAngleDeg = obj.optDouble("depth3dAngleDeg", 53.0).toFloat(),
                            curveDeg = obj.optDouble("curveDeg", 0.0).toFloat(),
                            reflectionEnabled = obj.optBoolean("reflectionEnabled", false),
                            reflectionOpacity = obj.optDouble("reflectionOpacity", 0.35).toFloat(),
                            innerShadowEnabled = obj.optBoolean("innerShadowEnabled", false),
                            innerShadowColorHex = obj.optLong("innerShadowColorHex", 0xBB000000),
                            innerShadowRadiusPx = obj.optDouble("innerShadowRadiusPx", 5.0).toFloat(),
                            textureImagePath = obj.optString("textureImagePath", "").takeIf { it.isNotBlank() && it != "null" },
                            skewX = obj.optDouble("skewX", 0.0).toFloat(),
                            skewY = obj.optDouble("skewY", 0.0).toFloat()
                        )
                    )
                    "STICKER" -> layers.add(
                        StickerLayer(
                            id = id, name = name, stickerId = obj.optString("stickerId"),
                            x = x, y = y, scale = scale, rotationDeg = rot, opacity = opacity,
                            isVisible = vis, isLocked = locked, groupId = groupId,
                            baseSizeFraction = obj.optDouble("baseSizeFraction", 0.22).toFloat()
                        )
                    )
                    "SHAPE" -> layers.add(
                        ShapeLayer(
                            id = id, name = name,
                            kind = enumOrDefault(obj.optString("kind"), ShapeKind.SPEECH_ROUND),
                            x = x, y = y, scale = scale, rotationDeg = rot, opacity = opacity,
                            isVisible = vis, isLocked = locked, groupId = groupId,
                            widthFraction = obj.optDouble("widthFraction", 0.36).toFloat(),
                            heightFraction = obj.optDouble("heightFraction", 0.18).toFloat(),
                            fillColorHex = obj.optLong("fillColorHex", 0xFFFFFFFF),
                            strokeColorHex = obj.optLong("strokeColorHex", 0xFF111520),
                            strokeWidthPx = obj.optDouble("strokeWidthPx", 6.0).toFloat(),
                            labelText = obj.optString("labelText", ""),
                            tailDir = enumOrDefault(obj.optString("tailDir"), BubbleTailDir.BOTTOM_LEFT),
                            labelColorHex = obj.optLong("labelColorHex", 0L),
                            labelFontId = obj.optString("labelFontId", "noto_sans_telugu").ifBlank { "noto_sans_telugu" }
                        )
                    )
                    "IMAGE" -> layers.add(
                        ImageOverlayLayer(
                            id = id, name = name,
                            imageUriOrPath = obj.optString("imageUriOrPath"),
                            x = x, y = y, scale = scale, rotationDeg = rot, opacity = opacity,
                            isVisible = vis, isLocked = locked, groupId = groupId,
                            widthFraction = obj.optDouble("widthFraction", 0.38).toFloat(),
                            cornerRadiusPx = obj.optDouble("cornerRadiusPx", 16.0).toFloat(),
                            borderColorHex = obj.optLong("borderColorHex", 0L),
                            borderWidthPx = obj.optDouble("borderWidthPx", 0.0).toFloat(),
                            outlineWidthPx = obj.optDouble("outlineWidthPx", 0.0).toFloat().coerceIn(0f, 28f),
                            outlineColorHex = obj.optLong("outlineColorHex", 0xFFFFFFFFL),
                            maskShape = enumOrDefault(obj.optString("maskShape"), OverlayMaskShape.ROUNDED_RECT),
                            shadowEnabled = obj.optBoolean("shadowEnabled", false),
                            shadowColorHex = obj.optLong("shadowColorHex", 0xAA000000L),
                            shadowRadiusPx = obj.optDouble("shadowRadiusPx", 14.0).toFloat(),
                            shadowOffsetY = obj.optDouble("shadowOffsetY", 6.0).toFloat(),
                            blendMode = enumOrDefault(obj.optString("blendMode"), BlendModeOption.NORMAL),
                            brightness = obj.optDouble("brightness", 0.0).toFloat(),
                            contrast = obj.optDouble("contrast", 1.0).toFloat(),
                            saturation = obj.optDouble("saturation", 1.0).toFloat(),
                            warmth = obj.optDouble("warmth", 0.0).toFloat(),
                            blurRadius = obj.optDouble("blurRadius", 0.0).toFloat().coerceIn(0f, 25f),
                            filterPreset = enumOrDefault(obj.optString("filterPreset"), ImageFilterPreset.NONE),
                            flipHorizontal = obj.optBoolean("flipHorizontal", false),
                            flipVertical = obj.optBoolean("flipVertical", false),
                            maskFeatherPx = obj.optDouble("maskFeatherPx", 0.0).toFloat().coerceIn(0f, 40f),
                            skewX = obj.optDouble("skewX", 0.0).toFloat(),
                            skewY = obj.optDouble("skewY", 0.0).toFloat(),
                            cropLeft = obj.optDouble("cropLeft", 0.0).toFloat().coerceIn(0f, 0.88f),
                            cropTop = obj.optDouble("cropTop", 0.0).toFloat().coerceIn(0f, 0.88f),
                            cropRight = obj.optDouble("cropRight", 1.0).toFloat().coerceIn(0.12f, 1f),
                            cropBottom = obj.optDouble("cropBottom", 1.0).toFloat().coerceIn(0.12f, 1f),
                            eraseStrokes = run {
                                val out = mutableListOf<DrawingStroke>()
                                val eArr = obj.optJSONArray("eraseStrokes")
                                if (eArr != null) {
                                    for (ei in 0 until eArr.length()) {
                                        val sObj = eArr.optJSONObject(ei) ?: continue
                                        val pts = mutableListOf<StrokePoint>()
                                        val pArr = sObj.optJSONArray("points")
                                        if (pArr != null) {
                                            for (pi in 0 until pArr.length()) {
                                                val pObj = pArr.optJSONObject(pi) ?: continue
                                                pts.add(StrokePoint(pObj.optDouble("x", 0.0).toFloat(), pObj.optDouble("y", 0.0).toFloat()))
                                            }
                                        }
                                        out.add(
                                            DrawingStroke(
                                                style = enumOrDefault(sObj.optString("style"), BrushStyle.ERASER),
                                                widthFraction = sObj.optDouble("widthFraction", 0.06).toFloat().coerceIn(0.01f, 0.35f),
                                                points = pts
                                            )
                                        )
                                    }
                                }
                                out
                            }
                        )
                    )
                    "DRAWING" -> {
                        val strokes = mutableListOf<DrawingStroke>()
                        val strokesArr = obj.optJSONArray("strokes")
                        if (strokesArr != null) {
                            for (si in 0 until strokesArr.length()) {
                                val sObj = strokesArr.optJSONObject(si) ?: continue
                                val pts = mutableListOf<StrokePoint>()
                                val ptsArr = sObj.optJSONArray("points")
                                if (ptsArr != null) {
                                    for (pi in 0 until ptsArr.length()) {
                                        val pObj = ptsArr.optJSONObject(pi) ?: continue
                                        pts.add(
                                            StrokePoint(
                                                x = pObj.optDouble("x", 0.0).toFloat(),
                                                y = pObj.optDouble("y", 0.0).toFloat()
                                            )
                                        )
                                    }
                                }
                                strokes.add(
                                    DrawingStroke(
                                        style = enumOrDefault(sObj.optString("style"), BrushStyle.PEN),
                                        colorHex = sObj.optLong("colorHex", 0xFFFFD43BL),
                                        widthFraction = sObj.optDouble("widthFraction", 0.016).toFloat(),
                                        opacity = sObj.optDouble("opacity", 1.0).toFloat().coerceIn(0.1f, 1f),
                                        points = pts
                                    )
                                )
                            }
                        }
                        layers.add(
                            DrawingLayer(
                                id = id,
                                name = name,
                                strokes = strokes,
                                x = x, y = y, scale = scale, rotationDeg = rot, opacity = opacity,
                                isVisible = vis, isLocked = locked, groupId = groupId
                            )
                        )
                    }
                }
            }
        }

        return ImageProjectDocument(
            schemaVersion = ImageProjectDocument.CURRENT_SCHEMA_VERSION,
            projectId = root.optString("projectId"),
            title = root.optString("title", "Untitled Meme"),
            canvasPresetId = root.optString("canvasPresetId", "ig_square"),
            canvasWidthPx = root.optInt("canvasWidthPx", 1080),
            canvasHeightPx = root.optInt("canvasHeightPx", 1080),
            backgroundStyle = enumOrDefault(root.optString("backgroundStyle"), BackgroundStyle.GRADIENT_LINEAR),
            backgroundColorHex = root.optLong("backgroundColorHex", 0xFF131826),
            backgroundEndColorHex = root.optLong("backgroundEndColorHex", 0xFF281F4A),
            baseImagePath = root.optString("baseImagePath").takeIf { it.isNotBlank() && it != "null" },
            baseDrawableName = root.optString("baseDrawableName").takeIf { it.isNotBlank() && it != "null" },
            basePanelSplitColors = splitColors,
            photoSlots = photoSlots,
            baseAdjustments = adjustments,
            frameWidthPx = root.optDouble("frameWidthPx", 0.0).toFloat(),
            frameColorHex = root.optLong("frameColorHex", 0xFFFFFFFFL),
            headerBarHeightFraction = root.optDouble("headerBarHeightFraction", 0.0).toFloat(),
            headerBarColorHex = root.optLong("headerBarColorHex", 0xFFFFFFFFL),
            layers = layers,
            showSafeArea = root.optBoolean("showSafeArea", false),
            safeAreaPreset = if (root.has("safeAreaPreset")) {
                enumOrDefault(root.optString("safeAreaPreset"), SafeAreaPreset.NONE)
            } else if (root.optBoolean("showSafeArea", false)) {
                SafeAreaPreset.IG_REEL
            } else {
                SafeAreaPreset.NONE
            },
            panelGapPx = root.optDouble("panelGapPx", 0.0).toFloat().coerceIn(0f, 48f),
            panelCornerRadiusPx = root.optDouble("panelCornerRadiusPx", 0.0).toFloat().coerceIn(0f, 64f)
        )
    }

    fun encodeVideoProject(doc: VideoProjectDocument): String {
        val root = JSONObject()
        root.put("schemaVersion", doc.schemaVersion)
        root.put("projectId", doc.projectId)
        root.put("title", doc.title)
        root.put("canvasPresetId", doc.canvasPresetId)
        root.put("canvasWidthPx", doc.canvasWidthPx)
        root.put("canvasHeightPx", doc.canvasHeightPx)
        root.put("fps", doc.fps)
        root.put("backgroundColorHex", doc.backgroundColorHex)
        root.put("showSafeArea", doc.showSafeArea)
        root.put("safeAreaPreset", doc.safeAreaPreset.name)
        root.put("blurredBgEnabled", doc.blurredBgEnabled)
        root.put("autoDuckMusic", doc.autoDuckMusic)
        root.put("beatMarkersMs", JSONArray(doc.beatMarkersMs))

        val tracksArr = JSONArray()
        doc.tracks.forEach { track ->
            val tObj = JSONObject()
            tObj.put("id", track.id)
            tObj.put("type", track.type.name)
            tObj.put("label", track.label)
            tObj.put("isMuted", track.isMuted)
            tObj.put("isLocked", track.isLocked)
            tObj.put("isHidden", track.isHidden)

            val vArr = JSONArray()
            track.videoClips.forEach { c ->
                vArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("mediaPath", c.mediaPath)
                    put("displayName", c.displayName)
                    put("isImageClip", c.isImageClip)
                    put("isFreezeFrame", c.isFreezeFrame)
                    put("sourceDurationMs", c.sourceDurationMs)
                    put("trimStartMs", c.trimStartMs)
                    put("trimEndMs", c.trimEndMs)
                    put("timelineStartMs", c.timelineStartMs)
                    put("speed", c.speed.toDouble())
                    put("volume", c.volume.toDouble())
                    put("isMuted", c.isMuted)
                    put("fadeInMs", c.fadeInMs)
                    put("fadeOutMs", c.fadeOutMs)
                    put("rotationQuarterTurns", c.rotationQuarterTurns)
                    put("flipHorizontal", c.flipHorizontal)
                    put("flipVertical", c.flipVertical)
                    put("brightness", c.brightness.toDouble())
                    put("contrast", c.contrast.toDouble())
                    put("saturation", c.saturation.toDouble())
                    put("blurRadius", c.blurRadius.toDouble())
                    put("filterPreset", c.filterPreset.name)
                    put("transitionIn", c.transitionIn.name)
                    put("transitionDurationMs", c.transitionDurationMs)
                    put("pipScale", c.pipScale.toDouble())
                    put("pipX", c.pipX.toDouble())
                    put("pipY", c.pipY.toDouble())
                    put("pipCornerRadiusDp", c.pipCornerRadiusDp.toDouble())
                    put("pipBorderWidthDp", c.pipBorderWidthDp.toDouble())
                    put("pipBorderColorHex", c.pipBorderColorHex)
                    put("pipShadowEnabled", c.pipShadowEnabled)
                    put("opacity", c.opacity.toDouble())
                    put("cropLeft", c.cropLeft.toDouble())
                    put("cropTop", c.cropTop.toDouble())
                    put("cropRight", c.cropRight.toDouble())
                    put("cropBottom", c.cropBottom.toDouble())
                    put("chromaKeyEnabled", c.chromaKeyEnabled)
                    put("chromaKeyColorHex", c.chromaKeyColorHex)
                    put("chromaKeySimilarity", c.chromaKeySimilarity.toDouble())
                    put("keyframes", encodeKeyframes(c.keyframes))
                })
            }
            tObj.put("videoClips", vArr)

            val txtArr = JSONArray()
            track.textClips.forEach { c ->
                txtArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("text", c.text)
                    put("isSubtitle", c.isSubtitle)
                    put("timelineStartMs", c.timelineStartMs)
                    put("durationMs", c.durationMs)
                    put("x", c.x.toDouble())
                    put("y", c.y.toDouble())
                    put("scale", c.scale.toDouble())
                    put("rotationDeg", c.rotationDeg.toDouble())
                    put("opacity", c.opacity.toDouble())
                    put("fontId", c.fontId)
                    put("fontSizeSp", c.fontSizeSp.toDouble())
                    put("textColorHex", c.textColorHex)
                    put("strokeColorHex", c.strokeColorHex)
                    put("strokeWidthPx", c.strokeWidthPx.toDouble())
                    put("backgroundColorHex", c.backgroundColorHex)
                    put("shadowEnabled", c.shadowEnabled)
                    put("animationPreset", c.animationPreset.name)
                    put("keyframes", encodeKeyframes(c.keyframes))
                })
            }
            tObj.put("textClips", txtArr)

            val aArr = JSONArray()
            track.audioClips.forEach { c ->
                aArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("mediaPath", c.mediaPath)
                    put("displayName", c.displayName)
                    put("isSfx", c.isSfx)
                    put("sourceDurationMs", c.sourceDurationMs)
                    put("trimStartMs", c.trimStartMs)
                    put("trimEndMs", c.trimEndMs)
                    put("timelineStartMs", c.timelineStartMs)
                    put("volume", c.volume.toDouble())
                    put("isMuted", c.isMuted)
                    put("fadeInMs", c.fadeInMs)
                    put("fadeOutMs", c.fadeOutMs)
                    put("isLooping", c.isLooping)
                    put("voiceEffect", c.voiceEffect.name)
                    put("isVoiceOver", c.isVoiceOver)
                    put("waveformPeaks", JSONArray(c.waveformPeaks.map { it.toDouble() }))
                })
            }
            tObj.put("audioClips", aArr)
            tracksArr.put(tObj)
        }
        root.put("tracks", tracksArr)
        return root.toString()
    }

    fun decodeVideoProject(json: String): VideoProjectDocument {
        val root = JSONObject(json)
        val tracks = mutableListOf<VideoTrack>()
        val tracksArr = root.optJSONArray("tracks")
        if (tracksArr != null) {
            for (i in 0 until tracksArr.length()) {
                val tObj = tracksArr.optJSONObject(i) ?: continue
                val vClips = mutableListOf<VideoClip>()
                val vArr = tObj.optJSONArray("videoClips")
                if (vArr != null) {
                    for (j in 0 until vArr.length()) {
                        val c = vArr.optJSONObject(j) ?: continue
                        val srcDur = c.optLong("sourceDurationMs", 5000L)
                        vClips.add(
                            VideoClip(
                                id = c.optString("id"),
                                mediaPath = c.optString("mediaPath"),
                                displayName = c.optString("displayName", "Clip"),
                                isImageClip = c.optBoolean("isImageClip", false),
                                isFreezeFrame = c.optBoolean("isFreezeFrame", false),
                                sourceDurationMs = srcDur,
                                trimStartMs = c.optLong("trimStartMs", 0L),
                                trimEndMs = c.optLong("trimEndMs", srcDur),
                                timelineStartMs = c.optLong("timelineStartMs", 0L),
                                speed = c.optDouble("speed", 1.0).toFloat(),
                                volume = c.optDouble("volume", 1.0).toFloat(),
                                isMuted = c.optBoolean("isMuted", false),
                                fadeInMs = c.optLong("fadeInMs", 0L),
                                fadeOutMs = c.optLong("fadeOutMs", 0L),
                                rotationQuarterTurns = c.optInt("rotationQuarterTurns", 0),
                                flipHorizontal = c.optBoolean("flipHorizontal", false),
                                flipVertical = c.optBoolean("flipVertical", false),
                                brightness = c.optDouble("brightness", 0.0).toFloat(),
                                contrast = c.optDouble("contrast", 1.0).toFloat(),
                                saturation = c.optDouble("saturation", 1.0).toFloat(),
                                blurRadius = c.optDouble("blurRadius", 0.0).toFloat(),
                                filterPreset = enumOrDefault(c.optString("filterPreset"), ImageFilterPreset.NONE),
                                transitionIn = enumOrDefault(c.optString("transitionIn"), TransitionType.NONE),
                                transitionDurationMs = c.optLong("transitionDurationMs", 500L),
                                pipScale = c.optDouble("pipScale", 1.0).toFloat(),
                                pipX = c.optDouble("pipX", 0.5).toFloat(),
                                pipY = c.optDouble("pipY", 0.5).toFloat(),
                                pipCornerRadiusDp = c.optDouble("pipCornerRadiusDp", 10.0).toFloat(),
                                pipBorderWidthDp = c.optDouble("pipBorderWidthDp", 0.0).toFloat(),
                                pipBorderColorHex = c.optLong("pipBorderColorHex", 0xFFFFFFFFL),
                                pipShadowEnabled = c.optBoolean("pipShadowEnabled", false),
                                opacity = c.optDouble("opacity", 1.0).toFloat(),
                                cropLeft = c.optDouble("cropLeft", 0.0).toFloat(),
                                cropTop = c.optDouble("cropTop", 0.0).toFloat(),
                                cropRight = c.optDouble("cropRight", 1.0).toFloat(),
                                cropBottom = c.optDouble("cropBottom", 1.0).toFloat(),
                                chromaKeyEnabled = c.optBoolean("chromaKeyEnabled", false),
                                chromaKeyColorHex = c.optLong("chromaKeyColorHex", 0xFF00FF00L),
                                chromaKeySimilarity = c.optDouble("chromaKeySimilarity", 0.28).toFloat(),
                                keyframes = decodeKeyframes(c.optJSONArray("keyframes"))
                            )
                        )
                    }
                }

                val txtClips = mutableListOf<TextOverlayClip>()
                val txtArr = tObj.optJSONArray("textClips")
                if (txtArr != null) {
                    for (j in 0 until txtArr.length()) {
                        val c = txtArr.optJSONObject(j) ?: continue
                        txtClips.add(
                            TextOverlayClip(
                                id = c.optString("id"),
                                text = c.optString("text", ""),
                                isSubtitle = c.optBoolean("isSubtitle", false),
                                timelineStartMs = c.optLong("timelineStartMs", 0L),
                                durationMs = c.optLong("durationMs", 3000L),
                                x = c.optDouble("x", 0.5).toFloat(),
                                y = c.optDouble("y", 0.16).toFloat(),
                                scale = c.optDouble("scale", 1.0).toFloat(),
                                rotationDeg = c.optDouble("rotationDeg", 0.0).toFloat(),
                                opacity = c.optDouble("opacity", 1.0).toFloat(),
                                fontId = c.optString("fontId", "anton"),
                                fontSizeSp = c.optDouble("fontSizeSp", 36.0).toFloat(),
                                textColorHex = c.optLong("textColorHex", 0xFFFFFFFF),
                                strokeColorHex = c.optLong("strokeColorHex", 0xFF000000),
                                strokeWidthPx = c.optDouble("strokeWidthPx", 6.0).toFloat(),
                                backgroundColorHex = c.optLong("backgroundColorHex", 0L),
                                shadowEnabled = c.optBoolean("shadowEnabled", true),
                                animationPreset = enumOrDefault(c.optString("animationPreset"), CaptionAnimationPreset.POP_IN),
                                keyframes = decodeKeyframes(c.optJSONArray("keyframes"))
                            )
                        )
                    }
                }

                val aClips = mutableListOf<AudioClip>()
                val aArr = tObj.optJSONArray("audioClips")
                if (aArr != null) {
                    for (j in 0 until aArr.length()) {
                        val c = aArr.optJSONObject(j) ?: continue
                        val srcDur = c.optLong("sourceDurationMs", 5000L)
                        val peaks = mutableListOf<Float>()
                        val pArr = c.optJSONArray("waveformPeaks")
                        if (pArr != null) {
                            for (k in 0 until pArr.length()) peaks.add(pArr.optDouble(k, 0.2).toFloat())
                        }
                        aClips.add(
                            AudioClip(
                                id = c.optString("id"),
                                mediaPath = c.optString("mediaPath"),
                                displayName = c.optString("displayName", "Audio"),
                                isSfx = c.optBoolean("isSfx", false),
                                sourceDurationMs = srcDur,
                                trimStartMs = c.optLong("trimStartMs", 0L),
                                trimEndMs = c.optLong("trimEndMs", srcDur),
                                timelineStartMs = c.optLong("timelineStartMs", 0L),
                                volume = c.optDouble("volume", 1.0).toFloat(),
                                isMuted = c.optBoolean("isMuted", false),
                                fadeInMs = c.optLong("fadeInMs", 0L),
                                fadeOutMs = c.optLong("fadeOutMs", 0L),
                                isLooping = c.optBoolean("isLooping", false),
                                voiceEffect = enumOrDefault(c.optString("voiceEffect"), VoiceEffectPreset.NORMAL),
                                isVoiceOver = c.optBoolean("isVoiceOver", false),
                                waveformPeaks = peaks
                            )
                        )
                    }
                }

                tracks.add(
                    VideoTrack(
                        id = tObj.optString("id"),
                        type = enumOrDefault(tObj.optString("type"), TrackType.MAIN_VIDEO),
                        label = tObj.optString("label", "Track"),
                        isMuted = tObj.optBoolean("isMuted", false),
                        isLocked = tObj.optBoolean("isLocked", false),
                        isHidden = tObj.optBoolean("isHidden", false),
                        videoClips = vClips,
                        textClips = txtClips,
                        audioClips = aClips
                    )
                )
            }
        }

        return VideoProjectDocument(
            schemaVersion = VideoProjectDocument.CURRENT_SCHEMA_VERSION,
            projectId = root.optString("projectId"),
            title = root.optString("title", "Untitled Video Meme"),
            canvasPresetId = root.optString("canvasPresetId", "ig_reels"),
            canvasWidthPx = root.optInt("canvasWidthPx", 1080),
            canvasHeightPx = root.optInt("canvasHeightPx", 1920),
            fps = root.optInt("fps", 30),
            backgroundColorHex = root.optLong("backgroundColorHex", 0xFF0A0D14),
            showSafeArea = root.optBoolean("showSafeArea", false),
            safeAreaPreset = if (root.has("safeAreaPreset")) {
                enumOrDefault(root.optString("safeAreaPreset"), SafeAreaPreset.NONE)
            } else if (root.optBoolean("showSafeArea", false)) {
                SafeAreaPreset.IG_REEL
            } else {
                SafeAreaPreset.NONE
            },
            blurredBgEnabled = root.optBoolean("blurredBgEnabled", false),
            autoDuckMusic = root.optBoolean("autoDuckMusic", false),
            beatMarkersMs = buildList {
                val bmArr = root.optJSONArray("beatMarkersMs")
                if (bmArr != null) {
                    for (bi in 0 until bmArr.length()) {
                        add(bmArr.optLong(bi, 0L))
                    }
                }
            },
            tracks = if (tracks.isEmpty()) VideoProjectDocument.defaultTracks() else tracks
        )
    }

    private fun encodeKeyframes(list: List<Keyframe>): JSONArray {
        val arr = JSONArray()
        list.forEach { kf ->
            arr.put(JSONObject().apply {
                put("id", kf.id)
                put("timeOffsetMs", kf.timeOffsetMs)
                put("x", kf.x.toDouble())
                put("y", kf.y.toDouble())
                put("scale", kf.scale.toDouble())
                put("rotationDeg", kf.rotationDeg.toDouble())
                put("opacity", kf.opacity.toDouble())
                put("easing", kf.easing.name)
            })
        }
        return arr
    }

    private fun decodeKeyframes(arr: JSONArray?): List<Keyframe> {
        if (arr == null) return emptyList()
        val list = mutableListOf<Keyframe>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                Keyframe(
                    id = o.optString("id"),
                    timeOffsetMs = o.optLong("timeOffsetMs", 0L),
                    x = o.optDouble("x", 0.5).toFloat(),
                    y = o.optDouble("y", 0.5).toFloat(),
                    scale = o.optDouble("scale", 1.0).toFloat(),
                    rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
                    opacity = o.optDouble("opacity", 1.0).toFloat(),
                    easing = enumOrDefault(o.optString("easing"), KeyframeEasing.EASE_IN_OUT)
                )
            )
        }
        return list
    }

    fun encodeCollageProject(doc: CollageProjectDocument): String {
        val root = JSONObject()
        root.put("schemaVersion", doc.schemaVersion)
        root.put("projectId", doc.projectId)
        root.put("title", doc.title)
        root.put("canvasPresetId", doc.canvasPresetId)
        root.put("canvasWidthPx", doc.canvasWidthPx)
        root.put("canvasHeightPx", doc.canvasHeightPx)
        root.put("layoutId", doc.layoutId)
        root.put("isFreestyle", doc.isFreestyle)
        root.put("frameStyle", doc.frameStyle.name)
        root.put("borderWidthPx", doc.borderWidthPx.toDouble())
        root.put("spacingPx", doc.spacingPx.toDouble())
        root.put("cornerRadiusPx", doc.cornerRadiusPx.toDouble())
        root.put("backgroundColorHex", doc.backgroundColorHex)
        root.put("backgroundEndColorHex", doc.backgroundEndColorHex)
        root.put("backgroundStyle", doc.backgroundStyle.name)
        root.put("backgroundImagePath", doc.backgroundImagePath ?: JSONObject.NULL)
        val cellsArr = JSONArray()
        doc.cells.forEach { c ->
            cellsArr.put(JSONObject().apply {
                put("id", c.id)
                put("imagePath", c.imagePath ?: JSONObject.NULL)
                put("panX", c.panX.toDouble())
                put("panY", c.panY.toDouble())
                put("zoom", c.zoom.toDouble())
                put("brightness", c.brightness.toDouble())
                put("filterPreset", c.filterPreset.name)
                put("freeX", c.freeX.toDouble())
                put("freeY", c.freeY.toDouble())
                put("freeScale", c.freeScale.toDouble())
                put("freeRotationDeg", c.freeRotationDeg.toDouble())
                put("flipHorizontal", c.flipHorizontal)
                put("flipVertical", c.flipVertical)
                put("borderWidthPx", c.borderWidthPx.toDouble())
                put("borderColorHex", c.borderColorHex)
                put("cropLeft", c.cropLeft.toDouble())
                put("cropTop", c.cropTop.toDouble())
                put("cropRight", c.cropRight.toDouble())
                put("cropBottom", c.cropBottom.toDouble())
            })
        }
        root.put("cells", cellsArr)
        val capsArr = JSONArray()
        doc.captions.forEach { cap ->
            capsArr.put(JSONObject().apply {
                put("id", cap.id)
                put("text", cap.text)
                put("x", cap.x.toDouble())
                put("y", cap.y.toDouble())
                put("fontId", cap.fontId)
                put("fontSizeSp", cap.fontSizeSp.toDouble())
                put("textColorHex", cap.textColorHex)
                put("strokeColorHex", cap.strokeColorHex)
                put("bgColorHex", cap.bgColorHex)
                put("scale", cap.scale.toDouble())
            })
        }
        root.put("captions", capsArr)
        return root.toString()
    }

    fun decodeCollageProject(json: String): CollageProjectDocument {
        val root = JSONObject(json)
        val cells = mutableListOf<CollageCell>()
        val cellsArr = root.optJSONArray("cells")
        if (cellsArr != null) {
            for (i in 0 until cellsArr.length()) {
                val o = cellsArr.optJSONObject(i) ?: continue
                cells.add(
                    CollageCell(
                        id = o.optString("id"),
                        imagePath = o.optString("imagePath").takeIf { it.isNotBlank() && it != "null" },
                        panX = o.optDouble("panX", 0.0).toFloat(),
                        panY = o.optDouble("panY", 0.0).toFloat(),
                        zoom = o.optDouble("zoom", 1.0).toFloat(),
                        brightness = o.optDouble("brightness", 0.0).toFloat(),
                        filterPreset = enumOrDefault(o.optString("filterPreset"), ImageFilterPreset.NONE),
                        freeX = o.optDouble("freeX", 0.5).toFloat(),
                        freeY = o.optDouble("freeY", 0.5).toFloat(),
                        freeScale = o.optDouble("freeScale", 0.44).toFloat(),
                        freeRotationDeg = o.optDouble("freeRotationDeg", 0.0).toFloat(),
                        flipHorizontal = o.optBoolean("flipHorizontal", false),
                        flipVertical = o.optBoolean("flipVertical", false),
                        borderWidthPx = o.optDouble("borderWidthPx", 0.0).toFloat().coerceIn(0f, 32f),
                        borderColorHex = o.optLong("borderColorHex", 0xFFFFFFFFL),
                        cropLeft = o.optDouble("cropLeft", 0.0).toFloat().coerceIn(0f, 0.9f),
                        cropTop = o.optDouble("cropTop", 0.0).toFloat().coerceIn(0f, 0.9f),
                        cropRight = o.optDouble("cropRight", 1.0).toFloat().coerceIn(0.1f, 1f),
                        cropBottom = o.optDouble("cropBottom", 1.0).toFloat().coerceIn(0.1f, 1f)
                    )
                )
            }
        }
        val captions = mutableListOf<CollageCaption>()
        val capsArr = root.optJSONArray("captions")
        if (capsArr != null) {
            for (i in 0 until capsArr.length()) {
                val o = capsArr.optJSONObject(i) ?: continue
                captions.add(
                    CollageCaption(
                        id = o.optString("id"),
                        text = o.optString("text", ""),
                        x = o.optDouble("x", 0.5).toFloat(),
                        y = o.optDouble("y", 0.85).toFloat(),
                        fontId = o.optString("fontId", "anton"),
                        fontSizeSp = o.optDouble("fontSizeSp", 44.0).toFloat(),
                        textColorHex = o.optLong("textColorHex", 0xFFFFFFFFL),
                        strokeColorHex = o.optLong("strokeColorHex", 0xFF000000L),
                        bgColorHex = o.optLong("bgColorHex", 0x00000000L),
                        scale = o.optDouble("scale", 1.0).toFloat()
                    )
                )
            }
        }
        return CollageProjectDocument(
            schemaVersion = root.optInt("schemaVersion", 1),
            projectId = root.optString("projectId"),
            title = root.optString("title", "Brahmi Collage"),
            canvasPresetId = root.optString("canvasPresetId", "ig_square"),
            canvasWidthPx = root.optInt("canvasWidthPx", 1080),
            canvasHeightPx = root.optInt("canvasHeightPx", 1080),
            layoutId = root.optString("layoutId", "c2_lr"),
            isFreestyle = root.optBoolean("isFreestyle", false),
            frameStyle = enumOrDefault(root.optString("frameStyle"), CollageFrameStyle.CLASSIC),
            cells = if (cells.isEmpty()) List(2) { CollageCell() } else cells,
            borderWidthPx = root.optDouble("borderWidthPx", 16.0).toFloat(),
            spacingPx = root.optDouble("spacingPx", 12.0).toFloat(),
            cornerRadiusPx = root.optDouble("cornerRadiusPx", 20.0).toFloat(),
            backgroundColorHex = root.optLong("backgroundColorHex", 0xFF0E1320),
            backgroundEndColorHex = root.optLong("backgroundEndColorHex", 0xFF281F4A),
            backgroundStyle = enumOrDefault(root.optString("backgroundStyle"), BackgroundStyle.SOLID),
            backgroundImagePath = root.optString("backgroundImagePath").takeIf { it.isNotBlank() && it != "null" },
            captions = captions
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
