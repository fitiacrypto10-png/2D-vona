package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PhysicsConfig
import com.example.model.PhysicsPreset
import com.example.model.PuppetLayer
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderBright
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioSurfaceCard
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.roundToInt

@Composable
fun LayersInspectorPanel(
  modifier: Modifier = Modifier,
  layers: List<PuppetLayer>,
  selectedLayerId: String?,
  soloLayerId: String?,
  onSelectLayer: (String) -> Unit,
  onToggleVisibility: (String) -> Unit,
  onToggleLock: (String) -> Unit,
  onMoveZOrder: (String, Boolean) -> Unit,
  onDuplicateLayer: () -> Unit,
  onDeleteLayer: () -> Unit,
  onAddPartLayer: () -> Unit,
  onReplaceSprite: (String) -> Unit,
  onAiRedoLayer: (String) -> Unit,
  onToggleSolo: (String) -> Unit,
  onUpdateLayer: (String, (PuppetLayer) -> PuppetLayer) -> Unit,
) {
  val sorted = layers.sortedByDescending { it.zIndex }
  var expandedLayerId by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = modifier.background(StudioPanelBg).border(1.dp, StudioBorder)
  ) {
    // Title Strip
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "LAYERS / PUPPET PARTS",
        style = MaterialTheme.typography.labelMedium,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = StudioTextPrimary,
      )
      if (soloLayerId != null) {
        Text(
          text = "SOLO",
          style = MaterialTheme.typography.labelSmall,
          fontSize = 9.sp,
          color = StudioCrimson,
          fontWeight = FontWeight.Bold,
          modifier =
            Modifier.clip(RoundedCornerShape(3.dp))
              .background(StudioCrimson.copy(alpha = 0.16f))
              .clickable { onToggleSolo(soloLayerId) }
              .padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }

    // Icon Action Strip (+, Copy, Up, Down, Trash | Solo, Expand Inspector)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(StudioBgDeep.copy(alpha = 0.55f))
          .padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onAddPartLayer, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.Add, contentDescription = "Add part", tint = StudioTextSecondary, modifier = Modifier.size(15.dp))
        }
        IconButton(onClick = onDuplicateLayer, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate layer", tint = StudioTextSecondary, modifier = Modifier.size(14.dp))
        }
        IconButton(
          onClick = { selectedLayerId?.let { onMoveZOrder(it, true) } },
          modifier = Modifier.size(26.dp),
        ) {
          Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = StudioTextSecondary, modifier = Modifier.size(14.dp))
        }
        IconButton(
          onClick = { selectedLayerId?.let { onMoveZOrder(it, false) } },
          modifier = Modifier.size(26.dp),
        ) {
          Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = StudioTextSecondary, modifier = Modifier.size(14.dp))
        }
        IconButton(onClick = onDeleteLayer, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.Delete, contentDescription = "Delete layer", tint = StudioCrimson, modifier = Modifier.size(14.dp))
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = { selectedLayerId?.let(onToggleSolo) },
          modifier = Modifier.size(26.dp),
        ) {
          Icon(
            Icons.Default.FilterCenterFocus,
            contentDescription = "Solo selected layer",
            tint = if (soloLayerId != null) StudioCyan else StudioTextSecondary,
            modifier = Modifier.size(15.dp),
          )
        }
        IconButton(
          onClick = {
            val target = selectedLayerId ?: sorted.firstOrNull()?.id
            expandedLayerId = if (expandedLayerId == target) null else target
          },
          modifier = Modifier.size(26.dp),
        ) {
          Icon(
            Icons.Default.Settings,
            contentDescription = "Layer transform settings",
            tint = if (expandedLayerId != null) StudioCyan else StudioTextSecondary,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }

    HorizontalDivider(color = StudioBorder)

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(5.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      itemsIndexed(sorted, key = { _, item -> item.id }) { idx, layer ->
        val isSelected = layer.id == selectedLayerId
        val isExpanded = layer.id == expandedLayerId

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(5.dp))
              .background(if (isSelected) StudioSurfaceElevated else StudioSurfaceCard)
              .border(
                1.dp,
                if (isSelected) StudioCrimson else StudioBorder,
                RoundedCornerShape(5.dp),
              )
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { onSelectLayer(layer.id) }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("layer_row_${layer.id}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(7.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) StudioCrimson else StudioCrimson.copy(alpha = 0.75f))
            )
            Icon(
              imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
              contentDescription = "Expand layer controls",
              tint = StudioTextMuted,
              modifier =
                Modifier.size(16.dp).clickable {
                  onSelectLayer(layer.id)
                  expandedLayerId = if (isExpanded) null else layer.id
                },
            )
            Spacer(Modifier.width(3.dp))
            Box(
              modifier =
                Modifier.size(30.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(StudioBgDeep)
                  .border(1.dp, StudioBorder, RoundedCornerShape(4.dp)),
              contentAlignment = Alignment.Center,
            ) {
              layer.bitmap?.let { bmp ->
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = layer.name,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize().padding(2.dp),
                )
              }
            }
            Spacer(Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Layer ${String.format("%02d", idx + 1)}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = StudioTextSecondary,
              )
              Text(
                text = layer.name,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 11.sp,
                color = StudioTextPrimary,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            IconButton(onClick = { onToggleVisibility(layer.id) }, modifier = Modifier.size(24.dp)) {
              Icon(
                if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = "Toggle visibility",
                tint = if (layer.visible) StudioTextPrimary else StudioTextMuted,
                modifier = Modifier.size(14.dp),
              )
            }
            IconButton(onClick = { onToggleLock(layer.id) }, modifier = Modifier.size(24.dp)) {
              Icon(
                if (layer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = "Toggle lock",
                tint = if (layer.locked) StudioCrimson else StudioTextMuted,
                modifier = Modifier.size(13.dp),
              )
            }
          }

          // Inline Expandable Layer Inspector (keeps all 8 layers visible by default like Image 1)
          AnimatedVisibility(visible = isExpanded) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .background(StudioBgDeep)
                  .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                OutlinedButton(
                  onClick = { onAiRedoLayer(layer.id) },
                  modifier = Modifier.weight(1f).height(28.dp),
                ) {
                  Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = if (layer.aiValidated) StudioEmerald else StudioCyan,
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    if (layer.aiValidated) "Refaire (Validé)" else "Refaire (IA)",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = if (layer.aiValidated) StudioEmerald else StudioCyan,
                  )
                }
                OutlinedButton(
                  onClick = { onReplaceSprite(layer.id) },
                  modifier = Modifier.weight(1f).height(28.dp),
                ) {
                  Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Swap PNG", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                }
              }
              CompactSliderRow(
                label = "Opacity ${(layer.opacity * 100).roundToInt()}%",
                value = layer.opacity,
                range = 0f..1f,
                onChange = { v -> onUpdateLayer(layer.id) { it.copy(opacity = v) } },
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                  CompactSliderRow(
                    label = "Pivot X ${(layer.pivotX * 100).roundToInt()}%",
                    value = layer.pivotX,
                    range = 0f..1f,
                    onChange = { v -> onUpdateLayer(layer.id) { it.copy(pivotX = v) } },
                  )
                }
                Box(modifier = Modifier.weight(1f)) {
                  CompactSliderRow(
                    label = "Pivot Y ${(layer.pivotY * 100).roundToInt()}%",
                    value = layer.pivotY,
                    range = 0f..1f,
                    onChange = { v -> onUpdateLayer(layer.id) { it.copy(pivotY = v) } },
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text("S-Curve", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = StudioTextSecondary)
                  Spacer(Modifier.width(4.dp))
                  Switch(
                    checked = layer.sCurveEnabled,
                    onCheckedChange = { c -> onUpdateLayer(layer.id) { it.copy(sCurveEnabled = c) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = StudioCyan),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun PhysicsAndPresetsPanel(
  modifier: Modifier = Modifier,
  physics: PhysicsConfig,
  onUpdatePhysics: ((PhysicsConfig) -> PhysicsConfig) -> Unit,
  onApplyPreset: (PhysicsPreset) -> Unit,
) {
  var expandedRowIdx by remember { mutableIntStateOf(-1) }

  Column(
    modifier =
      modifier
        .background(StudioPanelBg)
        .border(1.dp, StudioBorder)
        .verticalScroll(rememberScrollState())
  ) {
    // Header matching Image 1
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "ANIMATION PRESETS / PHYSICS",
        style = MaterialTheme.typography.labelMedium,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = StudioTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(if (physics.enabled) StudioEmerald.copy(alpha = 0.2f) else StudioBgDeep)
            .border(1.dp, if (physics.enabled) StudioEmerald else StudioBorder, RoundedCornerShape(4.dp))
            .clickable { onUpdatePhysics { it.copy(enabled = !it.enabled) } }
            .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = if (physics.enabled) "ON" else "OFF",
          style = MaterialTheme.typography.labelSmall,
          fontSize = 9.sp,
          color = if (physics.enabled) StudioEmerald else StudioTextMuted,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    // Mini Toolbar: +, Edit, Move, and Refresh button
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(StudioBgDeep.copy(alpha = 0.55f))
          .padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
          Icons.Default.Add,
          contentDescription = "Apply Losyash Spring",
          tint = StudioTextSecondary,
          modifier = Modifier.size(16.dp).clickable { onApplyPreset(PhysicsPreset.LOSYASH_SPRING) },
        )
        Icon(
          Icons.Default.Edit,
          contentDescription = "Toggle slider editor",
          tint = if (expandedRowIdx >= 0) StudioCyan else StudioTextSecondary,
          modifier = Modifier.size(15.dp).clickable { expandedRowIdx = if (expandedRowIdx >= 0) -1 else 0 },
        )
        Icon(
          Icons.Default.OpenWith,
          contentDescription = "Apply Wind Gusts",
          tint = StudioTextSecondary,
          modifier = Modifier.size(15.dp).clickable { onApplyPreset(PhysicsPreset.WINDY_HAIR) },
        )
      }

      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(StudioSurfaceCard)
            .border(1.dp, StudioBorderBright, RoundedCornerShape(4.dp))
            .clickable { onApplyPreset(PhysicsPreset.LOSYASH_SPRING) }
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Default.Refresh, contentDescription = "Refresh physics", tint = StudioTextSecondary, modifier = Modifier.size(12.dp))
        Text("Refresh", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = StudioTextPrimary)
      }
    }

    HorizontalDivider(color = StudioBorder)

    // 6 Exact Rows Matching Image 1 (tap to apply/expand inline live slider)
    Column(
      modifier = Modifier.fillMaxWidth().padding(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      PhysicsFeatureRow(
        icon = Icons.Default.Waves,
        title = "Losyash Spring",
        valueBadge = "k=${physics.stiffness.roundToInt()}",
        active = physics.activePreset == PhysicsPreset.LOSYASH_SPRING.title,
        expanded = expandedRowIdx == 0,
        tag = "preset_losyash_spring",
        onClick = {
          onApplyPreset(PhysicsPreset.LOSYASH_SPRING)
          expandedRowIdx = if (expandedRowIdx == 0) -1 else 0
        },
      ) {
        CompactSliderRow(
          label = "Spring Stiffness (k): ${physics.stiffness.roundToInt()}",
          value = physics.stiffness,
          range = 30f..300f,
          onChange = { v -> onUpdatePhysics { it.copy(stiffness = v, activePreset = "Custom") } },
        )
      }

      PhysicsFeatureRow(
        icon = Icons.Default.Timeline,
        title = "Fluid S-Curve",
        valueBadge = "${(physics.sCurveFollowThrough * 100).roundToInt()}%",
        active = physics.activePreset == PhysicsPreset.FLUID_S_CURVE.title,
        expanded = expandedRowIdx == 1,
        tag = "preset_fluid_s_curve",
        onClick = {
          onApplyPreset(PhysicsPreset.FLUID_S_CURVE)
          expandedRowIdx = if (expandedRowIdx == 1) -1 else 1
        },
      ) {
        CompactSliderRow(
          label = "S-Curve Follow-Through: ${(physics.sCurveFollowThrough * 100).roundToInt()}%",
          value = physics.sCurveFollowThrough,
          range = 0f..1.4f,
          onChange = { v -> onUpdatePhysics { it.copy(sCurveFollowThrough = v, activePreset = "Custom") } },
        )
      }

      PhysicsFeatureRow(
        icon = Icons.Default.WaterDrop,
        title = "Idle Breathing",
        valueBadge = "${(physics.idleBreathing * 100).roundToInt()}%",
        active = physics.activePreset == PhysicsPreset.IDLE_BREATHING.title,
        expanded = expandedRowIdx == 2,
        tag = "preset_idle_breathing",
        onClick = {
          onApplyPreset(PhysicsPreset.IDLE_BREATHING)
          expandedRowIdx = if (expandedRowIdx == 2) -1 else 2
        },
      ) {
        CompactSliderRow(
          label = "Idle Breathing: ${(physics.idleBreathing * 100).roundToInt()}%",
          value = physics.idleBreathing,
          range = 0f..1.5f,
          onChange = { v -> onUpdatePhysics { it.copy(idleBreathing = v, activePreset = "Custom") } },
        )
      }

      PhysicsFeatureRow(
        icon = Icons.Default.Sync,
        title = "Halo Rotation Speed",
        valueBadge = "${physics.haloRotationSpeed.roundToInt()}°/s",
        active = expandedRowIdx == 3,
        expanded = expandedRowIdx == 3,
        tag = "row_halo_speed",
        onClick = { expandedRowIdx = if (expandedRowIdx == 3) -1 else 3 },
      ) {
        CompactSliderRow(
          label = "Halo Rotation Speed: ${physics.haloRotationSpeed.roundToInt()}°/s",
          value = physics.haloRotationSpeed,
          range = 0f..90f,
          onChange = { v -> onUpdatePhysics { it.copy(haloRotationSpeed = v, activePreset = "Custom") } },
        )
      }

      PhysicsFeatureRow(
        icon = Icons.Default.Air,
        title = "Wind Velocity",
        valueBadge = "${physics.windVelocity.roundToInt()}",
        active = expandedRowIdx == 4 || physics.activePreset == PhysicsPreset.WINDY_HAIR.title,
        expanded = expandedRowIdx == 4,
        tag = "row_wind_velocity",
        onClick = { expandedRowIdx = if (expandedRowIdx == 4) -1 else 4 },
      ) {
        CompactSliderRow(
          label = "Wind Velocity: ${physics.windVelocity.roundToInt()}",
          value = physics.windVelocity,
          range = 0f..90f,
          onChange = { v -> onUpdatePhysics { it.copy(windVelocity = v, activePreset = "Custom") } },
        )
        CompactSliderRow(
          label = "Wind Turbulence: ${(physics.windTurbulence * 100).roundToInt()}%",
          value = physics.windTurbulence,
          range = 0f..1f,
          onChange = { v -> onUpdatePhysics { it.copy(windTurbulence = v, activePreset = "Custom") } },
        )
      }

      PhysicsFeatureRow(
        icon = Icons.Default.Tune,
        title = "Damping",
        valueBadge = "c=${String.format("%.1f", physics.damping)}",
        active = expandedRowIdx == 5,
        expanded = expandedRowIdx == 5,
        tag = "row_damping",
        onClick = { expandedRowIdx = if (expandedRowIdx == 5) -1 else 5 },
      ) {
        CompactSliderRow(
          label = "Damping (c): ${String.format("%.1f", physics.damping)}",
          value = physics.damping,
          range = 2f..30f,
          onChange = { v -> onUpdatePhysics { it.copy(damping = v, activePreset = "Custom") } },
        )
      }
    }
  }
}

@Composable
private fun PhysicsFeatureRow(
  icon: ImageVector,
  title: String,
  valueBadge: String,
  active: Boolean,
  expanded: Boolean,
  tag: String,
  onClick: () -> Unit,
  content: @Composable () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(5.dp))
        .background(if (active || expanded) StudioSurfaceElevated else StudioSurfaceCard)
        .border(1.dp, if (active || expanded) StudioCyan else StudioBorder, RoundedCornerShape(5.dp))
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable(onClick = onClick)
          .padding(horizontal = 8.dp, vertical = 6.dp)
          .testTag(tag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          icon,
          contentDescription = title,
          tint = if (active || expanded) StudioCyan else StudioTextSecondary,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          fontSize = 11.sp,
          color = StudioTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = valueBadge,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 9.sp,
        color = if (active || expanded) StudioCyan else StudioTextMuted,
      )
    }

    AnimatedVisibility(visible = expanded) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(StudioBgDeep)
            .padding(horizontal = 8.dp, vertical = 5.dp)
      ) {
        content()
      }
    }
  }
}

@Composable
fun PartDecompositionPreviewGrid(
  modifier: Modifier = Modifier,
  layers: List<PuppetLayer>,
  selectedLayerId: String?,
  soloLayerId: String?,
  onSelectLayer: (String) -> Unit,
  onToggleSolo: (String) -> Unit,
  onReplaceSprite: (String) -> Unit,
  onAiExtractLayer: (String) -> Unit,
) {
  val sorted = layers.sortedByDescending { it.zIndex }
  Column(
    modifier = modifier.background(StudioPanelBg).border(1.dp, StudioBorder).padding(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "PART DECOMPOSITION PREVIEW",
        style = MaterialTheme.typography.labelMedium,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = StudioTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${sorted.size}",
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        color = StudioCyan,
      )
    }
    Spacer(Modifier.height(6.dp))

    val rows = sorted.chunked(4)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
      rows.forEach { rowItems ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          rowItems.forEach { layer ->
            val selected = layer.id == selectedLayerId
            val solo = layer.id == soloLayerId
            Box(
              modifier =
                Modifier.weight(1f)
                  .aspectRatio(1f)
                  .clip(RoundedCornerShape(5.dp))
                  .background(StudioBgDeep)
                  .border(
                    1.2.dp,
                    when {
                      solo -> StudioCrimson
                      selected -> StudioCyan
                      else -> StudioBorder
                    },
                    RoundedCornerShape(5.dp),
                  )
                  .clickable { onSelectLayer(layer.id) }
                  .testTag("part_preview_${layer.id}"),
            ) {
              layer.bitmap?.let { bmp ->
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = layer.name,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize().padding(4.dp),
                )
              }
              if (selected || solo) {
                Row(
                  modifier = Modifier.align(Alignment.TopEnd).padding(2.dp),
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.clip(RoundedCornerShape(2.dp))
                        .background(
                          if (layer.aiValidated) StudioEmerald.copy(alpha = 0.28f)
                          else StudioCyan.copy(alpha = 0.25f)
                        )
                        .clickable { onAiExtractLayer(layer.id) }
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                  ) {
                    Text(
                      if (layer.aiValidated) "✓" else "IA",
                      style = MaterialTheme.typography.labelSmall,
                      fontSize = 8.sp,
                      color = if (layer.aiValidated) StudioEmerald else StudioCyan,
                    )
                  }
                  Box(
                    modifier =
                      Modifier.clip(RoundedCornerShape(2.dp))
                        .background(if (solo) StudioCrimson else StudioSurfaceCard.copy(alpha = 0.85f))
                        .clickable { onToggleSolo(layer.id) }
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                  ) {
                    Text("S", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = StudioTextPrimary)
                  }
                  Box(
                    modifier =
                      Modifier.clip(RoundedCornerShape(2.dp))
                        .background(StudioSurfaceCard.copy(alpha = 0.85f))
                        .clickable { onReplaceSprite(layer.id) }
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                  ) {
                    Text("↻", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = StudioCyan)
                  }
                }
              }
            }
          }
          repeat(4 - rowItems.size) {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun CompactSliderRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit,
) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 10.sp,
      color = StudioTextSecondary,
    )
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onChange,
      valueRange = range,
      modifier = Modifier.height(22.dp),
      colors =
        SliderDefaults.colors(
          thumbColor = StudioCyan,
          activeTrackColor = StudioCyan,
          inactiveTrackColor = StudioBorderBright,
        ),
    )
  }
}
