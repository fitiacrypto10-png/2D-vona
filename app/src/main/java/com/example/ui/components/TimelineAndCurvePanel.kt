package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BezierEasing
import com.example.model.Keyframe
import com.example.model.PuppetLayer
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderBright
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioSurfaceCard
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun TimelineAndCurvePanel(
  modifier: Modifier = Modifier,
  layers: List<PuppetLayer>,
  keyframes: List<Keyframe>,
  selectedLayerId: String?,
  selectedKeyframeId: String?,
  currentFrame: Float,
  totalFrames: Int,
  fps: Int,
  isPlaying: Boolean,
  loopPlayback: Boolean,
  autoKey: Boolean,
  isCompact: Boolean,
  onTogglePlay: () -> Unit,
  onScrubFrame: (Float) -> Unit,
  onStepFrame: (Int) -> Unit,
  onToggleLoop: () -> Unit,
  onToggleAutoKey: () -> Unit,
  onSetFps: (Int) -> Unit,
  onSelectLayer: (String) -> Unit,
  onSelectKeyframe: (Keyframe) -> Unit,
  onAddKeyframe: () -> Unit,
  onDuplicateKeyframe: () -> Unit,
  onDeleteKeyframe: () -> Unit,
  onUpdateEasing: (BezierEasing) -> Unit,
) {
  val selectedKf = keyframes.firstOrNull { it.id == selectedKeyframeId }
  val activeEasing = selectedKf?.easing ?: BezierEasing.FluidSCurve
  var showActionsStrip by remember { mutableStateOf(false) }

  Column(
    modifier = modifier.background(StudioPanelBg).border(1.dp, StudioBorder)
  ) {
    // Transport Header matching Image 1:
    // Left: TIMELINE - ANIMATION SEQUENCE | Center: |< < ▶ > >| | Right: Scrub slider + 24 / 120 + Framerate: 60 FPS
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(StudioSurfaceCard)
          .padding(horizontal = 10.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "TIMELINE - ANIMATION SEQUENCE",
          style = MaterialTheme.typography.labelMedium,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = StudioTextPrimary,
        )
        if (showActionsStrip) {
          TimelineMiniAction(Icons.Default.Add, "+ Key", StudioCyan, "btn_add_keyframe", onAddKeyframe)
          TimelineMiniAction(Icons.Default.ContentCopy, "Dup", StudioTextPrimary, "btn_dup_keyframe", onDuplicateKeyframe)
          TimelineMiniAction(Icons.Default.Delete, "Del", StudioCrimson, "btn_del_keyframe", onDeleteKeyframe)
        }
      }

      // Centered Transport Cluster
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        IconButton(onClick = { onScrubFrame(0f) }, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.SkipPrevious, contentDescription = "Start", tint = StudioTextSecondary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { onStepFrame(-1) }, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.ChevronLeft, contentDescription = "Prev frame", tint = StudioTextSecondary, modifier = Modifier.size(17.dp))
        }
        Box(
          modifier =
            Modifier.size(26.dp)
              .clip(CircleShape)
              .background(if (isPlaying) StudioCrimson else Color.Transparent)
              .clickable(onClick = onTogglePlay)
              .testTag("timeline_play_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = "Play or pause",
            tint = if (isPlaying) Color.White else StudioTextPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(onClick = { onStepFrame(1) }, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.ChevronRight, contentDescription = "Next frame", tint = StudioTextSecondary, modifier = Modifier.size(17.dp))
        }
        IconButton(onClick = { onScrubFrame(totalFrames.toFloat()) }, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.SkipNext, contentDescription = "End", tint = StudioTextSecondary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onToggleLoop, modifier = Modifier.size(26.dp)) {
          Icon(
            Icons.Default.Loop,
            contentDescription = "Loop",
            tint = if (loopPlayback) StudioCyan else StudioTextMuted,
            modifier = Modifier.size(15.dp),
          )
        }
      }

      // Right Scrub + Frame Counter + FPS Cycle
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!isCompact) {
          Slider(
            value = currentFrame.coerceIn(0f, totalFrames.toFloat()),
            onValueChange = onScrubFrame,
            valueRange = 0f..totalFrames.toFloat(),
            modifier = Modifier.width(88.dp).height(18.dp),
            colors =
              SliderDefaults.colors(
                thumbColor = StudioCrimson,
                activeTrackColor = StudioCrimson,
                inactiveTrackColor = StudioBorderBright,
              ),
          )
        }
        Text(
          text = "${currentFrame.roundToInt()} / $totalFrames",
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextPrimary,
          fontWeight = FontWeight.SemiBold,
        )
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(4.dp))
              .background(StudioBgDeep)
              .border(1.dp, StudioBorder, RoundedCornerShape(4.dp))
              .clickable {
                val nextFps =
                  when (fps) {
                    24 -> 30
                    30 -> 60
                    else -> 24
                  }
                onSetFps(nextFps)
              }
              .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = "Framerate: $fps FPS",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = StudioTextSecondary,
          )
        }
      }
    }

    HorizontalDivider(color = StudioBorder)

    // Main Timeline Tracks + Bottom-Right Bezier Curve Box
    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
      Column(modifier = Modifier.weight(if (isCompact) 1f else 0.78f).fillMaxHeight()) {
        // AutoKey + Actions pills & Frame Ruler (0, 5, 10, ..., 120)
        Row(
          modifier = Modifier.fillMaxWidth().height(24.dp).background(StudioBgDeep),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.width(142.dp).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(3.dp))
                  .background(if (autoKey) StudioSurfaceCard else StudioBgDeep)
                  .border(1.dp, if (autoKey) StudioCyan else StudioBorderBright, RoundedCornerShape(3.dp))
                  .clickable(onClick = onToggleAutoKey)
                  .padding(horizontal = 6.dp, vertical = 2.dp)
                  .testTag("btn_autokey")
            ) {
              Text(
                text = "AutoKey",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = if (autoKey) StudioTextPrimary else StudioTextMuted,
              )
            }
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(3.dp))
                  .background(if (showActionsStrip) StudioCrimson.copy(alpha = 0.2f) else StudioSurfaceCard)
                  .border(1.dp, if (showActionsStrip) StudioCrimson else StudioBorderBright, RoundedCornerShape(3.dp))
                  .clickable { showActionsStrip = !showActionsStrip }
                  .padding(horizontal = 6.dp, vertical = 2.dp)
                  .testTag("btn_timeline_actions")
            ) {
              Text(
                text = "Actions",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = StudioTextSecondary,
              )
            }
          }

          Box(
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .pointerInput(totalFrames) {
                  detectTapGestures { offset ->
                    val f = (offset.x / size.width.coerceAtLeast(1)) * totalFrames
                    onScrubFrame(f)
                  }
                }
                .pointerInput(totalFrames) {
                  detectDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.coerceAtLeast(1)) * totalFrames
                    onScrubFrame(f)
                  }
                }
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val laneW = size.width.coerceAtLeast(1f)
              for (f in 0..totalFrames step 5) {
                val x = (f / totalFrames.toFloat()) * laneW
                val major = f % 10 == 0
                drawLine(
                  color = if (major) StudioBorderBright else StudioBorder,
                  start = Offset(x, if (major) size.height * 0.45f else size.height * 0.7f),
                  end = Offset(x, size.height),
                  strokeWidth = 1f,
                )
              }
              val playX = (currentFrame / totalFrames.toFloat()) * laneW
              drawLine(
                color = StudioCrimson,
                start = Offset(playX, 0f),
                end = Offset(playX, size.height),
                strokeWidth = 2.5f,
              )
              drawRect(
                color = StudioCrimson,
                topLeft = Offset((playX - 14f).coerceIn(0f, laneW - 28f), 1f),
                size = androidx.compose.ui.geometry.Size(28f, 14f),
              )
            }
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) {
              listOf(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120).forEach { mark ->
                Text(
                  text = mark.toString(),
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 9.sp,
                  color = StudioTextMuted,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
        HorizontalDivider(color = StudioBorder)

        // Track Rows
        val sortedLayers = layers.sortedByDescending { it.zIndex }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
          items(sortedLayers, key = { it.id }) { layer ->
            val isSelLayer = layer.id == selectedLayerId
            val trackKfs = keyframes.filter { it.layerId == layer.id }.sortedBy { it.frame }
            val hasKfs = trackKfs.isNotEmpty()

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .height(24.dp)
                  .background(if (isSelLayer) StudioSurfaceCard else StudioPanelBg)
                  .clickable { onSelectLayer(layer.id) },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.width(142.dp).fillMaxHeight().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.size(6.dp)
                      .clip(CircleShape)
                      .background(if (hasKfs) StudioCrimson else StudioTextMuted)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = layer.name,
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 10.sp,
                  color = if (isSelLayer) StudioTextPrimary else StudioTextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Box(
                modifier =
                  Modifier.weight(1f)
                    .fillMaxHeight()
                    .pointerInput(trackKfs, totalFrames) {
                      detectTapGestures { offset ->
                        val clickedFrame = (offset.x / size.width.coerceAtLeast(1)) * totalFrames
                        val hit = trackKfs.minByOrNull { abs(it.frame - clickedFrame) }
                        if (hit != null && abs(hit.frame - clickedFrame) < 6f) {
                          onSelectKeyframe(hit)
                        } else {
                          onSelectLayer(layer.id)
                          onScrubFrame(clickedFrame)
                        }
                      }
                    }
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val w = size.width
                  val cy = size.height * 0.5f

                  drawLine(
                    color = StudioBorder,
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 1f,
                  )

                  for (i in 0 until trackKfs.size - 1) {
                    val x1 = (trackKfs[i].frame / totalFrames.toFloat()) * w
                    val x2 = (trackKfs[i + 1].frame / totalFrames.toFloat()) * w
                    val segmentActive = currentFrame >= trackKfs[i].frame && currentFrame <= trackKfs[i + 1].frame
                    drawLine(
                      color = if (segmentActive || i == 0) StudioCrimson.copy(alpha = 0.8f) else StudioTextMuted.copy(alpha = 0.4f),
                      start = Offset(x1, cy),
                      end = Offset(x2, cy),
                      strokeWidth = 2f,
                    )
                  }

                  trackKfs.forEach { kf ->
                    val x = (kf.frame / totalFrames.toFloat()) * w
                    val isSelKf = kf.id == selectedKeyframeId
                    val r = if (isSelKf) 5.5f else 4.5f
                    val diamond =
                      Path().apply {
                        moveTo(x, cy - r)
                        lineTo(x + r, cy)
                        lineTo(x, cy + r)
                        lineTo(x - r, cy)
                        close()
                      }
                    drawPath(diamond, color = if (isSelKf) StudioCrimson else Color(0xFFCBD5E1))
                  }

                  val playX = (currentFrame / totalFrames.toFloat()) * w
                  drawLine(
                    color = StudioCrimson,
                    start = Offset(playX, 0f),
                    end = Offset(playX, size.height),
                    strokeWidth = 1.6f,
                  )
                }
              }
            }
            HorizontalDivider(color = StudioBorder.copy(alpha = 0.45f))
          }
        }
      }

      // Interactive Cubic Bezier Curve Editor (bottom-right box matching Image 1)
      if (!isCompact) {
        BezierCurveEditorBox(
          modifier = Modifier.weight(0.22f).fillMaxHeight().border(1.dp, StudioBorder),
          easing = activeEasing,
          onUpdateEasing = onUpdateEasing,
        )
      }
    }

    if (isCompact) {
      HorizontalDivider(color = StudioBorder)
      BezierCurveEditorBox(
        modifier = Modifier.fillMaxWidth().height(84.dp),
        easing = activeEasing,
        onUpdateEasing = onUpdateEasing,
      )
    }
  }
}

@Composable
fun BezierCurveEditorBox(
  modifier: Modifier = Modifier,
  easing: BezierEasing,
  onUpdateEasing: (BezierEasing) -> Unit,
) {
  var draggingHandle by remember { mutableStateOf(0) }

  Column(modifier = modifier.background(StudioBgDeep).padding(5.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      EasingMiniPill("Lin") { onUpdateEasing(BezierEasing.Linear) }
      EasingMiniPill("Ease") { onUpdateEasing(BezierEasing.EaseInOut) }
      EasingMiniPill("S-Crv") { onUpdateEasing(BezierEasing.FluidSCurve) }
      EasingMiniPill("Spr") { onUpdateEasing(BezierEasing.OvershootSpring) }
    }
    Spacer(Modifier.height(4.dp))

    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .clip(RoundedCornerShape(4.dp))
          .background(StudioPanelBg)
          .border(1.dp, StudioBorder, RoundedCornerShape(4.dp))
          .pointerInput(easing) {
            detectDragGestures(
              onDragStart = { start ->
                val pad = 10f
                val w = (size.width - pad * 2).coerceAtLeast(1f)
                val h = (size.height - pad * 2).coerceAtLeast(1f)
                val p1Screen = Offset(pad + easing.p1x * w, pad + (1f - easing.p1y) * h)
                val p2Screen = Offset(pad + easing.p2x * w, pad + (1f - easing.p2y) * h)
                val d1 = hypot(start.x - p1Screen.x, start.y - p1Screen.y)
                val d2 = hypot(start.x - p2Screen.x, start.y - p2Screen.y)
                draggingHandle = if (d1 <= d2) 1 else 2
              },
              onDrag = { change, _ ->
                change.consume()
                val pad = 10f
                val w = (size.width - pad * 2).coerceAtLeast(1f)
                val h = (size.height - pad * 2).coerceAtLeast(1f)
                val nx = ((change.position.x - pad) / w).coerceIn(0.02f, 0.98f)
                val ny = (1f - (change.position.y - pad) / h).coerceIn(-0.4f, 1.5f)
                if (draggingHandle == 1) {
                  onUpdateEasing(easing.copy(p1x = nx, p1y = ny))
                } else {
                  onUpdateEasing(easing.copy(p2x = nx, p2y = ny))
                }
              },
              onDragEnd = { draggingHandle = 0 },
            )
          }
          .testTag("bezier_curve_canvas")
    ) {
      val pad = 10f
      val w = (size.width - pad * 2).coerceAtLeast(1f)
      val h = (size.height - pad * 2).coerceAtLeast(1f)

      for (i in 1..3) {
        val gx = pad + w * (i / 4f)
        val gy = pad + h * (i / 4f)
        drawLine(StudioBorder, Offset(gx, pad), Offset(gx, pad + h), 0.8f)
        drawLine(StudioBorder, Offset(pad, gy), Offset(pad + w, gy), 0.8f)
      }

      val p0 = Offset(pad, pad + h)
      val p3 = Offset(pad + w, pad)
      val p1 = Offset(pad + easing.p1x * w, pad + (1f - easing.p1y) * h)
      val p2 = Offset(pad + easing.p2x * w, pad + (1f - easing.p2y) * h)

      drawLine(StudioCyan.copy(alpha = 0.55f), p0, p1, strokeWidth = 1.4f)
      drawLine(StudioCrimson.copy(alpha = 0.55f), p3, p2, strokeWidth = 1.4f)

      val curvePath =
        Path().apply {
          moveTo(p0.x, p0.y)
          cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
        }
      drawPath(curvePath, color = StudioTextPrimary, style = Stroke(width = 2.2f, cap = StrokeCap.Round))

      drawCircle(color = StudioCyan, radius = 5f, center = p1)
      drawCircle(color = StudioCrimson, radius = 5f, center = p2)
    }
  }
}

@Composable
private fun EasingMiniPill(label: String, onClick: () -> Unit) {
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(3.dp))
        .background(StudioSurfaceCard)
        .border(1.dp, StudioBorder, RoundedCornerShape(3.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 5.dp, vertical = 2.dp)
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = StudioCyan)
  }
}

@Composable
private fun TimelineMiniAction(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  accent: Color,
  tag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(3.dp))
        .background(StudioBgDeep)
        .border(1.dp, StudioBorderBright, RoundedCornerShape(3.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 2.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(12.dp))
    Text(text = label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = StudioTextPrimary)
  }
}
