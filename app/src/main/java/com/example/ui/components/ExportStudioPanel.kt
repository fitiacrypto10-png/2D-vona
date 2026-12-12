package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ExportFormat
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioSurfaceCard
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.viewmodel.ExportState
import kotlin.math.roundToInt

@Composable
fun ExportStudioPanel(
  modifier: Modifier = Modifier,
  totalFrames: Int,
  fps: Int,
  layerCount: Int,
  exportState: ExportState,
  onExport: (ExportFormat) -> Unit,
  onImportJson: () -> Unit,
  onShareLastExport: () -> Unit,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize().background(StudioPanelBg).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      StudioSectionCard(title = "RENDER & EXPORT PIPELINE") {
        Text(
          text = "$totalFrames frames @ $fps FPS • $layerCount puppet layers (with active spring physics & S-curve mesh)",
          style = MaterialTheme.typography.bodySmall,
          color = StudioTextSecondary,
        )
        if (exportState.isExporting) {
          Spacer(Modifier.height(10.dp))
          Text(
            text = "${exportState.message ?: "Rendering..."} (${(exportState.progress * 100).roundToInt()}%)",
            style = MaterialTheme.typography.labelSmall,
            color = StudioCyan,
          )
          Spacer(Modifier.height(4.dp))
          LinearProgressIndicator(
            progress = { exportState.progress },
            modifier = Modifier.fillMaxWidth(),
            color = StudioCyan,
            trackColor = StudioBgDeep,
          )
        } else if (exportState.message != null) {
          Spacer(Modifier.height(8.dp))
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(StudioEmerald.copy(alpha = 0.14f))
                .border(1.dp, StudioEmerald, RoundedCornerShape(6.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = exportState.message,
              style = MaterialTheme.typography.labelSmall,
              color = StudioTextPrimary,
              modifier = Modifier.weight(1f),
            )
            if (exportState.lastExportedFile != null) {
              OutlinedButton(onClick = onShareLastExport) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share")
              }
            }
          }
        }
      }
    }

    val exportOptions =
      listOf(
        Triple(
          ExportFormat.PNG_ZIP,
          "Transparent ARGB PNG frames packaged in a ZIP archive",
          Icons.Default.FolderZip,
        ),
        Triple(
          ExportFormat.GIF,
          "Looping animated GIF89a ready for social preview",
          Icons.Default.GifBox,
        ),
        Triple(
          ExportFormat.MP4,
          "Hardware/codec H.264 MP4 video at project FPS",
          Icons.Default.Movie,
        ),
        Triple(
          ExportFormat.SPRITE_SHEET,
          "24-cell transparent PNG grid sprite sheet for game engines",
          Icons.Default.GridOn,
        ),
        Triple(
          ExportFormat.PROJECT_JSON,
          "Full rig, keyframes, curves, physics & embedded layer sprites",
          Icons.Default.Code,
        ),
      )

    items(exportOptions, key = { it.first.name }) { (format, desc, icon) ->
      ExportFormatCard(
        format = format,
        description = desc,
        icon = icon,
        enabled = !exportState.isExporting,
        onClick = { onExport(format) },
      )
    }

    item {
      StudioSectionCard(title = "PROJECT EXCHANGE") {
        Text(
          text = "Save or reload JSON rigs to swap Nanobanana cutout sprites later while keeping bones, curves, and physics intact.",
          style = MaterialTheme.typography.bodySmall,
          color = StudioTextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = onImportJson,
          modifier = Modifier.fillMaxWidth().testTag("btn_export_tab_load_json"),
        ) {
          Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Import Saved .JSON Project")
        }
      }
    }
  }
}

@Composable
private fun ExportFormatCard(
  format: ExportFormat,
  description: String,
  icon: ImageVector,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(StudioSurfaceCard)
        .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
        .padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      icon,
      contentDescription = format.label,
      tint = if (format == ExportFormat.MP4) StudioCrimson else StudioCyan,
      modifier = Modifier.size(28.dp),
    )
    Spacer(Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = format.label,
        style = MaterialTheme.typography.bodyMedium,
        color = StudioTextPrimary,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = StudioTextSecondary,
      )
    }
    Spacer(Modifier.width(8.dp))
    Button(
      onClick = onClick,
      enabled = enabled,
      colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioBgDeep),
      modifier = Modifier.testTag("btn_export_${format.name.lowercase()}"),
    ) {
      Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text("Export", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
  }
}
