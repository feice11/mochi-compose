// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.graphics.Color
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 玻璃节点内复用的着色器 uniform 缓冲与脏检查键，避免每帧分配 [FloatArray]、嵌套 [List] 与字符串拼接。
 */
internal class LiquidUniformBuffers {
    val el = FloatArray(LiquidMaxElements * 4)
    val er = FloatArray(LiquidMaxElements * 4)
    val zeroMatrix = FloatArray(12)
    val solidFaceScratch = FloatArray(3)
    private var packedShapeCount = 0

    private var lastTintLightColor = Color.Unspecified
    private var cachedTintLightMatrix: Matrix34? = null
    private var lastTintDarkColor = Color.Unspecified
    private var cachedTintDarkMatrix: Matrix34? = null
    private val blendedTintScratch = FloatArray(12)

    val faceFloats = FloatArray(64 + LiquidMaxElements * 6)
    var faceLen = -1
    var faceRecipe: LiquidRecipe? = null

    val finishFloats = FloatArray(64 + LiquidMaxElements * 6)
    var finishLen = -1
    var finishRecipe: LiquidRecipe? = null
    var finishTint: Color? = null

    val scratch = FloatArray(64 + LiquidMaxElements * 6)

    fun resetKeys() {
        faceLen = -1
        faceRecipe = null
        finishLen = -1
        finishRecipe = null
        finishTint = null
    }

    fun tintMatrix(tint: Color, darkVariant: Boolean): Matrix34 {
        if (darkVariant) {
            val prev = cachedTintDarkMatrix
            if (prev != null && tint == lastTintDarkColor) return prev
            return liquidTintMatrix(tint.red, tint.green, tint.blue, true).also {
                lastTintDarkColor = tint
                cachedTintDarkMatrix = it
            }
        }
        val prev = cachedTintLightMatrix
        if (prev != null && tint == lastTintLightColor) return prev
        return liquidTintMatrix(tint.red, tint.green, tint.blue, false).also {
            lastTintLightColor = tint
            cachedTintLightMatrix = it
        }
    }

    fun tintMatrix(tint: Color, r: LiquidRecipe): Matrix34 {
        if (r.clear || r.darkAmount <= 0.001f) return tintMatrix(tint, false)
        if (r.darkAmount >= 0.999f) return tintMatrix(tint, true)
        val light = tintMatrix(tint, false)
        val dark = tintMatrix(tint, true)
        val d = r.darkAmount
        for (i in 0 until 12) {
            blendedTintScratch[i] = light[i] + (dark[i] - light[i]) * d
        }
        return blendedTintScratch
    }

    fun checkAndUpdateFace(recipe: LiquidRecipe, len: Int): Boolean {
        if (len == faceLen && recipe == faceRecipe && floatsMatch(faceFloats, scratch, len)) {
            return false
        }
        scratch.copyInto(faceFloats, 0, 0, len)
        faceLen = len
        faceRecipe = recipe
        return true
    }

    fun checkAndUpdateFinish(recipe: LiquidRecipe, tint: Color?, len: Int): Boolean {
        if (len == finishLen && tint == finishTint && recipe == finishRecipe && floatsMatch(finishFloats, scratch, len)) {
            return false
        }
        scratch.copyInto(finishFloats, 0, 0, len)
        finishLen = len
        finishRecipe = recipe
        finishTint = tint
        return true
    }

    private fun floatsMatch(a: FloatArray, b: FloatArray, len: Int): Boolean {
        for (i in 0 until len) {
            if (a[i] != b[i]) return false
        }
        return true
    }

    fun packShapes(shapes: Array<LiquidShape>, count: Int) {
        for (i in 0 until count) {
            val s = shapes[i]
            val base = i * 4
            el[base] = s.cx
            el[base + 1] = s.cy
            el[base + 2] = s.hw
            el[base + 3] = s.hh
            cornerKInto(s.hw, s.hh, min(s.r, min(s.hw, s.hh)), er, base)
            er[base + 3] = s.k
        }
        if (count < packedShapeCount) {
            val from = count * 4
            val to = packedShapeCount * 4
            el.fill(0f, from, to)
            er.fill(0f, from, to)
        }
        packedShapeCount = count
    }

    fun applyCommon(
        sh: CachedLiquidShader,
        count: Int,
        lane0X: Float,
        lane0Y: Float,
        bw: Int,
        bh: Int,
        validW: Float,
        validH: Float,
        originX: Float,
        originY: Float,
        bs: Float,
        maxLod: Int,
        clear: Boolean,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        underTint: Color = Color.Unspecified,
    ) {
        val activeFloats = count * 4
        sh.set1(CachedLiquidShader.U_COUNT, "uCount", count.toFloat())
        sh.setElArray(el, activeFloats)
        sh.setElRArray(er, activeFloats)
        sh.set2(CachedLiquidShader.U_LANE0, "uLane0", lane0X, lane0Y)
        val validMaxX = min(max(0.5f, bw - 0.5f), max(0.5f, floor(validW) - 0.5f))
        val validMaxY = min(max(0.5f, bh - 0.5f), max(0.5f, floor(validH) - 0.5f))
        sh.set2(CachedLiquidShader.U_VALID, "uValid", validMaxX, validMaxY)
        sh.set2(CachedLiquidShader.U_BACK_SIZE, "uBackSize", bw.toFloat(), bh.toFloat())
        sh.set2(CachedLiquidShader.U_BACK_ORIGIN, "uBackOrigin", originX, originY)
        sh.set1(CachedLiquidShader.U_BACK_SCALE, "uBackScale", bs)
        sh.set1(CachedLiquidShader.U_MAX_LOD, "uMaxLod", maxLod.toFloat())
        sh.set4(CachedLiquidShader.U_CAP, "uCap", (x0 - originX) * bs, (y0 - originY) * bs, (x1 - originX) * bs, (y1 - originY) * bs)
        sh.set1(CachedLiquidShader.U_CAP_ON, "uCapOn", if (clear) 1f else 0f)
        if (underTint != Color.Unspecified && underTint.alpha > 0f) {
            sh.set4(CachedLiquidShader.U_UNDER_TINT, "uUnderTint", underTint.red, underTint.green, underTint.blue, underTint.alpha)
        } else {
            sh.set4(CachedLiquidShader.U_UNDER_TINT, "uUnderTint", 0f, 0f, 0f, 0f)
        }
    }

    fun applyFace(
        sh: CachedLiquidShader,
        r: LiquidRecipe,
        bs: Float,
        maxLod: Int,
        faceRes: Float,
        faceOx: Float,
        faceOy: Float,
        faceW: Float,
        faceH: Float,
    ) {
        sh.set1(CachedLiquidShader.U_FACE_RES, "uFaceRes", faceRes)
        sh.set2(CachedLiquidShader.U_FACE_ORIGIN, "uFaceOrigin", faceOx, faceOy)
        sh.set1(CachedLiquidShader.U_FACE_W, "uFaceW", faceW)
        sh.set1(CachedLiquidShader.U_FACE_H, "uFaceH", faceH)
        sh.setMatrix34(
            CachedLiquidShader.U_FACE0,
            "uFace0",
            CachedLiquidShader.U_FACE1,
            "uFace1",
            CachedLiquidShader.U_FACE2,
            "uFace2",
            r.face,
        )
        sh.set1(CachedLiquidShader.U_LUMA_COMP, "uLumaComp", r.lumaComp)
        applyFaceOptics(sh, r, bs, maxLod)
    }

    private fun applyFaceOptics(sh: CachedLiquidShader, r: LiquidRecipe, bs: Float, maxLod: Int) {
        sh.set1(CachedLiquidShader.U_INNER_AMT, "uInnerAmt", r.innerAmt)
        sh.set1(CachedLiquidShader.U_INNER_INV_H, "uInnerInvH", r.innerInvH)
        sh.set1(CachedLiquidShader.U_OUTER_AMT, "uOuterAmt", r.outerAmt)
        sh.set1(CachedLiquidShader.U_OUTER_INV_H, "uOuterInvH", r.outerInvH)
        sh.set1(CachedLiquidShader.U_REFR_OPACITY, "uRefrOpacity", r.refrOpacity)
        sh.set1(CachedLiquidShader.U_BLUR_RADIUS, "uBlurRadius", r.blurPt * bs)
        val ba = r.blurAlpha
        sh.set4(CachedLiquidShader.U_BLUR_ALPHA, "uBlurAlpha", ba[0], ba[1], ba[2], ba[3])
        val bd = r.blurDist
        sh.set4(CachedLiquidShader.U_BLUR_DIST, "uBlurDist", bd[0], bd[1], bd[2], bd[3])
        sh.set1(CachedLiquidShader.U_BLEED_AMT, "uBleedAmt", r.bleedAmt)
        sh.set1(CachedLiquidShader.U_BLEED_INV_H, "uBleedInvH", r.bleedInvH)
        val maxLodF = maxLod.toFloat()
        val bleedRawLod = lodForRadius(r.bleedBlurPt * bs)
        val bleedLod = bleedRawLod.coerceIn(0f, maxLodF)
        val bleedL0 = floor(bleedLod)
        val bleedS0 = 2f.pow(-bleedL0)
        sh.set4(CachedLiquidShader.U_BLEED_LOD, "uBleedLod", bleedL0, bleedLod - bleedL0, bleedS0, bleedS0 * 0.5f)
        sh.set1(CachedLiquidShader.U_BLEED_OPACITY, "uBleedOpacity", r.bleedOpacity)
        val bdk = r.bleedDarken
        sh.set2(CachedLiquidShader.U_BLEED_DARKEN, "uBleedDarken", bdk[0], bdk[1])
        sh.setMatrix34(
            CachedLiquidShader.U_BLEED0,
            "uBleed0",
            CachedLiquidShader.U_BLEED1,
            "uBleed1",
            CachedLiquidShader.U_BLEED2,
            "uBleed2",
            r.bleed,
        )
        val bfRawLod = lodForRadius(r.bfRadiusPt * bs)
        val bfLod = bfRawLod.coerceIn(0f, maxLodF)
        val bfL0 = floor(bfLod)
        val bfS0 = 2f.pow(-bfL0)
        sh.set4(CachedLiquidShader.U_BF, "uBF", bfRawLod * 0.25f, r.bfDarken, r.bfLighten, r.bfNormal)
        sh.set4(CachedLiquidShader.U_BF_LOD, "uBFLod", bfL0, bfLod - bfL0, bfS0, bfS0 * 0.5f)
        sh.set1(CachedLiquidShader.U_BF_ENABLED, "uBFEnabled", r.bfEnabled)
    }

    private fun applyFinishCore(
        sh: CachedLiquidShader,
        r: LiquidRecipe,
        dens: Float,
        fx0: Float,
        fy0: Float,
        finW: Float,
        finH: Float,
        f: LiquidFrame,
    ) {
        val count = f.shapeCount
        sh.set1(CachedLiquidShader.U_DENSITY, "uDensity", dens)
        sh.set2(CachedLiquidShader.U_FINISH_ORIGIN, "uFinishOrigin", fx0, fy0)
        sh.set1(CachedLiquidShader.U_FINISH_W, "uFinishW", finW)
        sh.set1(CachedLiquidShader.U_FINISH_H, "uFinishH", finH)
        sh.set1(CachedLiquidShader.U_SH_INV_R, "uShInvR", 1f / r.shadowRadius)
        val clampedShadow = f.shadow.coerceIn(0f, 1f)
        sh.set1(CachedLiquidShader.U_SH_OPACITY, "uShOpacity", r.shadowOpacity * clampedShadow)
        sh.set1(CachedLiquidShader.U_RING_OPACITY, "uRingOpacity", r.ringOpacity * clampedShadow)
        sh.set1(CachedLiquidShader.U_KF_SPREAD, "uKFSpread", r.kfSpread)
        sh.set1(CachedLiquidShader.U_KF_AMOUNT, "uKFAmount", r.kfAmount)
        sh.set1(CachedLiquidShader.U_KF_BIAS, "uKFBias", r.kfBias)
        sh.setMatrix34(
            CachedLiquidShader.U_FACE0,
            "uFace0",
            CachedLiquidShader.U_FACE1,
            "uFace1",
            CachedLiquidShader.U_FACE2,
            "uFace2",
            r.face,
        )
        sh.set1(CachedLiquidShader.U_FACE_MAT_ON, "uFaceMatOn", 1f)
        sh.set1(CachedLiquidShader.U_LUMA_COMP, "uLumaComp", r.lumaComp)
        sh.set1(CachedLiquidShader.U_CLAMP_LIMIT, "uClampLimit", r.clampLimit)
        sh.set1(CachedLiquidShader.U_HL, "uHL", r.highlight)
        sh.setMatrix34(
            CachedLiquidShader.U_HLM0,
            "uHLM0",
            CachedLiquidShader.U_HLM1,
            "uHLM1",
            CachedLiquidShader.U_HLM2,
            "uHLM2",
            r.highlightMatrix,
        )
        sh.set1(CachedLiquidShader.U_HL_OVAL, "uHLOval", r.highlightOval)
        val tint = f.tint
        if (tint != null && tint.alpha > 0f) {
            sh.set1(CachedLiquidShader.U_TINT_A, "uTintA", tint.alpha)
            sh.setMatrix34(
                CachedLiquidShader.U_TM0,
                "uTM0",
                CachedLiquidShader.U_TM1,
                "uTM1",
                CachedLiquidShader.U_TM2,
                "uTM2",
                tintMatrix(tint, r),
            )
        } else {
            sh.set1(CachedLiquidShader.U_TINT_A, "uTintA", 0f)
            sh.setMatrix34(
                CachedLiquidShader.U_TM0,
                "uTM0",
                CachedLiquidShader.U_TM1,
                "uTM1",
                CachedLiquidShader.U_TM2,
                "uTM2",
                zeroMatrix,
            )
        }
        sh.set1(CachedLiquidShader.U_TINT_GROW, "uTintGrow", r.tintGrow)
        sh.setTintOnCount(count)
        if (f.pressOn && f.pressB + f.pressG > 1e-4f && count > 0) {
            // 光晕落在手指所在的那一块（离中心最近的），单槽位直传避免着色器 12 次循环
            var bestIdx = 0
            var bestDist = Float.MAX_VALUE
            for (idx in 0 until count) {
                val s = f.shapes[idx]
                val dx = s.cx - f.pressX
                val dy = s.cy - f.pressY
                val d2 = dx * dx + dy * dy
                if (d2 < bestDist) {
                    bestDist = d2
                    bestIdx = idx
                }
            }
            val base = bestIdx * 4
            sh.set4(CachedLiquidShader.U_PR, "uPr", f.pressB, f.pressG, f.pressX, f.pressY)
            sh.set1(CachedLiquidShader.U_PR_S, "uPrS", f.pressSigma.coerceAtLeast(0.01f))
            sh.set1(CachedLiquidShader.U_PR_IDX, "uPrIdx", bestIdx.toFloat())
            sh.set4(CachedLiquidShader.U_PR_EL, "uPrEl", el[base], el[base + 1], el[base + 2], el[base + 3])
            sh.set4(CachedLiquidShader.U_PR_EL_R, "uPrElR", er[base], er[base + 1], er[base + 2], 0f)
        } else {
            sh.set4(CachedLiquidShader.U_PR, "uPr", 0f, 0f, 0f, 0f)
            sh.set1(CachedLiquidShader.U_PR_S, "uPrS", 1f)
            sh.set1(CachedLiquidShader.U_PR_IDX, "uPrIdx", -1f)
            sh.set4(CachedLiquidShader.U_PR_EL, "uPrEl", 0f, 0f, 0f, 0f)
            sh.set4(CachedLiquidShader.U_PR_EL_R, "uPrElR", 0f, 0f, 0f, 0f)
        }
        sh.set1(CachedLiquidShader.U_FADE, "uFade", f.alpha.coerceIn(0f, 1f))
    }

    fun applyFinish(
        sh: CachedLiquidShader,
        r: LiquidRecipe,
        dens: Float,
        fx0: Float,
        fy0: Float,
        finW: Float,
        finH: Float,
        faceX: Float,
        faceOx: Float,
        faceOy: Float,
        faceOn: Boolean,
        f: LiquidFrame,
        faceRes: Float,
        solidBg: Color? = null,
    ) {
        applyFinishCore(sh, r, dens, fx0, fy0, finW, finH, f)
        sh.set1(CachedLiquidShader.U_FACE_X, "uFaceX", faceX)
        sh.set1(CachedLiquidShader.U_FACE_RES, "uFaceRes", faceRes)
        sh.set2(CachedLiquidShader.U_FACE_ORIGIN, "uFaceOrigin", faceOx, faceOy)
        sh.set1(CachedLiquidShader.U_FACE_ON, "uFaceOn", if (faceOn) 1f else 0f)
        if (solidBg != null) {
            applyFaceMatrix(r, solidBg, solidFaceScratch)
            sh.set1(CachedLiquidShader.U_SOLID_ON, "uSolidOn", 1f)
            sh.set4(CachedLiquidShader.U_SOLID, "uSolid", solidFaceScratch[0], solidFaceScratch[1], solidFaceScratch[2], 1f)
            sh.set3(CachedLiquidShader.U_SOLID_BG, "uSolidBg", solidBg.red, solidBg.green, solidBg.blue)
        } else {
            sh.set1(CachedLiquidShader.U_SOLID_ON, "uSolidOn", 0f)
            sh.set4(CachedLiquidShader.U_SOLID, "uSolid", 0f, 0f, 0f, 0f)
            sh.set3(CachedLiquidShader.U_SOLID_BG, "uSolidBg", 0f, 0f, 0f)
        }
    }

    fun applyCombined(
        sh: CachedLiquidShader,
        r: LiquidRecipe,
        bs: Float,
        maxLod: Int,
        dens: Float,
        fx0: Float,
        fy0: Float,
        finW: Float,
        finH: Float,
        f: LiquidFrame,
    ) {
        applyFaceOptics(sh, r, bs, maxLod)
        applyFinishCore(sh, r, dens, fx0, fy0, finW, finH, f)
    }

    fun applySolid(
        sh: CachedLiquidShader,
        r: LiquidRecipe,
        count: Int,
        dens: Float,
        fx0: Float,
        fy0: Float,
        finW: Float,
        finH: Float,
        f: LiquidFrame,
        solidBg: Color,
    ) {
        val activeFloats = count * 4
        sh.set1(CachedLiquidShader.U_COUNT, "uCount", count.toFloat())
        sh.setElArray(el, activeFloats)
        sh.setElRArray(er, activeFloats)
        applyFinishCore(sh, r, dens, fx0, fy0, finW, finH, f)
        applyFaceMatrix(r, solidBg, solidFaceScratch)
        sh.set4(CachedLiquidShader.U_SOLID, "uSolid", solidFaceScratch[0], solidFaceScratch[1], solidFaceScratch[2], 1f)
        sh.set3(CachedLiquidShader.U_SOLID_BG, "uSolidBg", solidBg.red, solidBg.green, solidBg.blue)
    }
}

private fun lodForRadius(r: Float): Float = if (r <= 0f) 0f else max(0f, log2(if (r < 2f) r * 0.5f + 1f else r))

/** 与 [LIQUID_FACE_AGSL] 中的 faceMatrix 等价，供纯色背景快路径直接计算面色 */
internal fun applyFaceMatrix(r: LiquidRecipe, c: Color, out: FloatArray) {
    var x0 = c.red
    var x1 = c.green
    var x2 = c.blue
    if (r.lumaComp > 0f) {
        val lum = 0.212646484375f * x0 + 0.71533203125f * x1 + 0.07220458984375f * x2
        val k = (1f - lum * r.lumaComp).coerceIn(0f, 1f)
        val sat = (1f - k) * 0.300048828125f + 1f
        val kl = k * lum
        x0 = kl + (k * x0 - kl) * sat
        x1 = kl + (k * x1 - kl) * sat
        x2 = kl + (k * x2 - kl) * sat
    }
    val m = r.face
    out[0] = x0 * m[0] + x1 * m[1] + x2 * m[2] + m[3]
    out[1] = x0 * m[4] + x1 * m[5] + x2 * m[6] + m[7]
    out[2] = x0 * m[8] + x1 * m[9] + x2 * m[10] + m[11]
}
