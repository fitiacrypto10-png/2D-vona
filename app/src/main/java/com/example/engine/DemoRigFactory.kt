package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.PartRole
import com.example.model.PuppetLayer

object DemoRigFactory {

  /**
   * Builds a stylized launch puppet so bones, timeline, spring physics, and exports can be
   * previewed immediately before importing a character image.
   */
  fun createDemoPuppetLayers(): List<PuppetLayer> {
    return listOf(
      PuppetLayer(
        id = "layer_halo_accessory",
        name = PartRole.HALO_ACCESSORY.defaultLayerName,
        role = PartRole.HALO_ACCESSORY,
        zIndex = 9,
        pivotX = 0.5f,
        pivotY = 0.5f,
        stageX = 545f,
        stageY = 175f,
        parentLayerId = "layer_head_face",
        physicsEnabled = true,
        springWeight = 0.75f,
        sCurveEnabled = false,
        bitmap = createHaloBitmap(),
      ),
      PuppetLayer(
        id = "layer_hair_front",
        name = PartRole.HAIR_FRONT.defaultLayerName,
        role = PartRole.HAIR_FRONT,
        zIndex = 8,
        pivotX = 0.5f,
        pivotY = 0.20f,
        stageX = 500f,
        stageY = 275f,
        parentLayerId = "layer_head_face",
        physicsEnabled = true,
        springWeight = 1.25f,
        sCurveEnabled = true,
        bitmap = createFrontHairBitmap(),
      ),
      PuppetLayer(
        id = "layer_head_face",
        name = PartRole.HEAD_FACE.defaultLayerName,
        role = PartRole.HEAD_FACE,
        zIndex = 7,
        pivotX = 0.5f,
        pivotY = 0.88f,
        stageX = 500f,
        stageY = 435f,
        parentLayerId = "layer_torso_body",
        physicsEnabled = true,
        springWeight = 0.35f,
        bitmap = createHeadFaceBitmap(),
      ),
      PuppetLayer(
        id = "layer_arm_left",
        name = PartRole.ARM_LEFT.defaultLayerName,
        role = PartRole.ARM_LEFT,
        zIndex = 6,
        pivotX = 0.82f,
        pivotY = 0.78f,
        stageX = 415f,
        stageY = 510f,
        parentLayerId = "layer_torso_body",
        physicsEnabled = true,
        springWeight = 0.5f,
        bitmap = createLeftSaluteArmBitmap(),
      ),
      PuppetLayer(
        id = "layer_arm_right",
        name = PartRole.ARM_RIGHT.defaultLayerName,
        role = PartRole.ARM_RIGHT,
        zIndex = 5,
        pivotX = 0.25f,
        pivotY = 0.88f,
        stageX = 588f,
        stageY = 508f,
        parentLayerId = "layer_torso_body",
        physicsEnabled = true,
        springWeight = 0.55f,
        bitmap = createRightRaisedArmBitmap(),
      ),
      PuppetLayer(
        id = "layer_torso_body",
        name = PartRole.TORSO_BODY.defaultLayerName,
        role = PartRole.TORSO_BODY,
        zIndex = 4,
        pivotX = 0.5f,
        pivotY = 0.82f,
        stageX = 500f,
        stageY = 820f,
        parentLayerId = null,
        physicsEnabled = true,
        springWeight = 0.15f,
        bitmap = createTorsoBitmap(),
      ),
      PuppetLayer(
        id = "layer_pelvis_legs",
        name = PartRole.PELVIS_LEGS.defaultLayerName,
        role = PartRole.PELVIS_LEGS,
        zIndex = 3,
        pivotX = 0.5f,
        pivotY = 0.12f,
        stageX = 500f,
        stageY = 820f,
        parentLayerId = "layer_torso_body",
        physicsEnabled = true,
        springWeight = 0.18f,
        bitmap = createPelvisLegsBitmap(),
      ),
      PuppetLayer(
        id = "layer_hair_back",
        name = PartRole.HAIR_BACK.defaultLayerName,
        role = PartRole.HAIR_BACK,
        zIndex = 2,
        pivotX = 0.5f,
        pivotY = 0.15f,
        stageX = 495f,
        stageY = 345f,
        parentLayerId = "layer_head_face",
        physicsEnabled = true,
        springWeight = 1.45f,
        sCurveEnabled = true,
        bitmap = createBackHairBitmap(),
      ),
      PuppetLayer(
        id = "layer_background",
        name = PartRole.BACKGROUND.defaultLayerName,
        role = PartRole.BACKGROUND,
        zIndex = 1,
        stageX = 500f,
        stageY = 600f,
        physicsEnabled = false,
        sCurveEnabled = false,
        bitmap = createHalftoneBackdropBitmap(),
      ),
    ).sortedByDescending { it.zIndex }
  }

  private fun createHalftoneBackdropBitmap(): Bitmap {
    val w = 720
    val h = 1040
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#E6ECF4"),
            Shader.TileMode.CLAMP,
          )
      }
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 56, 189, 248) }
    for (y in 40 until h step 28) {
      val radius = (1.1f + (y / h.toFloat()) * 2.2f)
      for (x in 30 until w step 28) {
        c.drawCircle(x.toFloat(), y.toFloat(), radius, dotPaint)
      }
    }
    return bmp
  }

  private fun createHaloBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(260, 120, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val glow =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(72, 244, 63, 94)
        style = Paint.Style.STROKE
        strokeWidth = 14f
      }
    val outer =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#991B1B")
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
      }
    val inner =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F43F5E")
        style = Paint.Style.STROKE
        strokeWidth = 3f
      }
    c.save()
    c.rotate(14f, 130f, 60f)
    val oval = RectF(28f, 34f, 232f, 86f)
    c.drawOval(oval, glow)
    c.drawOval(oval, outer)
    c.drawOval(RectF(56f, 44f, 204f, 76f), inner)
    c.drawLine(90f, 60f, 170f, 60f, inner)
    c.restore()
    return bmp
  }

  private fun createHeadFaceBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(240, 260, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val skinPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          RadialGradient(
            120f,
            115f,
            110f,
            Color.parseColor("#FFF6F2"),
            Color.parseColor("#F5DCD4"),
            Shader.TileMode.CLAMP,
          )
      }
    val outline =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
      }
    val neckPath =
      Path().apply {
        moveTo(92f, 185f)
        lineTo(148f, 185f)
        lineTo(156f, 248f)
        lineTo(84f, 248f)
        close()
      }
    c.drawPath(neckPath, skinPaint)
    c.drawPath(neckPath, outline)

    val headPath =
      Path().apply {
        moveTo(52f, 96f)
        cubicTo(52f, 24f, 188f, 24f, 188f, 96f)
        cubicTo(188f, 152f, 154f, 198f, 120f, 204f)
        cubicTo(86f, 198f, 52f, 152f, 52f, 96f)
        close()
      }
    c.drawPath(headPath, skinPaint)
    c.drawPath(headPath, outline)

    val eyeWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val iris = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E11D48") }
    val pupil = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    val lash =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
      }
    listOf(84f, 156f).forEach { ex ->
      c.drawOval(RectF(ex - 16f, 114f, ex + 16f, 134f), eyeWhite)
      c.drawCircle(ex, 124f, 8.5f, iris)
      c.drawCircle(ex, 124f, 4f, pupil)
      c.drawCircle(ex - 3f, 120f, 2.2f, eyeWhite)
      c.drawArc(RectF(ex - 18f, 110f, ex + 18f, 128f), 195f, 150f, false, lash)
    }
    val lipPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FB7185")
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        strokeCap = Paint.Cap.ROUND
      }
    c.drawArc(RectF(110f, 166f, 130f, 176f), 15f, 150f, false, lipPaint)
    return bmp
  }

  private fun createFrontHairBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(270, 280, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val hairFill =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            20f,
            0f,
            240f,
            260f,
            Color.parseColor("#11151C"),
            Color.parseColor("#2E3746"),
            Shader.TileMode.CLAMP,
          )
      }
    val edgeStroke =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B0E14")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
      }
    val bangs =
      Path().apply {
        moveTo(32f, 88f)
        cubicTo(46f, 10f, 224f, 10f, 238f, 88f)
        lineTo(252f, 248f)
        quadTo(222f, 224f, 210f, 128f)
        lineTo(192f, 144f)
        lineTo(176f, 92f)
        lineTo(156f, 136f)
        lineTo(136f, 90f)
        lineTo(118f, 138f)
        lineTo(96f, 92f)
        lineTo(78f, 142f)
        lineTo(60f, 126f)
        quadTo(48f, 224f, 18f, 248f)
        close()
      }
    c.drawPath(bangs, hairFill)
    c.drawPath(bangs, edgeStroke)
    return bmp
  }

  private fun createBackHairBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(440, 560, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val hairGrad =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            120f,
            0f,
            300f,
            540f,
            Color.parseColor("#11141C"),
            Color.parseColor("#7C8798"),
            Shader.TileMode.CLAMP,
          )
      }
    val outline =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B0E14")
        style = Paint.Style.STROKE
        strokeWidth = 2.8f
      }
    val flowing =
      Path().apply {
        moveTo(132f, 24f)
        cubicTo(205f, 8f, 260f, 10f, 312f, 40f)
        cubicTo(360f, 180f, 336f, 370f, 372f, 504f)
        quadTo(308f, 444f, 274f, 534f)
        quadTo(222f, 456f, 184f, 540f)
        quadTo(146f, 462f, 74f, 520f)
        cubicTo(20f, 380f, 56f, 186f, 132f, 24f)
        close()
      }
    c.drawPath(flowing, hairGrad)
    c.drawPath(flowing, outline)
    return bmp
  }

  private fun createTorsoBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(270, 400, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val suitPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            40f,
            0f,
            230f,
            380f,
            Color.parseColor("#232834"),
            Color.parseColor("#0F1218"),
            Shader.TileMode.CLAMP,
          )
      }
    val ribSeam =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        style = Paint.Style.STROKE
        strokeWidth = 2.4f
      }
    val bodyPath =
      Path().apply {
        moveTo(108f, 12f)
        lineTo(162f, 12f)
        lineTo(176f, 56f)
        quadTo(234f, 70f, 234f, 122f)
        cubicTo(236f, 184f, 190f, 232f, 192f, 286f)
        lineTo(206f, 378f)
        quadTo(135f, 392f, 64f, 378f)
        lineTo(78f, 286f)
        cubicTo(80f, 232f, 34f, 184f, 36f, 122f)
        quadTo(36f, 70f, 94f, 56f)
        close()
      }
    c.drawPath(bodyPath, suitPaint)
    c.drawPath(bodyPath, ribSeam)
    return bmp
  }

  private fun createPelvisLegsBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(220, 260, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val suitPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            40f,
            0f,
            180f,
            240f,
            Color.parseColor("#1D222D"),
            Color.parseColor("#0B0E14"),
            Shader.TileMode.CLAMP,
          )
      }
    val seam =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
      }
    val pelvisPath =
      Path().apply {
        moveTo(46f, 12f)
        lineTo(174f, 12f)
        lineTo(186f, 90f)
        lineTo(170f, 248f)
        lineTo(128f, 248f)
        lineTo(110f, 118f)
        lineTo(92f, 248f)
        lineTo(50f, 248f)
        lineTo(34f, 90f)
        close()
      }
    c.drawPath(pelvisPath, suitPaint)
    c.drawPath(pelvisPath, seam)
    return bmp
  }

  private fun createLeftSaluteArmBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(270, 270, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val sleeve =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B2029")
        style = Paint.Style.STROKE
        strokeWidth = 34f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }
    val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF2EC") }
    val armPath =
      Path().apply {
        moveTo(222f, 212f)
        lineTo(58f, 132f)
        lineTo(154f, 46f)
      }
    c.drawPath(armPath, sleeve)
    c.drawOval(RectF(146f, 26f, 210f, 56f), hand)
    return bmp
  }

  private fun createRightRaisedArmBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(160, 350, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val sleeve =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#191E27")
        style = Paint.Style.STROKE
        strokeWidth = 32f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }
    val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF2EC") }
    val armPath =
      Path().apply {
        moveTo(40f, 308f)
        lineTo(78f, 172f)
        lineTo(110f, 40f)
      }
    c.drawPath(armPath, sleeve)
    c.drawOval(RectF(94f, 12f, 128f, 52f), hand)
    return bmp
  }
}
