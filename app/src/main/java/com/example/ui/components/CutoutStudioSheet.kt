package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AI_DECOMPOSE_ROLES
import com.example.model.PartRole
import com.example.model.PuppetLayer
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioSurfaceCard
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.viewmodel.AiPipelineState

@Composable
fun CutoutAndImportPanel(
  modifier: Modifier = Modifier,
  layers: List<PuppetLayer>,
  hasImportedImage: Boolean,
  aiState: AiPipelineState,
  onPickFullCharacter: () -> Unit,
  onBatchPickParts: () -> Unit,
  onPickPartForRole: (PartRole) -> Unit,
  onImportJsonProject: () -> Unit,
  onAutoDecompose: () -> Unit,
  onRedoLayerWithAi: (String) -> Unit,
  onStopAi: () -> Unit,
  onClearAiError: () -> Unit,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize().background(StudioPanelBg).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (aiState.isBusy || aiState.errorMessage != null) {
      item {
        AiPipelineBanner(
          aiState = aiState,
          onStopAi = onStopAi,
          onDismissError = onClearAiError,
        )
      }
    }

    item {
      StudioSectionCard(title = "DÉCOUPE IA (gemini-nano-banana-2.1) & IMPORT PNG") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onPickFullCharacter,
            enabled = !aiState.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioBgDeep),
            modifier = Modifier.weight(1f).testTag("btn_import_full_character"),
          ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Image complète", fontWeight = FontWeight.SemiBold)
          }
          Button(
            onClick = onAutoDecompose,
            enabled = !aiState.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = StudioBgDeep),
            modifier = Modifier.weight(1f).testTag("btn_panel_auto_decompose"),
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Auto-Decompose Parts", fontWeight = FontWeight.SemiBold)
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onBatchPickParts,
            enabled = !aiState.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson, contentColor = StudioTextPrimary),
            modifier = Modifier.weight(1f).testTag("btn_batch_import_parts"),
          ) {
            Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Importer PNG (lot)", fontWeight = FontWeight.SemiBold)
          }
          OutlinedButton(
            onClick = onImportJsonProject,
            modifier = Modifier.weight(1f).testTag("btn_import_json"),
          ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Charger JSON")
          }
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text =
            if (hasImportedImage) {
              "1 requête par pièce (séquentiel), fond vert #00FF00 rendu transparent sans rogner."
            } else {
              "Importez une image du personnage ou des pièces PNG (fond #00FF00 retiré sans rogner)."
            },
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextSecondary,
        )
      }
    }

    item {
      Text(
        "PIÈCES DU PANTIN (${layers.size} calques actifs)",
        style = MaterialTheme.typography.titleSmall,
        color = StudioTextSecondary,
      )
    }

    items(AI_DECOMPOSE_ROLES, key = { it.name }) { role ->
      val layer = layers.firstOrNull { it.role == role }
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(StudioSurfaceCard)
            .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(StudioBgDeep)
              .border(1.dp, StudioBorder, RoundedCornerShape(6.dp)),
          contentAlignment = Alignment.Center,
        ) {
          val bmp = layer?.bitmap
          if (bmp != null) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = role.displayLabel,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize().padding(3.dp),
            )
          }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = role.displayLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val statusText =
            when {
              layer == null -> "Absent / Non généré"
              layer.aiValidated -> "${layer.width}×${layer.height}px • Validé"
              else -> "${layer.width}×${layer.height}px • Prêt"
            }
          Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = if (layer?.aiValidated == true) StudioEmerald else StudioTextSecondary,
          )
        }
        if (layer?.aiValidated == true) {
          Icon(
            Icons.Default.CheckCircle,
            contentDescription = "Validé",
            tint = StudioEmerald,
            modifier = Modifier.size(16.dp).padding(end = 4.dp),
          )
        }
        if (layer != null) {
          Button(
            onClick = { onRedoLayerWithAi(layer.id) },
            enabled = !aiState.isBusy,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = StudioCyan.copy(alpha = 0.2f),
                contentColor = StudioCyan,
              ),
            modifier = Modifier.padding(end = 4.dp).testTag("btn_redo_ai_${role.name.lowercase()}"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text("Refaire", style = MaterialTheme.typography.labelSmall)
          }
        }
        OutlinedButton(
          onClick = { onPickPartForRole(role) },
          enabled = !aiState.isBusy,
          modifier = Modifier.testTag("btn_pick_png_${role.name.lowercase()}"),
        ) {
          Text("PNG", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}

@Composable
fun AiPipelineBanner(
  aiState: AiPipelineState,
  onStopAi: () -> Unit,
  onDismissError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(
          when {
            aiState.errorMessage != null -> StudioCrimson.copy(alpha = 0.16f)
            else -> StudioCyan.copy(alpha = 0.12f)
          }
        )
        .border(
          1.dp,
          when {
            aiState.errorMessage != null -> StudioCrimson
            else -> StudioCyan
          },
          RoundedCornerShape(8.dp),
        )
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (aiState.isBusy) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(16.dp))
          Text(
            text = aiState.taskLabel ?: "Génération IA...",
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        IconButton(onClick = onStopAi, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Default.Stop, contentDescription = "Arrêter", tint = StudioCrimson, modifier = Modifier.size(16.dp))
        }
      }
      LinearProgressIndicator(
        progress = { aiState.progress.coerceIn(0.05f, 1f) },
        modifier = Modifier.fillMaxWidth(),
        color = StudioCyan,
        trackColor = StudioBgDeep,
      )
    } else if (aiState.errorMessage != null) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = aiState.errorMessage,
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextPrimary,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onDismissError,
          modifier = Modifier.size(40.dp),
        ) {
          Icon(
            Icons.Default.Close,
            contentDescription = "Fermer l'erreur",
            tint = StudioTextPrimary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
fun StudioSectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(StudioSurfaceCard)
        .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
        .padding(10.dp)
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = StudioTextSecondary,
    )
    Spacer(Modifier.height(8.dp))
    content()
  }
}
