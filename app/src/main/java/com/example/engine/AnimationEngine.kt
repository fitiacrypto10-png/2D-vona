package com.example.engine

import com.example.model.BezierEasing
import com.example.model.EvaluatedLayerTransform
import com.example.model.Keyframe
import com.example.model.PartRole
import com.example.model.PhysicsConfig
import com.example.model.PuppetLayer
import com.example.model.RigBone
import com.example.model.SpringState
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class EvaluatedPose(
  val rotationDeg: Float,
  val offsetX: Float,
  val offsetY: Float,
  val scale: Float,
  val opacity: Float,
)

object AnimationEngine {

  /**
   * Evaluates interpolated pose for a single layer at a fractional frame using
   * each segment's Cubic Bezier easing curve.
   */
  fun evaluateTrackAtFrame(
    layer: PuppetLayer,
    keyframes: List<Keyframe>,
    frame: Float,
  ): EvaluatedPose {
    val track = keyframes.filter { it.layerId == layer.id }.sortedBy { it.frame }
    if (track.isEmpty()) {
      return EvaluatedPose(
        rotationDeg = layer.rotationDeg,
        offsetX = 0f,
        offsetY = 0f,
        scale = layer.scale,
        opacity = layer.opacity,
      )
    }
    if (frame <= track.first().frame) {
      val k = track.first()
      return EvaluatedPose(k.rotationDeg, k.offsetX, k.offsetY, k.scale, k.opacity)
    }
    if (frame >= track.last().frame) {
      val k = track.last()
      return EvaluatedPose(k.rotationDeg, k.offsetX, k.offsetY, k.scale, k.opacity)
    }

    var prev = track.first()
    var next = track.last()
    for (i in 0 until track.size - 1) {
      if (frame >= track[i].frame && frame <= track[i + 1].frame) {
        prev = track[i]
        next = track[i + 1]
        break
      }
    }
    val span = (next.frame - prev.frame).coerceAtLeast(1)
    val rawT = ((frame - prev.frame) / span.toFloat()).coerceIn(0f, 1f)
    val eased = next.easing.evaluate(rawT)

    return EvaluatedPose(
      rotationDeg = lerp(prev.rotationDeg, next.rotationDeg, eased),
      offsetX = lerp(prev.offsetX, next.offsetX, eased),
      offsetY = lerp(prev.offsetY, next.offsetY, eased),
      scale = lerp(prev.scale, next.scale, eased),
      opacity = lerp(prev.opacity, next.opacity, eased).coerceIn(0f, 1f),
    )
  }

  /**
   * Advances spring-damper physics one step:
   *   x'' = -k * (x - target) - c * x' + externalForce
   * Sub-stepped for numerical stability at any stiffness/damping combination.
   */
  fun stepPhysics(
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    springStates: MutableMap<String, SpringState>,
    frame: Float,
    fps: Int,
    dtSeconds: Float,
    timeSeconds: Float,
  ) {
    val subSteps = 3
    val subDt = (dtSeconds.coerceIn(0.001f, 0.05f)) / subSteps
    val k = physics.stiffness
    val c = physics.damping

    layers.forEach { layer ->
      val state = springStates.getOrPut(layer.id) { SpringState() }
      val pose = evaluateTrackAtFrame(layer, keyframes, frame)

      if (!physics.enabled || !layer.physicsEnabled || layer.role == PartRole.BACKGROUND) {
        state.angleDeg = pose.rotationDeg
        state.angleVel = 0f
        state.offsetX = pose.offsetX
        state.velX = 0f
        state.offsetY = pose.offsetY
        state.velY = 0f
        return@forEach
      }

      val weight = layer.springWeight.coerceIn(0.05f, 1.3f)
      val windForce =
        if (layer.role == PartRole.HAIR_FRONT || layer.role == PartRole.HAIR_BACK || layer.role == PartRole.HALO_ACCESSORY) {
          val gust =
            sin(timeSeconds * 1.65f + layer.zIndex * 0.65f) * 0.65f +
              sin(timeSeconds * 3.4f + layer.zIndex * 1.15f) * 0.35f * physics.windTurbulence
          physics.windVelocity * (0.28f + 0.48f * gust) * weight
        } else {
          0f
        }

      // Apply idle breathing on root torso (FK propagates cleanly to head & arms) and floating halo only
      val breathY =
        when (layer.role) {
          PartRole.TORSO_BODY -> sin(timeSeconds * 2.0f) * 2.4f * physics.idleBreathing
          PartRole.HALO_ACCESSORY -> sin(timeSeconds * 2.3f - 0.35f) * 3.2f * physics.idleBreathing
          else -> 0f
        }

      val haloSpin =
        if (layer.role == PartRole.HALO_ACCESSORY) {
          sin(timeSeconds * (physics.haloRotationSpeed / 14f)) * 4.5f
        } else {
          0f
        }

      val targetAngle = pose.rotationDeg + haloSpin + windForce * 0.14f
      // Keep attached joints locked horizontally onto their parent socket (no scalp/shoulder drift)
      val targetX =
        if (layer.role == PartRole.HALO_ACCESSORY) pose.offsetX + windForce * 0.12f
        else pose.offsetX
      val targetY = pose.offsetY + breathY

      val effectiveK = k / (0.72f + weight * 0.42f)
      val effectiveC = c * (0.92f + 0.12f * weight)

      repeat(subSteps) {
        val accelA = -effectiveK * (state.angleDeg - targetAngle) - effectiveC * state.angleVel
        state.angleVel += accelA * subDt
        state.angleDeg += state.angleVel * subDt

        val accelX = -effectiveK * (state.offsetX - targetX) - effectiveC * state.velX
        state.velX += accelX * subDt
        state.offsetX += state.velX * subDt

        val accelY = -effectiveK * (state.offsetY - targetY) - effectiveC * state.velY
        state.velY += accelY * subDt
        state.offsetY += state.velY * subDt
      }
      state.wavePhase = timeSeconds * 2.5f + layer.zIndex * 0.7f
    }
  }

  /**
   * Computes hierarchical Forward Kinematics world transforms for all layers,
   * combining keyframe poses, parent transforms, and spring-damper state.
   */
  fun computeWorldTransforms(
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    springStates: Map<String, SpringState>,
    frame: Float,
    timeSeconds: Float,
    usePhysics: Boolean,
  ): Map<String, EvaluatedLayerTransform> {
    val layerById = layers.associateBy { it.id }
    val resolved = HashMap<String, EvaluatedLayerTransform>(layers.size)

    fun resolve(layer: PuppetLayer, depth: Int): EvaluatedLayerTransform {
      resolved[layer.id]?.let { return it }
      if (depth > 12) {
        val fallback =
          EvaluatedLayerTransform(layer.id, layer.stageX, layer.stageY, layer.rotationDeg, layer.scale, layer.opacity, 0f, 0f)
        resolved[layer.id] = fallback
        return fallback
      }

      val pose = evaluateTrackAtFrame(layer, keyframes, frame)
      val spring = springStates[layer.id]

      val localRot = if (usePhysics && spring != null && layer.physicsEnabled) spring.angleDeg else pose.rotationDeg
      val localOffX = if (usePhysics && spring != null && layer.physicsEnabled) spring.offsetX else pose.offsetX
      val localOffY = if (usePhysics && spring != null && layer.physicsEnabled) spring.offsetY else pose.offsetY

      val parent = layer.parentLayerId?.let { layerById[it] }
      val sCurveAmp =
        if (layer.sCurveEnabled && physics.enabled) {
          ((2.2f + physics.windVelocity * 0.14f) * physics.sCurveFollowThrough * layer.springWeight)
            .coerceIn(0f, 9.5f)
        } else {
          0f
        }

      val result =
        if (parent != null) {
          val parentWorld = resolve(parent, depth + 1)
          val dx = (layer.stageX + localOffX) - parent.stageX
          val dy = (layer.stageY + localOffY) - parent.stageY
          val rad = (parentWorld.worldRotationDeg - parent.rotationDeg) * (PI / 180.0)
          val cosA = cos(rad).toFloat()
          val sinA = sin(rad).toFloat()
          val rx = (dx * cosA - dy * sinA) * parentWorld.worldScale
          val ry = (dx * sinA + dy * cosA) * parentWorld.worldScale

          EvaluatedLayerTransform(
            layerId = layer.id,
            worldX = parentWorld.worldX + rx,
            worldY = parentWorld.worldY + ry,
            worldRotationDeg = parentWorld.worldRotationDeg + (localRot - parent.rotationDeg),
            worldScale = pose.scale * parentWorld.worldScale,
            opacity = pose.opacity,
            sCurveAmplitude = sCurveAmp,
            wavePhase = spring?.wavePhase ?: (timeSeconds * 2.5f),
          )
        } else {
          EvaluatedLayerTransform(
            layerId = layer.id,
            worldX = layer.stageX + localOffX,
            worldY = layer.stageY + localOffY,
            worldRotationDeg = localRot,
            worldScale = pose.scale,
            opacity = pose.opacity,
            sCurveAmplitude = sCurveAmp,
            wavePhase = spring?.wavePhase ?: (timeSeconds * 2.5f),
          )
        }
      resolved[layer.id] = result
      return result
    }

    layers.forEach { resolve(it, 0) }
    return resolved
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

object AutoRigger {

  fun generateRig(layers: List<PuppetLayer>): List<RigBone> {
    val activeLayers = layers.filter { it.role != PartRole.BACKGROUND }
    val layerById = activeLayers.associateBy { it.id }
    val headLayer = activeLayers.firstOrNull { it.role == PartRole.HEAD_FACE }

    return activeLayers.map { layer ->
      val tailOffset = computeBoneVector(layer, headLayer)
      val headX = layer.stageX
      val headY = layer.stageY
      val tailX = headX + tailOffset.first
      val tailY = headY + tailOffset.second
      val parentBoneId =
        layer.parentLayerId?.let { pid ->
          if (layerById.containsKey(pid)) "bone_$pid" else null
        }
      val restAngle = atan2(tailY - headY, tailX - headX) * (180f / PI.toFloat())
      RigBone(
        id = "bone_${layer.id}",
        layerId = layer.id,
        parentBoneId = parentBoneId,
        name = layer.name,
        headX = headX,
        headY = headY,
        tailX = tailX,
        tailY = tailY,
        restAngleDeg = restAngle,
      )
    }
  }

  private fun computeBoneVector(layer: PuppetLayer, headLayer: PuppetLayer?): Pair<Float, Float> {
    if (layer.role == PartRole.TORSO_BODY && headLayer != null) {
      val dx = headLayer.stageX - layer.stageX
      val dy = headLayer.stageY - layer.stageY
      if (hypot(dx, dy) > 40f) return dx * 0.88f to dy * 0.88f
    }
    val bmp = layer.bitmap
    if (bmp != null && bmp.width >= 16 && bmp.height >= 16) {
      val w = bmp.width
      val h = bmp.height
      val stepX = maxOf(1, w / 28)
      val stepY = maxOf(1, h / 28)
      var sumX = 0.0
      var sumY = 0.0
      var count = 0L
      for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
          val a = (bmp.getPixel(x, y) ushr 24) and 0xFF
          if (a > 40) {
            sumX += x
            sumY += y
            count++
          }
        }
      }
      if (count >= 8L) {
        val cx = (sumX / count).toFloat()
        val cy = (sumY / count).toFloat()
        val px = layer.pivotX * w
        val py = layer.pivotY * h
        val dx = (cx - px) * layer.scale * 1.45f
        val dy = (cy - py) * layer.scale * 1.45f
        if (hypot(dx, dy) >= 28f) {
          return dx to dy
        }
      }
    }
    return defaultBoneVector(layer)
  }

  private fun hypot(dx: Float, dy: Float): Float = sqrt(dx * dx + dy * dy)

  private fun defaultBoneVector(layer: PuppetLayer): Pair<Float, Float> {
    val h = layer.height * layer.scale * 0.65f
    val w = layer.width * layer.scale * 0.65f
    return when (layer.role) {
      PartRole.TORSO_BODY -> 0f to -maxOf(160f, h * 0.65f)
      PartRole.PELVIS_LEGS -> 0f to maxOf(140f, h * 0.5f)
      PartRole.HEAD_FACE -> 0f to -maxOf(120f, h * 0.7f)
      PartRole.HAIR_FRONT -> 0f to maxOf(100f, h * 0.65f)
      PartRole.HAIR_BACK -> -14f to maxOf(220f, h * 0.72f)
      PartRole.ARM_LEFT -> -maxOf(110f, w * 0.6f) to -maxOf(90f, h * 0.45f)
      PartRole.ARM_RIGHT -> maxOf(60f, w * 0.4f) to -maxOf(160f, h * 0.65f)
      PartRole.HALO_ACCESSORY -> 95f to -18f
      else -> 0f to -90f
    }
  }

  fun createStarterKeyframes(layers: List<PuppetLayer>): List<Keyframe> {
    val frames = mutableListOf<Keyframe>()
    val halo = layers.firstOrNull { it.role == PartRole.HALO_ACCESSORY }
    val hairFront = layers.firstOrNull { it.role == PartRole.HAIR_FRONT }
    val head = layers.firstOrNull { it.role == PartRole.HEAD_FACE }
    val armLeft = layers.firstOrNull { it.role == PartRole.ARM_LEFT }
    val armRight = layers.firstOrNull { it.role == PartRole.ARM_RIGHT }
    val torso = layers.firstOrNull { it.role == PartRole.TORSO_BODY }
    val pelvis = layers.firstOrNull { it.role == PartRole.PELVIS_LEGS }
    val hairBack = layers.firstOrNull { it.role == PartRole.HAIR_BACK }

    torso?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_30", it.id, 30, rotationDeg = 0.9f, offsetY = -2.5f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_75", it.id, 75, rotationDeg = -0.6f, offsetY = 1.2f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
    }
    pelvis?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_60", it.id, 60, rotationDeg = -0.5f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
    }
    head?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = -0.8f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_40", it.id, 40, rotationDeg = 1.6f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_85", it.id, 85, rotationDeg = -1.2f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = -0.8f, easing = BezierEasing.EaseInOut)
    }
    armLeft?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_32", it.id, 32, rotationDeg = -2.4f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_78", it.id, 78, rotationDeg = 1.6f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
    }
    armRight?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_45", it.id, 45, rotationDeg = 2.2f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_92", it.id, 92, rotationDeg = -1.5f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
    }
    halo?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = -2.0f, offsetY = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_60", it.id, 60, rotationDeg = 2.5f, offsetY = -3.8f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = -2.0f, offsetY = 0f, easing = BezierEasing.EaseInOut)
    }
    hairFront?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_45", it.id, 45, rotationDeg = -1.6f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
    }
    hairBack?.let {
      frames += Keyframe("kf_${it.id}_0", it.id, 0, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
      frames += Keyframe("kf_${it.id}_55", it.id, 55, rotationDeg = 2.2f, easing = BezierEasing.FluidSCurve)
      frames += Keyframe("kf_${it.id}_120", it.id, 120, rotationDeg = 0f, easing = BezierEasing.EaseInOut)
    }
    return frames
  }
}
