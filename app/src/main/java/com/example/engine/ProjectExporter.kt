package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.model.BezierEasing
import com.example.model.EvaluatedLayerTransform
import com.example.model.Keyframe
import com.example.model.PartRole
import com.example.model.PhysicsConfig
import com.example.model.PuppetLayer
import com.example.model.RigBone
import com.example.model.SpringState
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

data class ImportedProjectData(
  val layers: List<PuppetLayer>,
  val bones: List<RigBone>,
  val keyframes: List<Keyframe>,
  val physics: PhysicsConfig,
  val totalFrames: Int,
  val fps: Int,
)

object ProjectExporter {

  private fun exportDir(context: Context): File =
    File(context.cacheDir, "exports").apply { mkdirs() }

  fun shareExportedFile(context: Context, file: File, mimeType: String) {
    val uri: Uri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, "Export ${file.name}"))
  }

  /**
   * Simulates physics across [0..totalFrames] cleanly so every exported frame has
   * authentic spring lag, wind sway, and keyframe interpolation.
   */
  private fun sampleAllFrames(
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    totalFrames: Int,
    fps: Int,
    step: Int = 1,
  ): List<Map<String, EvaluatedLayerTransform>> {
    val springStates = mutableMapOf<String, SpringState>()
    val dt = 1f / fps.coerceAtLeast(1)
    // Warm up physics at frame 0 for 0.4s
    repeat(12) {
      AnimationEngine.stepPhysics(layers, keyframes, physics, springStates, 0f, fps, dt, it * dt)
    }

    val frames = mutableListOf<Map<String, EvaluatedLayerTransform>>()
    for (f in 0..totalFrames) {
      val tSec = f * dt
      AnimationEngine.stepPhysics(
        layers = layers,
        keyframes = keyframes,
        physics = physics,
        springStates = springStates,
        frame = f.toFloat(),
        fps = fps,
        dtSeconds = dt,
        timeSeconds = tSec,
      )
      if (f % step == 0) {
        frames.add(
          AnimationEngine.computeWorldTransforms(
            layers = layers,
            keyframes = keyframes,
            physics = physics,
            springStates = springStates,
            frame = f.toFloat(),
            timeSeconds = tSec,
            usePhysics = physics.enabled,
          )
        )
      }
    }
    return frames
  }

  fun exportPngSequenceZip(
    context: Context,
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    totalFrames: Int,
    fps: Int,
    onProgress: (Float) -> Unit,
  ): File {
    val outFile = File(exportDir(context), "kinecut_sequence_${System.currentTimeMillis()}.zip")
    val frameTransforms = sampleAllFrames(layers, keyframes, physics, totalFrames, fps, step = 1)
    ZipOutputStream(FileOutputStream(outFile)).use { zip ->
      frameTransforms.forEachIndexed { idx, transforms ->
        val bmp = PuppetFrameRenderer.renderToBitmap(600, 720, layers, transforms, null)
        zip.putNextEntry(ZipEntry(String.format("frame_%04d.png", idx)))
        bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
        zip.closeEntry()
        bmp.recycle()
        onProgress((idx + 1f) / frameTransforms.size.toFloat())
      }
    }
    return outFile
  }

  fun exportSpriteSheetPng(
    context: Context,
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    totalFrames: Int,
    fps: Int,
    onProgress: (Float) -> Unit,
  ): File {
    val step = (totalFrames / 24).coerceAtLeast(1)
    val frameTransforms = sampleAllFrames(layers, keyframes, physics, totalFrames, fps, step = step)
    val cols = 6
    val rows = ceil(frameTransforms.size / cols.toFloat()).toInt().coerceAtLeast(1)
    val cellW = 250
    val cellH = 300
    val sheet = Bitmap.createBitmap(cols * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sheet)

    frameTransforms.forEachIndexed { idx, transforms ->
      val bmp = PuppetFrameRenderer.renderToBitmap(cellW, cellH, layers, transforms, null)
      val col = idx % cols
      val row = idx / cols
      canvas.drawBitmap(bmp, (col * cellW).toFloat(), (row * cellH).toFloat(), null)
      bmp.recycle()
      onProgress((idx + 1f) / frameTransforms.size.toFloat())
    }

    val outFile = File(exportDir(context), "kinecut_spritesheet_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    sheet.recycle()
    return outFile
  }

  fun exportAnimatedGif(
    context: Context,
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    totalFrames: Int,
    fps: Int,
    onProgress: (Float) -> Unit,
  ): File {
    val step = if (fps >= 48) 3 else 2
    val frameTransforms = sampleAllFrames(layers, keyframes, physics, totalFrames, fps, step = step)
    val outFile = File(exportDir(context), "kinecut_anim_${System.currentTimeMillis()}.gif")
    val delayMs = ((1000f / fps.coerceAtLeast(1)) * step).roundToInt().coerceAtLeast(20)
    val w = 360
    val h = 432

    FileOutputStream(outFile).use { fos ->
      val encoder = SimpleGifEncoder(w, h, delayMs)
      encoder.writeHeader(fos)
      frameTransforms.forEachIndexed { idx, transforms ->
        val bmp =
          PuppetFrameRenderer.renderToBitmap(
            w,
            h,
            layers,
            transforms,
            Color.parseColor("#121418"),
          )
        encoder.writeFrame(fos, bmp)
        bmp.recycle()
        onProgress((idx + 1f) / frameTransforms.size.toFloat())
      }
      encoder.writeTrailer(fos)
    }
    return outFile
  }

  fun exportMp4Video(
    context: Context,
    layers: List<PuppetLayer>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    totalFrames: Int,
    fps: Int,
    onProgress: (Float) -> Unit,
  ): File {
    val width = 544 // Multiple of 16
    val height = 656 // Multiple of 16
    val frameTransforms = sampleAllFrames(layers, keyframes, physics, totalFrames, fps, step = 1)
    val outFile = File(exportDir(context), "kinecut_video_${System.currentTimeMillis()}.mp4")

    val format =
      MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
        setInteger(
          MediaFormat.KEY_COLOR_FORMAT,
          MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
        )
        setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000)
        setInteger(MediaFormat.KEY_FRAME_RATE, fps.coerceIn(15, 60))
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
      }

    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    var muxer: MediaMuxer? = null
    var trackIndex = -1
    var muxerStarted = false

    try {
      codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      val inputSurface = codec.createInputSurface()
      codec.start()

      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val bufferInfo = MediaCodec.BufferInfo()
      val frameDurationUs = 1_000_000L / fps.coerceIn(15, 60)

      fun drainEncoder(endOfStream: Boolean) {
        if (endOfStream) codec.signalEndOfInputStream()
        while (true) {
          val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
          when {
            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
              if (!endOfStream) break
            }
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
              if (!muxerStarted) {
                trackIndex = muxer!!.addTrack(codec.outputFormat)
                muxer!!.start()
                muxerStarted = true
              }
            }
            outIdx >= 0 -> {
              val encodedData = codec.getOutputBuffer(outIdx)
              if (encodedData != null && bufferInfo.size > 0 && muxerStarted &&
                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
              ) {
                encodedData.position(bufferInfo.offset)
                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                muxer!!.writeSampleData(trackIndex, encodedData, bufferInfo)
              }
              codec.releaseOutputBuffer(outIdx, false)
              if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
          }
        }
      }

      frameTransforms.forEachIndexed { idx, transforms ->
        val bmp =
          PuppetFrameRenderer.renderToBitmap(
            width,
            height,
            layers,
            transforms,
            Color.parseColor("#121418"),
          )
        val surfaceCanvas = inputSurface.lockCanvas(null)
        surfaceCanvas.drawBitmap(bmp, 0f, 0f, null)
        inputSurface.unlockCanvasAndPost(surfaceCanvas)
        bmp.recycle()
        drainEncoder(false)
        onProgress((idx + 1f) / frameTransforms.size.toFloat())
      }
      drainEncoder(true)
      inputSurface.release()
    } finally {
      try {
        codec.stop()
      } catch (_: Exception) {}
      try {
        codec.release()
      } catch (_: Exception) {}
      try {
        if (muxerStarted) muxer?.stop()
        muxer?.release()
      } catch (_: Exception) {}
    }

    return outFile
  }

  fun exportJsonProject(
    context: Context,
    layers: List<PuppetLayer>,
    bones: List<RigBone>,
    keyframes: List<Keyframe>,
    physics: PhysicsConfig,
    totalFrames: Int,
    fps: Int,
  ): File {
    val root = JSONObject()
    root.put("version", "2.4")
    root.put("app", "KineCut Studio")
    root.put("totalFrames", totalFrames)
    root.put("fps", fps)

    val physJson =
      JSONObject().apply {
        put("enabled", physics.enabled)
        put("stiffness", physics.stiffness)
        put("damping", physics.damping)
        put("windVelocity", physics.windVelocity)
        put("windTurbulence", physics.windTurbulence)
        put("idleBreathing", physics.idleBreathing)
        put("haloRotationSpeed", physics.haloRotationSpeed)
        put("sCurveFollowThrough", physics.sCurveFollowThrough)
        put("activePreset", physics.activePreset)
      }
    root.put("physics", physJson)

    val layersArr = JSONArray()
    layers.forEach { layer ->
      val obj =
        JSONObject().apply {
          put("id", layer.id)
          put("name", layer.name)
          put("role", layer.role.name)
          put("zIndex", layer.zIndex)
          put("visible", layer.visible)
          put("locked", layer.locked)
          put("opacity", layer.opacity)
          put("pivotX", layer.pivotX)
          put("pivotY", layer.pivotY)
          put("stageX", layer.stageX)
          put("stageY", layer.stageY)
          put("scale", layer.scale)
          put("rotationDeg", layer.rotationDeg)
          put("parentLayerId", layer.parentLayerId ?: JSONObject.NULL)
          put("physicsEnabled", layer.physicsEnabled)
          put("springWeight", layer.springWeight)
          put("sCurveEnabled", layer.sCurveEnabled)
          put("aiValidated", layer.aiValidated)
          layer.bitmap?.let { bmp ->
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            put("pngBase64", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
          }
        }
      layersArr.put(obj)
    }
    root.put("layers", layersArr)

    val bonesArr = JSONArray()
    bones.forEach { bone ->
      bonesArr.put(
        JSONObject().apply {
          put("id", bone.id)
          put("layerId", bone.layerId)
          put("parentBoneId", bone.parentBoneId ?: JSONObject.NULL)
          put("name", bone.name)
          put("headX", bone.headX)
          put("headY", bone.headY)
          put("tailX", bone.tailX)
          put("tailY", bone.tailY)
          put("restAngleDeg", bone.restAngleDeg)
        }
      )
    }
    root.put("bones", bonesArr)

    val kfArr = JSONArray()
    keyframes.forEach { kf ->
      kfArr.put(
        JSONObject().apply {
          put("id", kf.id)
          put("layerId", kf.layerId)
          put("frame", kf.frame)
          put("rotationDeg", kf.rotationDeg)
          put("offsetX", kf.offsetX)
          put("offsetY", kf.offsetY)
          put("scale", kf.scale)
          put("opacity", kf.opacity)
          put("p1x", kf.easing.p1x)
          put("p1y", kf.easing.p1y)
          put("p2x", kf.easing.p2x)
          put("p2y", kf.easing.p2y)
        }
      )
    }
    root.put("keyframes", kfArr)

    val outFile = File(exportDir(context), "kinecut_project_${System.currentTimeMillis()}.json")
    outFile.writeText(root.toString(2))
    return outFile
  }

  fun importJsonProject(jsonString: String): ImportedProjectData {
    val root = JSONObject(jsonString)
    val totalFrames = root.optInt("totalFrames", 120)
    val fps = root.optInt("fps", 60)

    val p = root.optJSONObject("physics")
    val physics =
      if (p != null) {
        PhysicsConfig(
          enabled = p.optBoolean("enabled", true),
          stiffness = p.optDouble("stiffness", 140.0).toFloat(),
          damping = p.optDouble("damping", 12.0).toFloat(),
          windVelocity = p.optDouble("windVelocity", 18.0).toFloat(),
          windTurbulence = p.optDouble("windTurbulence", 0.45).toFloat(),
          idleBreathing = p.optDouble("idleBreathing", 0.65).toFloat(),
          haloRotationSpeed = p.optDouble("haloRotationSpeed", 32.0).toFloat(),
          sCurveFollowThrough = p.optDouble("sCurveFollowThrough", 0.72).toFloat(),
          activePreset = p.optString("activePreset", "Imported"),
        )
      } else {
        PhysicsConfig()
      }

    val layersArr = root.getJSONArray("layers")
    val layers = mutableListOf<PuppetLayer>()
    for (i in 0 until layersArr.length()) {
      val obj = layersArr.getJSONObject(i)
      val role = runCatching { PartRole.valueOf(obj.getString("role")) }.getOrDefault(PartRole.CUSTOM)
      val b64 = obj.optString("pngBase64", "")
      val bmp =
        if (b64.isNotEmpty()) {
          val bytes = Base64.decode(b64, Base64.DEFAULT)
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else {
          null
        }
      layers.add(
        PuppetLayer(
          id = obj.getString("id"),
          name = obj.getString("name"),
          role = role,
          zIndex = obj.getInt("zIndex"),
          visible = obj.optBoolean("visible", true),
          locked = obj.optBoolean("locked", false),
          opacity = obj.optDouble("opacity", 1.0).toFloat(),
          pivotX = obj.optDouble("pivotX", 0.5).toFloat(),
          pivotY = obj.optDouble("pivotY", 0.5).toFloat(),
          stageX = obj.optDouble("stageX", 500.0).toFloat(),
          stageY = obj.optDouble("stageY", 600.0).toFloat(),
          scale = obj.optDouble("scale", 1.0).toFloat(),
          rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
          parentLayerId = if (obj.isNull("parentLayerId")) null else obj.optString("parentLayerId"),
          physicsEnabled = obj.optBoolean("physicsEnabled", true),
          springWeight = obj.optDouble("springWeight", 0.5).toFloat(),
          sCurveEnabled = obj.optBoolean("sCurveEnabled", false),
          aiValidated = obj.optBoolean("aiValidated", false),
          bitmap = bmp,
        )
      )
    }

    val bonesArr = root.optJSONArray("bones") ?: JSONArray()
    val bones = mutableListOf<RigBone>()
    for (i in 0 until bonesArr.length()) {
      val obj = bonesArr.getJSONObject(i)
      bones.add(
        RigBone(
          id = obj.getString("id"),
          layerId = obj.getString("layerId"),
          parentBoneId = if (obj.isNull("parentBoneId")) null else obj.optString("parentBoneId"),
          name = obj.getString("name"),
          headX = obj.getDouble("headX").toFloat(),
          headY = obj.getDouble("headY").toFloat(),
          tailX = obj.getDouble("tailX").toFloat(),
          tailY = obj.getDouble("tailY").toFloat(),
          restAngleDeg = obj.optDouble("restAngleDeg", 0.0).toFloat(),
        )
      )
    }

    val kfArr = root.optJSONArray("keyframes") ?: JSONArray()
    val keyframes = mutableListOf<Keyframe>()
    for (i in 0 until kfArr.length()) {
      val obj = kfArr.getJSONObject(i)
      keyframes.add(
        Keyframe(
          id = obj.getString("id"),
          layerId = obj.getString("layerId"),
          frame = obj.getInt("frame"),
          rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
          offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
          offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
          scale = obj.optDouble("scale", 1.0).toFloat(),
          opacity = obj.optDouble("opacity", 1.0).toFloat(),
          easing =
            BezierEasing(
              p1x = obj.optDouble("p1x", 0.42).toFloat(),
              p1y = obj.optDouble("p1y", 0.0).toFloat(),
              p2x = obj.optDouble("p2x", 0.58).toFloat(),
              p2y = obj.optDouble("p2y", 1.0).toFloat(),
            ),
        )
      )
    }

    return ImportedProjectData(layers, bones, keyframes, physics, totalFrames, fps)
  }
}

/**
 * Lightweight pure-Kotlin GIF89a animated encoder with 216-color web-safe + 40-gray
 * fixed 256-color palette and LZW compression for fast, reliable offline GIF export.
 */
private class SimpleGifEncoder(
  private val width: Int,
  private val height: Int,
  private val delayMs: Int,
) {
  private val palette = IntArray(256)

  init {
    var idx = 0
    for (r in 0..5) {
      for (g in 0..5) {
        for (b in 0..5) {
          palette[idx++] = Color.rgb(r * 51, g * 51, b * 51)
        }
      }
    }
    for (i in 0 until 40) {
      val v = (i * 255) / 39
      palette[idx++] = Color.rgb(v, v, v)
    }
  }

  fun writeHeader(out: OutputStream) {
    out.write("GIF89a".toByteArray(Charsets.US_ASCII))
    writeShort(out, width)
    writeShort(out, height)
    out.write(0xF7) // Global color table flag (1) + 8-bit color res + 256 entries (2^(7+1))
    out.write(0) // Background color index
    out.write(0) // Pixel aspect ratio

    for (c in palette) {
      out.write(Color.red(c))
      out.write(Color.green(c))
      out.write(Color.blue(c))
    }

    // Netscape looping extension
    out.write(0x21)
    out.write(0xFF)
    out.write(11)
    out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
    out.write(3)
    out.write(1)
    writeShort(out, 0) // Loop forever
    out.write(0)
  }

  fun writeFrame(out: OutputStream, bitmap: Bitmap) {
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val indexed = ByteArray(pixels.size)
    for (i in pixels.indices) {
      val p = pixels[i]
      val r = (Color.red(p) + 25) / 51
      val g = (Color.green(p) + 25) / 51
      val b = (Color.blue(p) + 25) / 51
      indexed[i] = (r.coerceIn(0, 5) * 36 + g.coerceIn(0, 5) * 6 + b.coerceIn(0, 5)).toByte()
    }

    // Graphics Control Extension
    out.write(0x21)
    out.write(0xF9)
    out.write(4)
    out.write(0)
    writeShort(out, (delayMs / 10).coerceAtLeast(2))
    out.write(0)
    out.write(0)

    // Image Descriptor
    out.write(0x2C)
    writeShort(out, 0)
    writeShort(out, 0)
    writeShort(out, width)
    writeShort(out, height)
    out.write(0)

    writeLzwData(out, indexed)
  }

  fun writeTrailer(out: OutputStream) {
    out.write(0x3B)
  }

  private fun writeShort(out: OutputStream, value: Int) {
    out.write(value and 0xFF)
    out.write((value ushr 8) and 0xFF)
  }

  private fun writeLzwData(out: OutputStream, pixels: ByteArray) {
    val minCodeSize = 8
    out.write(minCodeSize)
    val clearCode = 1 shl minCodeSize
    val eoiCode = clearCode + 1

    var codeSize = minCodeSize + 1
    var nextCode = eoiCode + 1
    var dict = HashMap<Long, Int>(4096)

    val subBlock = ByteArray(256)
    var subLen = 0
    var bitAcc = 0
    var bitCount = 0

    fun flushSubBlock() {
      if (subLen > 0) {
        out.write(subLen)
        out.write(subBlock, 0, subLen)
        subLen = 0
      }
    }

    fun writeCode(code: Int) {
      bitAcc = bitAcc or (code shl bitCount)
      bitCount += codeSize
      while (bitCount >= 8) {
        subBlock[subLen++] = (bitAcc and 0xFF).toByte()
        if (subLen == 255) flushSubBlock()
        bitAcc = bitAcc ushr 8
        bitCount -= 8
      }
    }

    writeCode(clearCode)
    if (pixels.isNotEmpty()) {
      var prefix = pixels[0].toInt() and 0xFF
      for (i in 1 until pixels.size) {
        val k = pixels[i].toInt() and 0xFF
        val key = (prefix.toLong() shl 8) or k.toLong()
        val existing = dict[key]
        if (existing != null) {
          prefix = existing
        } else {
          writeCode(prefix)
          if (nextCode < 4096) {
            dict[key] = nextCode++
            if (nextCode > (1 shl codeSize) && codeSize < 12) {
              codeSize++
            }
          } else {
            writeCode(clearCode)
            dict.clear()
            codeSize = minCodeSize + 1
            nextCode = eoiCode + 1
          }
          prefix = k
        }
      }
      writeCode(prefix)
    }
    writeCode(eoiCode)
    if (bitCount > 0) {
      subBlock[subLen++] = (bitAcc and 0xFF).toByte()
    }
    flushSubBlock()
    out.write(0) // Block terminator
  }
}
