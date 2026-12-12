package com.example.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

const val STAGE_WIDTH = 1000f
const val STAGE_HEIGHT = 1200f

enum class StudioTab(val label: String) {
  IMPORT("Import"),
  CUTOUT("Cut-out & Decompose"),
  RIG("Rig Puppet"),
  ANIMATE("Animate"),
  PHYSICS("Physics & Springs"),
  EXPORT("Export"),
}

enum class InspectorDockTab(val label: String) {
  TIMELINE("Timeline"),
  LAYERS("Layers"),
  PHYSICS("Physics"),
  PARTS("Parts Grid"),
  CUTOUT("Cut-out"),
}

enum class PartRole(
  val defaultLayerName: String,
  val displayLabel: String,
  val aiPromptPartName: String,
  val defaultPivotX: Float,
  val defaultPivotY: Float,
  val defaultStageX: Float,
  val defaultStageY: Float,
  val defaultZIndex: Int,
  val defaultSpringWeight: Float,
  val defaultSCurve: Boolean,
) {
  HALO_ACCESSORY(
    defaultLayerName = "Halo_Ring_Rot",
    displayLabel = "Halo",
    aiPromptPartName = "halo",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.22f,
    defaultStageX = 560f,
    defaultStageY = 175f,
    defaultZIndex = 9,
    defaultSpringWeight = 0.75f,
    defaultSCurve = false,
  ),
  HAIR_FRONT(
    defaultLayerName = "Hair_Front_Strands",
    displayLabel = "Cheveux avant",
    aiPromptPartName = "cheveux avant",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.24f,
    defaultStageX = 500f,
    defaultStageY = 305f,
    defaultZIndex = 8,
    defaultSpringWeight = 1.25f,
    defaultSCurve = true,
  ),
  HEAD_FACE(
    defaultLayerName = "Face_Head_Expression",
    displayLabel = "Visage et cou",
    aiPromptPartName = "visage et cou",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.38f,
    defaultStageX = 500f,
    defaultStageY = 420f,
    defaultZIndex = 7,
    defaultSpringWeight = 0.35f,
    defaultSCurve = false,
  ),
  ARM_LEFT(
    defaultLayerName = "Arm_Left_Salute",
    displayLabel = "Bras gauche",
    aiPromptPartName = "bras gauche",
    defaultPivotX = 0.38f,
    defaultPivotY = 0.42f,
    defaultStageX = 418f,
    defaultStageY = 505f,
    defaultZIndex = 6,
    defaultSpringWeight = 0.55f,
    defaultSCurve = false,
  ),
  ARM_RIGHT(
    defaultLayerName = "Arm_Right_Raised",
    displayLabel = "Bras droit",
    aiPromptPartName = "bras droit",
    defaultPivotX = 0.62f,
    defaultPivotY = 0.42f,
    defaultStageX = 588f,
    defaultStageY = 505f,
    defaultZIndex = 5,
    defaultSpringWeight = 0.55f,
    defaultSCurve = false,
  ),
  TORSO_BODY(
    defaultLayerName = "Torso_Body_Upper",
    displayLabel = "Torse habillé",
    aiPromptPartName = "torse habillé",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.58f,
    defaultStageX = 500f,
    defaultStageY = 795f,
    defaultZIndex = 4,
    defaultSpringWeight = 0.15f,
    defaultSCurve = false,
  ),
  PELVIS_LEGS(
    defaultLayerName = "Pelvis_Legs_Lower",
    displayLabel = "Bassin et jambes habillés",
    aiPromptPartName = "bassin et jambes habillés",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.62f,
    defaultStageX = 500f,
    defaultStageY = 860f,
    defaultZIndex = 3,
    defaultSpringWeight = 0.18f,
    defaultSCurve = false,
  ),
  HAIR_BACK(
    defaultLayerName = "Hair_Back_Flowing",
    displayLabel = "Cheveux arrière",
    aiPromptPartName = "cheveux arrière",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.24f,
    defaultStageX = 495f,
    defaultStageY = 350f,
    defaultZIndex = 2,
    defaultSpringWeight = 1.55f,
    defaultSCurve = true,
  ),
  BACKGROUND(
    defaultLayerName = "Background_Halftone",
    displayLabel = "Background / FX",
    aiPromptPartName = "arrière-plan",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.5f,
    defaultStageX = 500f,
    defaultStageY = 600f,
    defaultZIndex = 1,
    defaultSpringWeight = 0.0f,
    defaultSCurve = false,
  ),
  CUSTOM(
    defaultLayerName = "Custom_Part",
    displayLabel = "Custom Part",
    aiPromptPartName = "pièce personnalisée",
    defaultPivotX = 0.5f,
    defaultPivotY = 0.5f,
    defaultStageX = 500f,
    defaultStageY = 600f,
    defaultZIndex = 10,
    defaultSpringWeight = 0.8f,
    defaultSCurve = false,
  ),
}

val AI_DECOMPOSE_ROLES: List<PartRole> =
  listOf(
    PartRole.HAIR_FRONT,
    PartRole.HAIR_BACK,
    PartRole.HEAD_FACE,
    PartRole.TORSO_BODY,
    PartRole.ARM_LEFT,
    PartRole.ARM_RIGHT,
    PartRole.PELVIS_LEGS,
    PartRole.HALO_ACCESSORY,
  )

@Immutable
data class BezierEasing(
  val p1x: Float = 0.42f,
  val p1y: Float = 0.0f,
  val p2x: Float = 0.58f,
  val p2y: Float = 1.0f,
) {
  fun evaluate(t: Float): Float {
    val clampedT = t.coerceIn(0f, 1f)
    if (clampedT <= 0f) return 0f
    if (clampedT >= 1f) return 1f
    // Binary search for u such that bezierX(u) == clampedT
    var low = 0f
    var high = 1f
    var u = clampedT
    for (i in 0 until 14) {
      u = (low + high) * 0.5f
      val x = sampleCubic(p1x, p2x, u)
      if (x < clampedT) low = u else high = u
    }
    return sampleCubic(p1y, p2y, u)
  }

  private fun sampleCubic(c1: Float, c2: Float, u: Float): Float {
    val inv = 1f - u
    return 3f * inv * inv * u * c1 + 3f * inv * u * u * c2 + u * u * u
  }

  companion object {
    val Linear = BezierEasing(0.0f, 0.0f, 1.0f, 1.0f)
    val EaseInOut = BezierEasing(0.42f, 0.0f, 0.58f, 1.0f)
    val FluidSCurve = BezierEasing(0.25f, 0.9f, 0.35f, 1.0f)
    val OvershootSpring = BezierEasing(0.34f, 1.45f, 0.64f, 1.0f)
  }
}

@Immutable
data class PuppetLayer(
  val id: String,
  val name: String,
  val role: PartRole,
  val zIndex: Int,
  val visible: Boolean = true,
  val locked: Boolean = false,
  val opacity: Float = 1f,
  val pivotX: Float = role.defaultPivotX,
  val pivotY: Float = role.defaultPivotY,
  val stageX: Float = role.defaultStageX,
  val stageY: Float = role.defaultStageY,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val parentLayerId: String? = null,
  val physicsEnabled: Boolean = role != PartRole.BACKGROUND,
  val springWeight: Float = role.defaultSpringWeight,
  val sCurveEnabled: Boolean = role.defaultSCurve,
  val aiValidated: Boolean = false,
  val bitmap: Bitmap? = null,
) {
  val width: Int
    get() = bitmap?.width ?: 120

  val height: Int
    get() = bitmap?.height ?: 120
}

@Immutable
data class RigBone(
  val id: String,
  val layerId: String,
  val parentBoneId: String?,
  val name: String,
  val headX: Float,
  val headY: Float,
  val tailX: Float,
  val tailY: Float,
  val restAngleDeg: Float = 0f,
)

@Immutable
data class Keyframe(
  val id: String,
  val layerId: String,
  val frame: Int,
  val rotationDeg: Float = 0f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val scale: Float = 1f,
  val opacity: Float = 1f,
  val easing: BezierEasing = BezierEasing.FluidSCurve,
)

@Immutable
data class PhysicsConfig(
  val enabled: Boolean = true,
  val stiffness: Float = 120f,
  val damping: Float = 17.5f,
  val windVelocity: Float = 10f,
  val windTurbulence: Float = 0.25f,
  val idleBreathing: Float = 0.42f,
  val haloRotationSpeed: Float = 16f,
  val sCurveFollowThrough: Float = 0.45f,
  val activePreset: String = "Losyash Spring",
)

enum class PhysicsPreset(
  val title: String,
  val config: PhysicsConfig,
) {
  LOSYASH_SPRING(
    "Losyash Spring",
    PhysicsConfig(
      enabled = true,
      stiffness = 120f,
      damping = 17.5f,
      windVelocity = 10f,
      windTurbulence = 0.25f,
      idleBreathing = 0.42f,
      haloRotationSpeed = 16f,
      sCurveFollowThrough = 0.45f,
      activePreset = "Losyash Spring",
    ),
  ),
  FLUID_S_CURVE(
    "Fluid S-Curve",
    PhysicsConfig(
      enabled = true,
      stiffness = 95f,
      damping = 14.5f,
      windVelocity = 16f,
      windTurbulence = 0.35f,
      idleBreathing = 0.50f,
      haloRotationSpeed = 14f,
      sCurveFollowThrough = 0.68f,
      activePreset = "Fluid S-Curve",
    ),
  ),
  IDLE_BREATHING(
    "Idle Breathing",
    PhysicsConfig(
      enabled = true,
      stiffness = 140f,
      damping = 21f,
      windVelocity = 4f,
      windTurbulence = 0.12f,
      idleBreathing = 0.62f,
      haloRotationSpeed = 10f,
      sCurveFollowThrough = 0.25f,
      activePreset = "Idle Breathing",
    ),
  ),
  WINDY_HAIR(
    "Wind Gusts",
    PhysicsConfig(
      enabled = true,
      stiffness = 105f,
      damping = 13.5f,
      windVelocity = 34f,
      windTurbulence = 0.65f,
      idleBreathing = 0.38f,
      haloRotationSpeed = 24f,
      sCurveFollowThrough = 0.72f,
      activePreset = "Wind Gusts",
    ),
  ),
  ZERO_G_FLOAT(
    "Zero-G Float",
    PhysicsConfig(
      enabled = true,
      stiffness = 62f,
      damping = 11f,
      windVelocity = 11f,
      windTurbulence = 0.45f,
      idleBreathing = 0.58f,
      haloRotationSpeed = 10f,
      sCurveFollowThrough = 0.62f,
      activePreset = "Zero-G Float",
    ),
  ),
}

data class SpringState(
  var angleDeg: Float = 0f,
  var angleVel: Float = 0f,
  var offsetX: Float = 0f,
  var velX: Float = 0f,
  var offsetY: Float = 0f,
  var velY: Float = 0f,
  var wavePhase: Float = 0f,
)

@Immutable
data class EvaluatedLayerTransform(
  val layerId: String,
  val worldX: Float,
  val worldY: Float,
  val worldRotationDeg: Float,
  val worldScale: Float,
  val opacity: Float,
  val sCurveAmplitude: Float,
  val wavePhase: Float,
)

@Immutable
data class StageDisplayOptions(
  val showGrid: Boolean = true,
  val showBones: Boolean = true,
  val showMeshWarp: Boolean = false,
  val showTrajectoryArcs: Boolean = true,
  val showOnionSkin: Boolean = false,
  val autoKey: Boolean = true,
  val loopPlayback: Boolean = true,
  val zoom: Float = 1f,
  val panX: Float = 0f,
  val panY: Float = 0f,
  val soloLayerId: String? = null,
)

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
  PNG_ZIP("PNG Sequence (ZIP)", "zip", "application/zip"),
  GIF("Animated GIF", "gif", "image/gif"),
  MP4("MP4 Video (H.264)", "mp4", "video/mp4"),
  SPRITE_SHEET("Sprite Sheet PNG", "png", "image/png"),
  PROJECT_JSON("JSON Project", "json", "application/json"),
}

data class StudioSnapshot(
  val layers: List<PuppetLayer>,
  val bones: List<RigBone>,
  val keyframes: List<Keyframe>,
  val physicsConfig: PhysicsConfig,
)
