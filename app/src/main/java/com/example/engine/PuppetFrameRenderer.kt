package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import com.example.model.EvaluatedLayerTransform
import com.example.model.PuppetLayer
import com.example.model.STAGE_HEIGHT
import com.example.model.STAGE_WIDTH
import kotlin.math.sin

object PuppetFrameRenderer {

  private const val MESH_COLS = 4
  private const val MESH_ROWS = 10
  private val reusableMeshVerts = FloatArray((MESH_COLS + 1) * (MESH_ROWS + 1) * 2)
  private val reusableMatrix = Matrix()

  private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val onionPrevFilter =
    ColorMatrixColorFilter(
      ColorMatrix(
        floatArrayOf(
          0.96f, 0f, 0f, 0f, 0f,
          0f, 0.25f, 0f, 0f, 0f,
          0f, 0f, 0.37f, 0f, 0f,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    )
  private val onionNextFilter =
    ColorMatrixColorFilter(
      ColorMatrix(
        floatArrayOf(
          0.22f, 0f, 0f, 0f, 0f,
          0f, 0.74f, 0f, 0f, 0f,
          0f, 0f, 0.97f, 0f, 0f,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    )

  /**
   * Renders all visible puppet layers sorted by ascending zIndex onto [canvas].
   * Uses pre-allocated buffers for zero-GC 60fps rendering.
   */
  fun renderStage(
    canvas: Canvas,
    layers: List<PuppetLayer>,
    transforms: Map<String, EvaluatedLayerTransform>,
    soloLayerId: String? = null,
    alphaMultiplier: Float = 1f,
    onionTintMode: Int = 0, // 0 = normal, -1 = prev crimson, 1 = next cyan
  ) {
    basePaint.colorFilter =
      when (onionTintMode) {
        -1 -> onionPrevFilter
        1 -> onionNextFilter
        else -> null
      }

    val sorted = layers.sortedBy { it.zIndex }
    for (i in sorted.indices) {
      val layer = sorted[i]
      if (!layer.visible) continue
      if (soloLayerId != null && layer.id != soloLayerId) continue
      val bmp = layer.bitmap ?: continue
      val tr = transforms[layer.id] ?: continue

      val alphaInt = ((tr.opacity * alphaMultiplier).coerceIn(0f, 1f) * 255f).toInt()
      if (alphaInt <= 0) continue
      basePaint.alpha = alphaInt

      drawLayerWithTransform(canvas, layer, bmp, tr, basePaint)
    }
    basePaint.colorFilter = null
    basePaint.alpha = 255
  }

  private fun drawLayerWithTransform(
    canvas: Canvas,
    layer: PuppetLayer,
    bmp: Bitmap,
    tr: EvaluatedLayerTransform,
    paint: Paint,
  ) {
    val px = layer.pivotX * bmp.width
    val py = layer.pivotY * bmp.height

    reusableMatrix.reset()
    reusableMatrix.postTranslate(-px, -py)
    reusableMatrix.postScale(tr.worldScale, tr.worldScale)
    reusableMatrix.postRotate(tr.worldRotationDeg)
    reusableMatrix.postTranslate(tr.worldX, tr.worldY)

    canvas.save()
    canvas.concat(reusableMatrix)

    if (layer.sCurveEnabled && tr.sCurveAmplitude > 0.25f) {
      drawSCurveMesh(canvas, bmp, py, tr.sCurveAmplitude, tr.wavePhase, paint)
    } else {
      canvas.drawBitmap(bmp, 0f, 0f, paint)
    }

    canvas.restore()
  }

  private fun drawSCurveMesh(
    canvas: Canvas,
    bmp: Bitmap,
    pivotY: Float,
    amplitude: Float,
    phase: Float,
    paint: Paint,
  ) {
    val w = bmp.width.toFloat()
    val h = bmp.height.toFloat()
    val hSafe = h.coerceAtLeast(1f)

    var idx = 0
    for (r in 0..MESH_ROWS) {
      val vNorm = r / MESH_ROWS.toFloat()
      val y = vNorm * h
      val distNorm = ((y - pivotY) / hSafe).coerceIn(0f, 1f)
      val wave = sin(phase - vNorm * 3.8f) * amplitude * (distNorm * distNorm * 1.2f)
      for (c in 0..MESH_COLS) {
        val uNorm = c / MESH_COLS.toFloat()
        reusableMeshVerts[idx++] = uNorm * w + wave
        reusableMeshVerts[idx++] = y
      }
    }
    canvas.drawBitmapMesh(bmp, MESH_COLS, MESH_ROWS, reusableMeshVerts, 0, null, 0, paint)
  }

  fun renderToBitmap(
    width: Int,
    height: Int,
    layers: List<PuppetLayer>,
    transforms: Map<String, EvaluatedLayerTransform>,
    backgroundColor: Int? = null,
  ): Bitmap {
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    if (backgroundColor != null) {
      canvas.drawColor(backgroundColor)
    }
    canvas.scale(width / STAGE_WIDTH, height / STAGE_HEIGHT)
    renderStage(canvas, layers, transforms)
    return out
  }
}
