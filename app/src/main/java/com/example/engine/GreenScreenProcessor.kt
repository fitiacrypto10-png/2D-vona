package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.example.model.PartRole
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object GreenScreenProcessor {

  fun loadBitmapFromUri(context: Context, uri: Uri, maxDimension: Int = 1400): Bitmap? {
    val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, optsBounds)
    }
    val w = optsBounds.outWidth
    val h = optsBounds.outHeight
    if (w <= 0 || h <= 0) return null

    var sample = 1
    while (w / sample > maxDimension || h / sample > maxDimension) {
      sample *= 2
    }
    val optsDecode =
      BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    return context.contentResolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, optsDecode)
    }
  }

  /**
   * Renders chroma-key solid green (#00FF00) transparent WITHOUT cropping the bitmap dimensions.
   * Also cleans green edge spill cleanly, while leaving already-transparent PNGs intact.
   */
  fun removeChromaKeyGreenBackground(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    if (w < 2 || h < 2) return source.copy(Bitmap.Config.ARGB_8888, false)

    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    // Sample border green pixels to tolerate minor compression shifts around #00FF00
    val borderGreens = ArrayList<Int>()
    val stepX = max(1, w / 24)
    val stepY = max(1, h / 24)
    for (x in 0 until w step stepX) {
      val top = pixels[x]
      val bot = pixels[(h - 1) * w + x]
      if (Color.alpha(top) > 120 && Color.green(top) - max(Color.red(top), Color.blue(top)) >= 36) {
        borderGreens.add(top)
      }
      if (Color.alpha(bot) > 120 && Color.green(bot) - max(Color.red(bot), Color.blue(bot)) >= 36) {
        borderGreens.add(bot)
      }
    }
    for (y in 0 until h step stepY) {
      val left = pixels[y * w]
      val right = pixels[y * w + (w - 1)]
      if (Color.alpha(left) > 120 && Color.green(left) - max(Color.red(left), Color.blue(left)) >= 36) {
        borderGreens.add(left)
      }
      if (Color.alpha(right) > 120 && Color.green(right) - max(Color.red(right), Color.blue(right)) >= 36) {
        borderGreens.add(right)
      }
    }

    // If PNG already has transparent borders and no chroma green borders, leave pixels untouched
    if (borderGreens.isEmpty()) {
      var hasAnyPureGreen = false
      for (i in pixels.indices step max(1, pixels.size / 1024)) {
        val p = pixels[i]
        if (Color.alpha(p) > 200 && Color.green(p) >= 210 && max(Color.red(p), Color.blue(p)) <= 70) {
          hasAnyPureGreen = true
          break
        }
      }
      if (!hasAnyPureGreen) {
        return source.copy(Bitmap.Config.ARGB_8888, false)
      }
    }

    val keyR = if (borderGreens.isNotEmpty()) borderGreens.map { Color.red(it) }.sorted()[borderGreens.size / 2] else 0
    val keyG = if (borderGreens.isNotEmpty()) borderGreens.map { Color.green(it) }.sorted()[borderGreens.size / 2] else 255
    val keyB = if (borderGreens.isNotEmpty()) borderGreens.map { Color.blue(it) }.sorted()[borderGreens.size / 2] else 0

    for (i in pixels.indices) {
      val p = pixels[i]
      val a = Color.alpha(p)
      if (a == 0) continue
      val r = Color.red(p)
      val g = Color.green(p)
      val b = Color.blue(p)
      val maxRB = max(r, b)
      val greenExcess = g - maxRB
      val dr = r - keyR
      val dg = g - keyG
      val db = b - keyB
      val keyDist = sqrt((dr * dr + dg * dg + db * db).toFloat())

      if (greenExcess >= 46 && keyDist < 150f) {
        pixels[i] = Color.TRANSPARENT
      } else if (greenExcess > 12 && keyDist < 180f) {
        val keepFactor = (1f - ((greenExcess - 12f) / 34f)).coerceIn(0f, 1f)
        val newA = (a * keepFactor).toInt().coerceIn(0, 255)
        val deSpillG = min(g, maxRB + ((g - maxRB) * 0.22f).toInt()).coerceIn(0, 255)
        pixels[i] = Color.argb(newA, r, deSpillG, b)
      }
    }

    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, w, 0, 0, w, h)
    }
  }

  /**
   * Aligns an uncropped full-frame transparent layer onto the exact same stage rectangle
   * as the original full character image without cropping any edges.
   */
  fun placeFullFrameOnStage(
    transparentBitmap: Bitmap,
    origWidth: Int,
    origHeight: Int,
  ): Bitmap {
    val safeW = origWidth.coerceAtLeast(1)
    val safeH = origHeight.coerceAtLeast(1)
    val fitScale = min(780f / safeW.toFloat(), 1000f / safeH.toFloat())
    val stageW = max(32, (safeW * fitScale).toInt())
    val stageH = max(32, (safeH * fitScale).toInt())

    val out = Bitmap.createBitmap(stageW, stageH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val srcAspect = transparentBitmap.width / transparentBitmap.height.coerceAtLeast(1).toFloat()
    val dstAspect = stageW / stageH.toFloat()

    val destRect =
      if (kotlin.math.abs(srcAspect - dstAspect) <= 0.08f) {
        RectF(0f, 0f, stageW.toFloat(), stageH.toFloat())
      } else {
        // Fit cleanly centered inside stage frame without cropping if model altered aspect ratio
        val scale = min(stageW / transparentBitmap.width.toFloat(), stageH / transparentBitmap.height.toFloat())
        val dw = transparentBitmap.width * scale
        val dh = transparentBitmap.height * scale
        val left = (stageW - dw) * 0.5f
        val top = (stageH - dh) * 0.5f
        RectF(left, top, left + dw, top + dh)
      }

    canvas.drawBitmap(
      transparentBitmap,
      null,
      destRect,
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
    )
    return out
  }

  /**
   * Computes stage anchor (stageX, stageY) for an uncropped full-frame layer centered at (500, 610)
   * so all parts align pixel-for-pixel at rest while pivoting around (pivotX, pivotY).
   */
  fun stagePositionForPivot(
    stageWidthPx: Int,
    stageHeightPx: Int,
    pivotX: Float,
    pivotY: Float,
  ): Pair<Float, Float> {
    val sx = 500f + (pivotX - 0.5f) * stageWidthPx
    val sy = 610f + (pivotY - 0.5f) * stageHeightPx
    return sx to sy
  }

  fun defaultParentFor(role: PartRole): String? =
    when (role) {
      PartRole.HALO_ACCESSORY -> "layer_head_face"
      PartRole.HAIR_FRONT -> "layer_head_face"
      PartRole.HAIR_BACK -> "layer_head_face"
      PartRole.HEAD_FACE -> "layer_torso_body"
      PartRole.ARM_LEFT -> "layer_torso_body"
      PartRole.ARM_RIGHT -> "layer_torso_body"
      PartRole.PELVIS_LEGS -> "layer_torso_body"
      PartRole.TORSO_BODY -> null
      PartRole.BACKGROUND -> null
      PartRole.CUSTOM -> "layer_torso_body"
    }
}
