package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.StudioTab
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderBright
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioSurfaceCard
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@Composable
fun StudioHeaderBar(
  activeTab: StudioTab,
  sourceLabel: String,
  isPlaying: Boolean,
  physicsEnabled: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  isCompact: Boolean,
  onSelectTab: (StudioTab) -> Unit,
  onAutoDecompose: () -> Unit,
  onGenerateRig: () -> Unit,
  onTogglePhysics: () -> Unit,
  onTogglePlay: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onSaveJsonProject: () -> Unit,
  onLoadJsonProject: () -> Unit,
  onResetDemoRig: () -> Unit,
) {
  var fileMenuExpanded by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxWidth().background(StudioPanelBg)) {
    // Top Window-Style Title Bar (compact, matching Image 1)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0xFF16191F))
          .padding(horizontal = 10.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.size(16.dp)
              .clip(CircleShape)
              .background(StudioCrimson.copy(alpha = 0.25f))
              .border(1.5.dp, StudioCrimson, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(StudioCyan))
        }
        Spacer(Modifier.width(7.dp))
        Text(
          text = "KINECUT VECTOR ANIMATOR v2.4",
          style = MaterialTheme.typography.labelMedium,
          fontSize = 11.sp,
          color = StudioTextPrimary,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.6.sp,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onUndo,
          enabled = canUndo,
          modifier = Modifier.size(26.dp).testTag("undo_button"),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Undo,
            contentDescription = "Undo",
            tint = if (canUndo) StudioTextPrimary else StudioTextMuted,
            modifier = Modifier.size(15.dp),
          )
        }
        IconButton(
          onClick = onRedo,
          enabled = canRedo,
          modifier = Modifier.size(26.dp).testTag("redo_button"),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Redo,
            contentDescription = "Redo",
            tint = if (canRedo) StudioTextPrimary else StudioTextMuted,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }

    // Menu Strip: File | Import Image | Cut-out & Decompose | Rig Puppet | Animate | Physics & Springs | Export GIF/PNG/MP4
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(StudioPanelBg)
          .padding(horizontal = 8.dp, vertical = 2.dp)
          .horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box {
        Column(
          modifier =
            Modifier.clip(RoundedCornerShape(4.dp))
              .clickable { fileMenuExpanded = true }
              .padding(horizontal = 9.dp, vertical = 4.dp)
              .testTag("menu_file"),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = "File",
            style = MaterialTheme.typography.labelMedium,
            color = StudioTextSecondary,
          )
          Spacer(Modifier.height(2.dp))
          Box(modifier = Modifier.width(20.dp).height(2.dp).background(Color.Transparent))
        }

        DropdownMenu(
          expanded = fileMenuExpanded,
          onDismissRequest = { fileMenuExpanded = false },
          containerColor = StudioSurfaceCard,
        ) {
          DropdownMenuItem(
            text = { Text("Save Project JSON", color = StudioTextPrimary) },
            leadingIcon = { Icon(Icons.Default.Save, contentDescription = null, tint = StudioCyan) },
            onClick = {
              fileMenuExpanded = false
              onSaveJsonProject()
            },
          )
          DropdownMenuItem(
            text = { Text("Load Project JSON", color = StudioTextPrimary) },
            leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, tint = StudioCyan) },
            onClick = {
              fileMenuExpanded = false
              onLoadJsonProject()
            },
          )
          DropdownMenuItem(
            text = { Text("Reset Demo Rig", color = StudioTextPrimary) },
            leadingIcon = { Icon(Icons.Default.RestartAlt, contentDescription = null, tint = StudioCrimson) },
            onClick = {
              fileMenuExpanded = false
              onResetDemoRig()
            },
          )
        }
      }

      StudioTab.entries.forEach { tab ->
        val selected = tab == activeTab
        val labelText =
          when (tab) {
            StudioTab.IMPORT -> "Import Image"
            StudioTab.EXPORT -> "Export GIF/PNG/MP4"
            else -> tab.label
          }
        Column(
          modifier =
            Modifier.clip(RoundedCornerShape(4.dp))
              .clickable { onSelectTab(tab) }
              .padding(horizontal = 9.dp, vertical = 4.dp)
              .testTag("tab_${tab.name.lowercase()}"),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = labelText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) StudioTextPrimary else StudioTextSecondary,
          )
          Spacer(Modifier.height(2.dp))
          Box(
            modifier =
              Modifier.width(28.dp)
                .height(2.dp)
                .background(if (selected) StudioCrimson else Color.Transparent)
          )
        }
      }
    }

    HorizontalDivider(color = StudioBorder, thickness = 1.dp)

    // Secondary Sub-Toolbar: Imported: <source> + 4 Quick Pipeline Buttons
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(StudioBgDeep)
          .padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      if (!isCompact) {
        Text(
          text = "Imported: $sourceLabel",
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 10.dp),
        )
      }

      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StudioQuickButton(
          label = "AUTO-DECOMPOSE PARTS",
          icon = Icons.Default.AutoAwesome,
          accent = StudioCyan,
          active = false,
          tag = "btn_auto_decompose",
          onClick = onAutoDecompose,
        )
        StudioQuickButton(
          label = "GENERATE RIG",
          icon = Icons.Default.AutoFixHigh,
          accent = StudioCyan,
          active = false,
          tag = "btn_generate_rig",
          onClick = onGenerateRig,
        )
        StudioQuickButton(
          label = if (physicsEnabled) "APPLY SPRING PHYSICS" else "SPRING PHYSICS OFF",
          icon = Icons.Default.Waves,
          accent = if (physicsEnabled) StudioEmerald else StudioTextSecondary,
          active = physicsEnabled,
          tag = "btn_toggle_physics",
          onClick = onTogglePhysics,
        )
        StudioQuickButton(
          label = if (isPlaying) "PAUSE" else "PLAY PREVIEW",
          icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          accent = if (isPlaying) StudioCrimson else StudioTextPrimary,
          active = isPlaying,
          tag = "btn_play_preview",
          onClick = onTogglePlay,
        )
      }
    }
    HorizontalDivider(color = StudioBorder, thickness = 1.dp)
  }
}

@Composable
private fun StudioQuickButton(
  label: String,
  icon: ImageVector,
  accent: Color,
  active: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(4.dp))
        .background(if (active) accent.copy(alpha = 0.16f) else StudioSurfaceCard)
        .border(1.dp, if (active) accent else StudioBorderBright, RoundedCornerShape(4.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 9.dp, vertical = 5.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 10.sp,
      color = StudioTextPrimary,
      fontWeight = FontWeight.SemiBold,
    )
  }
}
