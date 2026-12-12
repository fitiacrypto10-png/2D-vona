package com.example

import com.example.engine.AnimationEngine
import com.example.engine.AutoRigger
import com.example.model.BezierEasing
import com.example.model.Keyframe
import com.example.model.PartRole
import com.example.model.PhysicsPreset
import com.example.model.PuppetLayer
import com.example.model.SpringState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationPhysicsUnitTest {

  @Test
  fun bezierEasingEndpointsAndMonotonicity() {
    val curve = BezierEasing.FluidSCurve
    assertEquals(0f, curve.evaluate(0f), 0.001f)
    assertEquals(1f, curve.evaluate(1f), 0.001f)
    val mid = curve.evaluate(0.5f)
    assertTrue("Expected fluid curve midpoint > 0.5, got $mid", mid > 0.5f)
  }

  @Test
  fun springDamperPhysicsConvergesWithoutExplosion() {
    val layers =
      listOf(
        PuppetLayer(
          id = "layer_hair_back",
          name = "Hair_Back_Flowing",
          role = PartRole.HAIR_BACK,
          zIndex = 2,
          parentLayerId = null,
          physicsEnabled = true,
          springWeight = 1.5f,
          sCurveEnabled = true,
        )
      )
    val kfs = listOf(Keyframe("k1", "layer_hair_back", 0, rotationDeg = 15f))
    val states = mutableMapOf<String, SpringState>()
    val physics = PhysicsPreset.LOSYASH_SPRING.config.copy(windVelocity = 0f, idleBreathing = 0f)

    repeat(120) { step ->
      AnimationEngine.stepPhysics(
        layers = layers,
        keyframes = kfs,
        physics = physics,
        springStates = states,
        frame = 0f,
        fps = 60,
        dtSeconds = 1f / 60f,
        timeSeconds = step / 60f,
      )
    }

    val finalState = states.getValue("layer_hair_back")
    assertEquals(15f, finalState.angleDeg, 0.5f)
    assertTrue(finalState.angleDeg.isFinite())
  }

  @Test
  fun autoRiggerBuildsParentChildHierarchy() {
    val layers =
      listOf(
        PuppetLayer("layer_torso_body", "Torso", PartRole.TORSO_BODY, 3, parentLayerId = null),
        PuppetLayer("layer_head_face", "Head", PartRole.HEAD_FACE, 6, parentLayerId = "layer_torso_body"),
        PuppetLayer("layer_hair_front", "FrontHair", PartRole.HAIR_FRONT, 7, parentLayerId = "layer_head_face"),
      )
    val bones = AutoRigger.generateRig(layers)
    assertEquals(3, bones.size)
    val hairBone = bones.first { it.layerId == "layer_hair_front" }
    assertEquals("bone_layer_head_face", hairBone.parentBoneId)
  }
}
