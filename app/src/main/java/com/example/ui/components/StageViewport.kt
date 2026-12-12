package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.PuppetFrameRenderer
import com.example.model.EvaluatedLayerTransform
import com.example.model.PartRole
import com.example.model.PuppetLayer
import com.example.model.RigBone
import com.example.model.STAGE_HEIGHT
import com.example.model.STAGE_WIDTH
import com.example.model.StageDisplayOptions
import com.example.model.StudioTab
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerLight
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun StageViewport(
  modifier: Modifier = Modifier,
  activeTab: StudioTab,
  layers: List<PuppetLayer>,
  bones: List<RigBone>,
  selectedLayerId: String?,
  worldTransforms: Map<String, EvaluatedLayerTransform>,
  onionPrevTransforms: Map<String, EvaluatedLayerTransform>,
  onionNextTransforms: Map<String, EvaluatedLayerTransform>,
  displayOptions: StageDisplayOptions,
  referenceBitmap: Bitmap? = null,
  onSelectLayer: (String) -> Unit,
  onDragPivot: (String, Float, Float) -> Unit,
  onDragBonePose: (String, Float, Float, Float) -> Unit,
  onUpdateDisplayOptions: ((StageDisplayOptions) -> StageDisplayOptions) -> Unit,
  onResetView: () -> Unit,
) {
  var dragTargetLayerId by remember { mutableStateOf<String?>(null) }
  var draggingPivotMode by remember { mutableStateOf(false) }

  Box(
    modifier =
      modifier
        .background(StudioBgDeep)
        .border(1.dp, StudioBorder)
        .clipToBounds()
  ) {
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .pointerInput(displayOptions.zoom, displayOptions.panX, displayOptions.panY) {
            detectTransformGestures { _, pan, zoomChange, _ ->
              if (zoomChange != 1f) {
                onUpdateDisplayOptions { opts ->
                  opts.copy(
                    zoom = (opts.zoom * zoomChange).coerceIn(0.45f, 3.2f),
                    panX = opts.panX + pan.x,
                    panY = opts.panY + pan.y,
                  )
                }
              }
            }
          }
          .pointerInput(layers, bones, worldTransforms, activeTab, displayOptions) {
            detectDragGestures(
              onDragStart = { startOffset ->
                val baseScale = min(size.width / STAGE_WIDTH, size.height / STAGE_HEIGHT) * 0.92f
                val totalScale = baseScale * displayOptions.zoom
                val originX = size.width * 0.5f + displayOptions.panX - (STAGE_WIDTH * totalScale) * 0.5f
                val originY = size.height * 0.5f + displayOptions.panY - (STAGE_HEIGHT * totalScale) * 0.5f

                val stagePtX = (startOffset.x - originX) / totalScale
                val stagePtY = (startOffset.y - originY) / totalScale

                // Hit-test joints/bones in world space
                var hitLayerId: String? = null
                var hitPivot = false
                var bestDist = 75f / displayOptions.zoom

                for (bone in bones) {
                  val layer = layers.firstOrNull { it.id == bone.layerId } ?: continue
                  if (!layer.visible || layer.locked) continue
                  val tr = worldTransforms[layer.id] ?: continue

                  val dHead = hypot(stagePtX - tr.worldX, stagePtY - tr.worldY)
                  if (dHead < bestDist) {
                    bestDist = dHead
                    hitLayerId = layer.id
                    hitPivot = (activeTab == StudioTab.RIG)
                  }

                  val rad = (tr.worldRotationDeg) * (PI.toFloat() / 180f)
                  val dx = bone.tailX - bone.headX
                  val dy = bone.tailY - bone.headY
                  val tailWorldX = tr.worldX + (dx * cos(rad) - dy * sin(rad)) * tr.worldScale
                  val tailWorldY = tr.worldY + (dx * sin(rad) + dy * cos(rad)) * tr.worldScale
                  val dTail = hypot(stagePtX - tailWorldX, stagePtY - tailWorldY)
                  if (dTail < bestDist) {
                    bestDist = dTail
                    hitLayerId = layer.id
                    hitPivot = false
                  }
                }

                if (hitLayerId != null) {
                  dragTargetLayerId = hitLayerId
                  draggingPivotMode = hitPivot
                  onSelectLayer(hitLayerId)
                } else {
                  dragTargetLayerId = null
                }
              },
              onDrag = { change, dragAmount ->
                change.consume()
                val baseScale = min(size.width / STAGE_WIDTH, size.height / STAGE_HEIGHT) * 0.92f
                val totalScale = baseScale * displayOptions.zoom

                val targetId = dragTargetLayerId
                if (targetId == null) {
                  // Pan viewport when dragging empty space
                  onUpdateDisplayOptions { opts ->
                    opts.copy(panX = opts.panX + dragAmount.x, panY = opts.panY + dragAmount.y)
                  }
                } else {
                  val dxStage = dragAmount.x / totalScale
                  val dyStage = dragAmount.y / totalScale
                  if (draggingPivotMode || activeTab == StudioTab.RIG) {
                    onDragPivot(targetId, dxStage, dyStage)
                  } else {
                    val tr = worldTransforms[targetId]
                    val bone = bones.firstOrNull { it.layerId == targetId }
                    if (tr != null && bone != null) {
                      val originX = size.width * 0.5f + displayOptions.panX - (STAGE_WIDTH * totalScale) * 0.5f
                      val originY = size.height * 0.5f + displayOptions.panY - (STAGE_HEIGHT * totalScale) * 0.5f
                      val ptrStageX = (change.position.x - originX) / totalScale
                      val ptrStageY = (change.position.y - originY) / totalScale
                      val targetAngle =
                        atan2(ptrStageY - tr.worldY, ptrStageX - tr.worldX) * (180f / PI.toFloat())
                      val deltaRot = normalizeAngleDeg(targetAngle - bone.restAngleDeg)
                      onDragBonePose(targetId, deltaRot.coerceIn(-85f, 85f), 0f, 0f)
                    } else {
                      onDragBonePose(targetId, 0f, dxStage, dyStage)
                    }
                  }
                }
              },
              onDragEnd = { dragTargetLayerId = null },
              onDragCancel = { dragTargetLayerId = null },
            )
          }
          .testTag("stage_canvas")
    ) {
      drawCheckerboardBackground()

      val baseScale = min(size.width / STAGE_WIDTH, size.height / STAGE_HEIGHT) * 0.92f
      val totalScale = baseScale * displayOptions.zoom
      val originX = size.width * 0.5f + displayOptions.panX - (STAGE_WIDTH * totalScale) * 0.5f
      val originY = size.height * 0.5f + displayOptions.panY - (STAGE_HEIGHT * totalScale) * 0.5f

      if (displayOptions.showGrid) {
        drawStageGrid(originX, originY, totalScale)
      }

      // Draw stage frame boundary
      drawRect(
        color = StudioBorder,
        topLeft = Offset(originX, originY),
        size = androidx.compose.ui.geometry.Size(STAGE_WIDTH * totalScale, STAGE_HEIGHT * totalScale),
        style = Stroke(width = 1.5f),
      )

      // 1. Onion Skinning (Prev Crimson, Next Cyan)
      if (displayOptions.showOnionSkin) {
        drawIntoCanvas { canvas ->
          canvas.nativeCanvas.save()
          canvas.nativeCanvas.translate(originX, originY)
          canvas.nativeCanvas.scale(totalScale, totalScale)
          PuppetFrameRenderer.renderStage(
            canvas = canvas.nativeCanvas,
            layers = layers,
            transforms = onionPrevTransforms,
            soloLayerId = displayOptions.soloLayerId,
            alphaMultiplier = 0.22f,
            onionTintMode = -1,
          )
          PuppetFrameRenderer.renderStage(
            canvas = canvas.nativeCanvas,
            layers = layers,
            transforms = onionNextTransforms,
            soloLayerId = displayOptions.soloLayerId,
            alphaMultiplier = 0.22f,
            onionTintMode = 1,
          )
          canvas.nativeCanvas.restore()
        }
      }

      // 2. Main Puppet Render (or imported reference image before decomposition)
      drawIntoCanvas { canvas ->
        canvas.nativeCanvas.save()
        canvas.nativeCanvas.translate(originX, originY)
        canvas.nativeCanvas.scale(totalScale, totalScale)
        if (layers.isEmpty() && referenceBitmap != null) {
          val fitScale = min(780f / referenceBitmap.width.toFloat(), 1000f / referenceBitmap.height.toFloat())
          val dw = referenceBitmap.width * fitScale
          val dh = referenceBitmap.height * fitScale
          val left = 500f - dw * 0.5f
          val top = 610f - dh * 0.5f
          canvas.nativeCanvas.drawBitmap(
            referenceBitmap,
            null,
            RectF(left, top, left + dw, top + dh),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
          )
        } else {
          PuppetFrameRenderer.renderStage(
            canvas = canvas.nativeCanvas,
            layers = layers,
            transforms = worldTransforms,
            soloLayerId = displayOptions.soloLayerId,
          )
        }
        canvas.nativeCanvas.restore()
      }

      // 3. Mesh / Warp Grid Preview
      if (displayOptions.showMeshWarp) {
        val sel = layers.firstOrNull { it.id == selectedLayerId }
        val tr = sel?.let { worldTransforms[it.id] }
        if (sel != null && tr != null) {
          drawMeshWarpOverlay(sel, tr, originX, originY, totalScale)
        }
      }

      // 4. Motion Trajectory Arcs
      if (displayOptions.showTrajectoryArcs) {
        drawMotionTrajectoryArcs(layers, worldTransforms, originX, originY, totalScale)
      }

      // 5. Articulated Bone Hierarchy & Joint Handles
      if (displayOptions.showBones) {
        drawRigOverlay(bones, layers, worldTransforms, selectedLayerId, originX, originY, totalScale)
      }
    }

    // Top-left Mode & Solo Badge
    Row(
      modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val modeBadge =
        when (activeTab) {
          StudioTab.RIG -> "RIG MODE • Drag joints to adjust pivots"
          StudioTab.ANIMATE -> "POSE MODE • Drag bone tips to keyframe"
          StudioTab.PHYSICS -> "PHYSICS SIM • Live spring & wind response"
          else -> "STAGE PREVIEW"
        }
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(6.dp))
            .background(StudioPanelBg.copy(alpha = 0.88f))
            .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
      ) {
        Text(
          text = modeBadge,
          style = MaterialTheme.typography.labelSmall,
          color = StudioCyan,
        )
      }

      if (displayOptions.soloLayerId != null) {
        val soloName = layers.firstOrNull { it.id == displayOptions.soloLayerId }?.name ?: "Part"
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .background(StudioCrimson.copy(alpha = 0.22f))
              .border(1.dp, StudioCrimson, RoundedCornerShape(6.dp))
              .clickable { onUpdateDisplayOptions { it.copy(soloLayerId = null) } }
              .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
          Text(
            text = "SOLO: $soloName ×",
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextPrimary,
          )
        }
      }
    }

    // Bottom Floating Stage Controls
    Row(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(10.dp)
          .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StageToggleChip(
        label = "Grid",
        icon = Icons.Default.GridOn,
        checked = displayOptions.showGrid,
        onClick = { onUpdateDisplayOptions { it.copy(showGrid = !it.showGrid) } },
      )
      StageToggleChip(
        label = "Bones",
        icon = Icons.Default.AccountTree,
        checked = displayOptions.showBones,
        onClick = { onUpdateDisplayOptions { it.copy(showBones = !it.showBones) } },
      )
      StageToggleChip(
        label = "Mesh",
        icon = Icons.Default.GridView,
        checked = displayOptions.showMeshWarp,
        onClick = { onUpdateDisplayOptions { it.copy(showMeshWarp = !it.showMeshWarp) } },
      )
      StageToggleChip(
        label = "Arcs",
        icon = Icons.Default.Gesture,
        checked = displayOptions.showTrajectoryArcs,
        onClick = {
          onUpdateDisplayOptions { it.copy(showTrajectoryArcs = !it.showTrajectoryArcs) }
        },
      )
      StageToggleChip(
        label = "Onion",
        icon = Icons.Default.Layers,
        checked = displayOptions.showOnionSkin,
        onClick = { onUpdateDisplayOptions { it.copy(showOnionSkin = !it.showOnionSkin) } },
      )
      StageToggleChip(
        label = "Auto-Key",
        icon = Icons.Default.CenterFocusStrong,
        checked = displayOptions.autoKey,
        accent = StudioCrimson,
        onClick = { onUpdateDisplayOptions { it.copy(autoKey = !it.autoKey) } },
      )
      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(6.dp))
            .background(StudioPanelBg.copy(alpha = 0.9f))
            .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onResetView)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${(displayOptions.zoom * 100).roundToInt()}% Reset",
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextSecondary,
        )
      }
    }
  }
}

@Composable
private fun StageToggleChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  checked: Boolean,
  accent: Color = StudioCyan,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .background(if (checked) accent.copy(alpha = 0.2f) else StudioPanelBg.copy(alpha = 0.9f))
        .border(1.dp, if (checked) accent else StudioBorder, RoundedCornerShape(6.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      icon,
      contentDescription = label,
      tint = if (checked) accent else StudioTextSecondary,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (checked) StudioTextPrimary else StudioTextSecondary,
      fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
    )
  }
}

private fun DrawScope.drawCheckerboardBackground() {
  drawRect(CheckerDark)
  val tile = 24f
  val cols = (size.width / tile).toInt() + 1
  val rows = (size.height / tile).toInt() + 1
  for (r in 0..rows) {
    for (c in 0..cols) {
      if ((r + c) % 2 == 0) {
        drawRect(
          color = CheckerLight,
          topLeft = Offset(c * tile, r * tile),
          size = androidx.compose.ui.geometry.Size(tile, tile),
        )
      }
    }
  }
}

private fun DrawScope.drawStageGrid(originX: Float, originY: Float, scale: Float) {
  val step = 100f
  var x = 0f
  while (x <= STAGE_WIDTH) {
    val sx = originX + x * scale
    drawLine(
      color = Color.White.copy(alpha = if (x == 500f) 0.16f else 0.06f),
      start = Offset(sx, originY),
      end = Offset(sx, originY + STAGE_HEIGHT * scale),
      strokeWidth = 1f,
    )
    x += step
  }
  var y = 0f
  while (y <= STAGE_HEIGHT) {
    val sy = originY + y * scale
    drawLine(
      color = Color.White.copy(alpha = if (y == 600f) 0.16f else 0.06f),
      start = Offset(originX, sy),
      end = Offset(originX + STAGE_WIDTH * scale, sy),
      strokeWidth = 1f,
    )
    y += step
  }
}

private fun DrawScope.drawMeshWarpOverlay(
  layer: PuppetLayer,
  tr: EvaluatedLayerTransform,
  originX: Float,
  originY: Float,
  scale: Float,
) {
  val w = layer.width.toFloat()
  val h = layer.height.toFloat()
  val px = layer.pivotX * w
  val py = layer.pivotY * h
  val rad = tr.worldRotationDeg * (PI.toFloat() / 180f)
  val cosA = cos(rad)
  val sinA = sin(rad)

  fun mapPt(lx: Float, ly: Float): Offset {
    val rx = (lx - px) * tr.worldScale
    val ry = (ly - py) * tr.worldScale
    val wx = tr.worldX + (rx * cosA - ry * sinA)
    val wy = tr.worldY + (rx * sinA + ry * cosA)
    return Offset(originX + wx * scale, originY + wy * scale)
  }

  val cols = 4
  val rows = 5
  val gridColor = StudioCyan.copy(alpha = 0.65f)
  for (r in 0..rows) {
    val y = (r / rows.toFloat()) * h
    for (c in 0 until cols) {
      val x1 = (c / cols.toFloat()) * w
      val x2 = ((c + 1) / cols.toFloat()) * w
      drawLine(gridColor, mapPt(x1, y), mapPt(x2, y), strokeWidth = 1.2f)
    }
  }
  for (c in 0..cols) {
    val x = (c / cols.toFloat()) * w
    for (r in 0 until rows) {
      val y1 = (r / rows.toFloat()) * h
      val y2 = ((r + 1) / rows.toFloat()) * h
      drawLine(gridColor, mapPt(x, y1), mapPt(x, y2), strokeWidth = 1.2f)
    }
  }
}

private fun DrawScope.drawMotionTrajectoryArcs(
  layers: List<PuppetLayer>,
  transforms: Map<String, EvaluatedLayerTransform>,
  originX: Float,
  originY: Float,
  scale: Float,
) {
  val arcColor = StudioCyan.copy(alpha = 0.72f)
  val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

  layers.forEach { layer ->
    if (!layer.visible || layer.role == PartRole.BACKGROUND) return@forEach
    val tr = transforms[layer.id] ?: return@forEach
    val cx = originX + tr.worldX * scale
    val cy = originY + tr.worldY * scale

    when (layer.role) {
      PartRole.HALO_ACCESSORY -> {
        val path =
          Path().apply {
            moveTo(cx - 120f * scale, cy - 35f * scale)
            quadraticTo(cx, cy - 95f * scale, cx + 120f * scale, cy - 25f * scale)
          }
        drawPath(path, color = arcColor, style = Stroke(width = 2f, pathEffect = dash))
      }
      PartRole.ARM_LEFT -> {
        val path =
          Path().apply {
            moveTo(cx - 135f * scale, cy - 25f * scale)
            quadraticTo(cx - 185f * scale, cy - 110f * scale, cx - 95f * scale, cy - 175f * scale)
          }
        drawPath(path, color = arcColor, style = Stroke(width = 2.2f))
      }
      PartRole.ARM_RIGHT -> {
        val path =
          Path().apply {
            moveTo(cx + 65f * scale, cy - 55f * scale)
            quadraticTo(cx + 120f * scale, cy - 140f * scale, cx + 80f * scale, cy - 235f * scale)
          }
        drawPath(path, color = arcColor, style = Stroke(width = 2.2f))
      }
      PartRole.HAIR_BACK -> {
        val wave = tr.sCurveAmplitude * 1.4f
        val path =
          Path().apply {
            moveTo(cx - 130f * scale, cy + 120f * scale)
            cubicTo(
              cx - (170f + wave) * scale,
              cy + 220f * scale,
              cx - (90f - wave) * scale,
              cy + 320f * scale,
              cx - 140f * scale,
              cy + 410f * scale,
            )
          }
        drawPath(path, color = StudioEmerald.copy(alpha = 0.65f), style = Stroke(width = 2f, pathEffect = dash))
      }
      else -> {}
    }
  }
}

private fun DrawScope.drawRigOverlay(
  bones: List<RigBone>,
  layers: List<PuppetLayer>,
  transforms: Map<String, EvaluatedLayerTransform>,
  selectedLayerId: String?,
  originX: Float,
  originY: Float,
  scale: Float,
) {
  for (bone in bones) {
    val layer = layers.firstOrNull { it.id == bone.layerId } ?: continue
    if (!layer.visible) continue
    val tr = transforms[layer.id] ?: continue
    val isSelected = layer.id == selectedLayerId

    val headScreen = Offset(originX + tr.worldX * scale, originY + tr.worldY * scale)
    val rad = tr.worldRotationDeg * (PI.toFloat() / 180f)
    val dx = bone.tailX - bone.headX
    val dy = bone.tailY - bone.headY
    val tailWorldX = tr.worldX + (dx * cos(rad) - dy * sin(rad)) * tr.worldScale
    val tailWorldY = tr.worldY + (dx * sin(rad) + dy * cos(rad)) * tr.worldScale
    val tailScreen = Offset(originX + tailWorldX * scale, originY + tailWorldY * scale)

    // Draw parent connector dashed line
    val parentTr = layer.parentLayerId?.let { transforms[it] }
    if (parentTr != null) {
      val pScreen = Offset(originX + parentTr.worldX * scale, originY + parentTr.worldY * scale)
      drawLine(
        color = StudioCyan.copy(alpha = 0.45f),
        start = pScreen,
        end = headScreen,
        strokeWidth = 1.6f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
      )
    }

    // Tapered bone polygon
    val bdx = tailScreen.x - headScreen.x
    val bdy = tailScreen.y - headScreen.y
    val len = hypot(bdx, bdy).coerceAtLeast(1f)
    val nx = -bdy / len
    val ny = bdx / len
    val w = if (isSelected) 7f else 5f
    val bonePoly =
      Path().apply {
        moveTo(headScreen.x, headScreen.y)
        lineTo(headScreen.x + bdx * 0.22f + nx * w, headScreen.y + bdy * 0.22f + ny * w)
        lineTo(tailScreen.x, tailScreen.y)
        lineTo(headScreen.x + bdx * 0.22f - nx * w, headScreen.y + bdy * 0.22f - ny * w)
        close()
      }

    val boneColor = if (isSelected) StudioCrimson else StudioCyan
    drawPath(bonePoly, color = boneColor.copy(alpha = 0.35f))
    drawPath(bonePoly, color = boneColor, style = Stroke(width = 2f, cap = StrokeCap.Round))

    // Joint ring at head (pivot)
    drawCircle(color = StudioBgDeep, radius = if (isSelected) 9f else 7f, center = headScreen)
    drawCircle(color = boneColor, radius = if (isSelected) 9f else 7f, center = headScreen, style = Stroke(width = 2.5f))
    drawCircle(color = if (isSelected) StudioCrimson else Color.White, radius = 3.2f, center = headScreen)

    // Tail handle
    drawCircle(color = boneColor, radius = if (isSelected) 5.5f else 4f, center = tailScreen)
  }
}

private fun normalizeAngleDeg(deg: Float): Float {
  var a = deg % 360f
  if (a > 180f) a -= 360f
  if (a < -180f) a += 360f
  return a
}
