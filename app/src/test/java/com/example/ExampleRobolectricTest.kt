package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.ai.NanoBananaAiEngine
import com.example.engine.DemoRigFactory
import com.example.engine.GreenScreenProcessor
import com.example.model.AI_DECOMPOSE_ROLES
import com.example.model.PartRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("KineCut Studio", appName)
  }

  @Test
  fun `green screen removal preserves full dimensions without cropping`() {
    val src = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.rgb(0, 255, 0))
    for (y in 100 until 240) {
      for (x in 110 until 210) {
        src.setPixel(x, y, Color.rgb(220, 45, 70))
      }
    }

    val transparent = GreenScreenProcessor.removeChromaKeyGreenBackground(src)
    assertEquals(320, transparent.width)
    assertEquals(480, transparent.height)
    assertEquals(0, Color.alpha(transparent.getPixel(5, 5)))
    assertEquals(255, Color.alpha(transparent.getPixel(160, 170)))

    val staged = GreenScreenProcessor.placeFullFrameOnStage(transparent, 320, 480)
    val (sx, sy) =
      GreenScreenProcessor.stagePositionForPivot(
        staged.width,
        staged.height,
        PartRole.TORSO_BODY.defaultPivotX,
        PartRole.TORSO_BODY.defaultPivotY,
      )
    assertTrue(sx in 100f..900f)
    assertTrue(sy in 100f..1100f)
  }

  @Test
  fun `demo puppet factory and exact 8 decompose roles exist`() {
    val demoLayers = DemoRigFactory.createDemoPuppetLayers()
    assertTrue(demoLayers.any { it.role == PartRole.PELVIS_LEGS })
    assertEquals(8, AI_DECOMPOSE_ROLES.size)
    val prompt = NanoBananaAiEngine.buildPartInstruction("cheveux avant")
    assertTrue(prompt.contains("produis uniquement la pièce : cheveux avant"))
    assertTrue(prompt.contains("Fond vert uni #00FF00, sans ombre."))
  }
}
