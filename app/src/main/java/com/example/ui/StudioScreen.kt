package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.ProjectExporter
import com.example.model.AI_DECOMPOSE_ROLES
import com.example.model.ExportFormat
import com.example.model.InspectorDockTab
import com.example.model.PartRole
import com.example.model.StudioTab
import com.example.ui.components.AiPipelineBanner
import com.example.ui.components.CutoutAndImportPanel
import com.example.ui.components.ExportStudioPanel
import com.example.ui.components.LayersInspectorPanel
import com.example.ui.components.PartDecompositionPreviewGrid
import com.example.ui.components.PhysicsAndPresetsPanel
import com.example.ui.components.StageViewport
import com.example.ui.components.StudioHeaderBar
import com.example.ui.components.TimelineAndCurvePanel
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.StudioBgDeep
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioPanelBg
import com.example.ui.theme.StudioSurfaceCard
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.viewmodel.StudioViewModel

@Composable
fun StudioScreen(viewModel: StudioViewModel = viewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  var pendingSlotRole by remember { mutableStateOf<PartRole?>(null) }
  var pendingReplaceLayerId by remember { mutableStateOf<String?>(null) }

  // Play-policy compliant zero-permission Photo Pickers & SAF Document Picker
  val fullCharacterPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      uri?.let { viewModel.importFullCharacterImage(it) }
    }

  val batchPartsPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
      if (uris.isNotEmpty()) viewModel.batchImportCutouts(uris)
    }

  val singlePartPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        val role = pendingSlotRole
        val replaceId = pendingReplaceLayerId
        if (replaceId != null) {
          viewModel.replaceLayerSprite(replaceId, uri)
        } else if (role != null) {
          viewModel.importPartForRole(role, uri)
        }
      }
      pendingSlotRole = null
      pendingReplaceLayerId = null
    }

  val jsonProjectPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      uri?.let { viewModel.importJsonProjectUri(it) }
    }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearStatusMessage()
  }

  BackHandler(enabled = state.activeTab != StudioTab.ANIMATE) {
    viewModel.selectTab(StudioTab.ANIMATE)
  }

  fun launchSingleImagePickerForRole(role: PartRole) {
    pendingSlotRole = role
    pendingReplaceLayerId = null
    singlePartPicker.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  fun launchReplaceSpritePicker(layerId: String) {
    pendingReplaceLayerId = layerId
    pendingSlotRole = null
    singlePartPicker.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  Scaffold(
    containerColor = StudioBgDeep,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(StudioBgDeep)
    ) {
      val isWideStudio = maxWidth >= 540.dp

      Column(modifier = Modifier.fillMaxSize()) {
        StudioHeaderBar(
          activeTab = state.activeTab,
          sourceLabel = state.importedSourceLabel,
          isPlaying = state.isPlaying,
          physicsEnabled = state.physicsConfig.enabled,
          canUndo = state.canUndo,
          canRedo = state.canRedo,
          isCompact = !isWideStudio,
          onSelectTab = { tab ->
            if (tab == StudioTab.IMPORT) {
              fullCharacterPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            } else {
              viewModel.selectTab(tab)
              if (!isWideStudio && tab == StudioTab.PHYSICS) {
                viewModel.selectMobileDockTab(InspectorDockTab.PHYSICS)
              }
            }
          },
          onAutoDecompose = { viewModel.autoDecomposeCurrentImage() },
          onGenerateRig = { viewModel.regenerateRig() },
          onTogglePhysics = {
            viewModel.updatePhysicsConfig { it.copy(enabled = !it.enabled) }
          },
          onTogglePlay = { viewModel.togglePlayPause() },
          onUndo = { viewModel.undo() },
          onRedo = { viewModel.redo() },
          onSaveJsonProject = {
            viewModel.exportAnimation(ExportFormat.PROJECT_JSON, shareAfter = true)
          },
          onLoadJsonProject = {
            jsonProjectPicker.launch(arrayOf("application/json", "*/*"))
          },
          onResetDemoRig = { viewModel.resetDemoProject() },
        )

        if (
          (state.aiState.isBusy || state.aiState.errorMessage != null) &&
            state.activeTab != StudioTab.CUTOUT &&
            state.activeTab != StudioTab.IMPORT
        ) {
          AiPipelineBanner(
            aiState = state.aiState,
            onStopAi = viewModel::stopAiSequence,
            onDismissError = viewModel::clearAiError,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }

        if (isWideStudio) {
          Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Row(modifier = Modifier.weight(0.67f).fillMaxWidth()) {
              StageViewport(
                modifier = Modifier.weight(0.54f).fillMaxHeight(),
                activeTab = state.activeTab,
                layers = state.layers,
                bones = state.bones,
                selectedLayerId = state.selectedLayerId,
                worldTransforms = state.worldTransforms,
                onionPrevTransforms = state.onionPrevTransforms,
                onionNextTransforms = state.onionNextTransforms,
                displayOptions = state.displayOptions,
                referenceBitmap = state.importedFullBitmap,
                onSelectLayer = viewModel::selectLayer,
                onDragPivot = viewModel::dragLayerPivot,
                onDragBonePose = viewModel::dragPoseBone,
                onUpdateDisplayOptions = viewModel::updateDisplayOptions,
                onResetView = viewModel::resetStageView,
              )

              when (state.activeTab) {
                StudioTab.IMPORT, StudioTab.CUTOUT -> {
                  CutoutAndImportPanel(
                    modifier = Modifier.weight(0.46f).fillMaxHeight().border(1.dp, StudioBorder),
                    layers = state.layers,
                    hasImportedImage = state.importedFullBitmap != null,
                    aiState = state.aiState,
                    onPickFullCharacter = {
                      fullCharacterPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    onBatchPickParts = {
                      batchPartsPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    onPickPartForRole = ::launchSingleImagePickerForRole,
                    onImportJsonProject = {
                      jsonProjectPicker.launch(arrayOf("application/json", "*/*"))
                    },
                    onAutoDecompose = viewModel::autoDecomposeCurrentImage,
                    onRedoLayerWithAi = viewModel::redoSingleLayerWithAi,
                    onStopAi = viewModel::stopAiSequence,
                    onClearAiError = viewModel::clearAiError,
                  )
                }
                StudioTab.EXPORT -> {
                  ExportStudioPanel(
                    modifier = Modifier.weight(0.46f).fillMaxHeight().border(1.dp, StudioBorder),
                    totalFrames = state.totalFrames,
                    fps = state.fps,
                    layerCount = state.layers.size,
                    exportState = state.exportState,
                    onExport = { fmt -> viewModel.exportAnimation(fmt, shareAfter = true) },
                    onImportJson = {
                      jsonProjectPicker.launch(arrayOf("application/json", "*/*"))
                    },
                    onShareLastExport = {
                      state.exportState.lastExportedFile?.let { f ->
                        ProjectExporter.shareExportedFile(context, f, state.exportState.lastExportMime)
                      }
                    },
                  )
                }
                else -> {
                  Row(modifier = Modifier.weight(0.46f).fillMaxHeight()) {
                    LayersInspectorPanel(
                      modifier = Modifier.weight(0.52f).fillMaxHeight(),
                      layers = state.layers,
                      selectedLayerId = state.selectedLayerId,
                      soloLayerId = state.displayOptions.soloLayerId,
                      onSelectLayer = viewModel::selectLayer,
                      onToggleVisibility = viewModel::toggleLayerVisibility,
                      onToggleLock = viewModel::toggleLayerLock,
                      onMoveZOrder = viewModel::moveLayerZOrder,
                      onDuplicateLayer = viewModel::duplicateSelectedLayer,
                      onDeleteLayer = viewModel::deleteSelectedLayer,
                      onAddPartLayer = { launchSingleImagePickerForRole(PartRole.CUSTOM) },
                      onReplaceSprite = ::launchReplaceSpritePicker,
                      onAiRedoLayer = viewModel::redoSingleLayerWithAi,
                      onToggleSolo = viewModel::toggleSoloLayer,
                      onUpdateLayer = viewModel::updateLayerProperties,
                    )
                    Column(modifier = Modifier.weight(0.48f).fillMaxHeight()) {
                      PhysicsAndPresetsPanel(
                        modifier = Modifier.weight(0.53f).fillMaxWidth(),
                        physics = state.physicsConfig,
                        onUpdatePhysics = viewModel::updatePhysicsConfig,
                        onApplyPreset = viewModel::applyPhysicsPreset,
                      )
                      PartDecompositionPreviewGrid(
                        modifier =
                          Modifier.weight(0.47f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        layers = state.layers,
                        selectedLayerId = state.selectedLayerId,
                        soloLayerId = state.displayOptions.soloLayerId,
                        onSelectLayer = viewModel::selectLayer,
                        onToggleSolo = viewModel::toggleSoloLayer,
                        onReplaceSprite = ::launchReplaceSpritePicker,
                        onAiExtractLayer = viewModel::redoSingleLayerWithAi,
                      )
                    }
                  }
                }
              }
            }

            TimelineAndCurvePanel(
              modifier = Modifier.weight(0.33f).fillMaxWidth(),
              layers = state.layers,
              keyframes = state.keyframes,
              selectedLayerId = state.selectedLayerId,
              selectedKeyframeId = state.selectedKeyframeId,
              currentFrame = state.currentFrame,
              totalFrames = state.totalFrames,
              fps = state.fps,
              isPlaying = state.isPlaying,
              loopPlayback = state.displayOptions.loopPlayback,
              autoKey = state.displayOptions.autoKey,
              isCompact = false,
              onTogglePlay = viewModel::togglePlayPause,
              onScrubFrame = viewModel::scrubToFrame,
              onStepFrame = viewModel::stepFrame,
              onToggleLoop = {
                viewModel.updateDisplayOptions { it.copy(loopPlayback = !it.loopPlayback) }
              },
              onToggleAutoKey = {
                viewModel.updateDisplayOptions { it.copy(autoKey = !it.autoKey) }
              },
              onSetFps = viewModel::setFps,
              onSelectLayer = viewModel::selectLayer,
              onSelectKeyframe = viewModel::selectKeyframe,
              onAddKeyframe = viewModel::addOrUpdateKeyframeAtPlayhead,
              onDuplicateKeyframe = viewModel::duplicateSelectedKeyframe,
              onDeleteKeyframe = viewModel::deleteSelectedKeyframe,
              onUpdateEasing = viewModel::updateSelectedKeyframeEasing,
            )
          }
        } else {
          // Compact Handheld Portrait Layout fallback
          Column(modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
            when (state.activeTab) {
              StudioTab.IMPORT, StudioTab.CUTOUT -> {
                CutoutAndImportPanel(
                  modifier = Modifier.weight(1f).fillMaxWidth(),
                  layers = state.layers,
                  hasImportedImage = state.importedFullBitmap != null,
                  aiState = state.aiState,
                  onPickFullCharacter = {
                    fullCharacterPicker.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  onBatchPickParts = {
                    batchPartsPicker.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  onPickPartForRole = ::launchSingleImagePickerForRole,
                  onImportJsonProject = {
                    jsonProjectPicker.launch(arrayOf("application/json", "*/*"))
                  },
                  onAutoDecompose = viewModel::autoDecomposeCurrentImage,
                  onRedoLayerWithAi = viewModel::redoSingleLayerWithAi,
                  onStopAi = viewModel::stopAiSequence,
                  onClearAiError = viewModel::clearAiError,
                )
              }
              StudioTab.EXPORT -> {
                ExportStudioPanel(
                  modifier = Modifier.weight(1f).fillMaxWidth(),
                  totalFrames = state.totalFrames,
                  fps = state.fps,
                  layerCount = state.layers.size,
                  exportState = state.exportState,
                  onExport = { fmt -> viewModel.exportAnimation(fmt, shareAfter = true) },
                  onImportJson = {
                    jsonProjectPicker.launch(arrayOf("application/json", "*/*"))
                  },
                  onShareLastExport = {
                    state.exportState.lastExportedFile?.let { f ->
                      ProjectExporter.shareExportedFile(context, f, state.exportState.lastExportMime)
                    }
                  },
                )
              }
              else -> {
                StageViewport(
                  modifier = Modifier.weight(0.46f).fillMaxWidth(),
                  activeTab = state.activeTab,
                  layers = state.layers,
                  bones = state.bones,
                  selectedLayerId = state.selectedLayerId,
                  worldTransforms = state.worldTransforms,
                  onionPrevTransforms = state.onionPrevTransforms,
                  onionNextTransforms = state.onionNextTransforms,
                  displayOptions = state.displayOptions,
                  referenceBitmap = state.importedFullBitmap,
                  onSelectLayer = viewModel::selectLayer,
                  onDragPivot = viewModel::dragLayerPivot,
                  onDragBonePose = viewModel::dragPoseBone,
                  onUpdateDisplayOptions = viewModel::updateDisplayOptions,
                  onResetView = viewModel::resetStageView,
                )

                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(StudioPanelBg)
                      .horizontalScroll(rememberScrollState())
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  InspectorDockTab.entries.forEach { dockTab ->
                    val active = state.mobileDockTab == dockTab
                    Box(
                      modifier =
                        Modifier.clip(RoundedCornerShape(6.dp))
                          .background(if (active) StudioCyan.copy(alpha = 0.2f) else StudioSurfaceCard)
                          .border(
                            1.dp,
                            if (active) StudioCyan else StudioBorder,
                            RoundedCornerShape(6.dp),
                          )
                          .clickable { viewModel.selectMobileDockTab(dockTab) }
                          .minimumInteractiveComponentSize()
                          .padding(horizontal = 12.dp, vertical = 6.dp)
                          .testTag("dock_${dockTab.name.lowercase()}"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = dockTab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) StudioCyan else StudioTextSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                      )
                    }
                  }
                }
                HorizontalDivider(color = StudioBorder)

                Box(modifier = Modifier.weight(0.54f).fillMaxWidth()) {
                  when (state.mobileDockTab) {
                    InspectorDockTab.TIMELINE ->
                      TimelineAndCurvePanel(
                        modifier = Modifier.fillMaxSize(),
                        layers = state.layers,
                        keyframes = state.keyframes,
                        selectedLayerId = state.selectedLayerId,
                        selectedKeyframeId = state.selectedKeyframeId,
                        currentFrame = state.currentFrame,
                        totalFrames = state.totalFrames,
                        fps = state.fps,
                        isPlaying = state.isPlaying,
                        loopPlayback = state.displayOptions.loopPlayback,
                        autoKey = state.displayOptions.autoKey,
                        isCompact = true,
                        onTogglePlay = viewModel::togglePlayPause,
                        onScrubFrame = viewModel::scrubToFrame,
                        onStepFrame = viewModel::stepFrame,
                        onToggleLoop = {
                          viewModel.updateDisplayOptions { it.copy(loopPlayback = !it.loopPlayback) }
                        },
                        onToggleAutoKey = {
                          viewModel.updateDisplayOptions { it.copy(autoKey = !it.autoKey) }
                        },
                        onSetFps = viewModel::setFps,
                        onSelectLayer = viewModel::selectLayer,
                        onSelectKeyframe = viewModel::selectKeyframe,
                        onAddKeyframe = viewModel::addOrUpdateKeyframeAtPlayhead,
                        onDuplicateKeyframe = viewModel::duplicateSelectedKeyframe,
                        onDeleteKeyframe = viewModel::deleteSelectedKeyframe,
                        onUpdateEasing = viewModel::updateSelectedKeyframeEasing,
                      )
                    InspectorDockTab.LAYERS ->
                      LayersInspectorPanel(
                        modifier = Modifier.fillMaxSize(),
                        layers = state.layers,
                        selectedLayerId = state.selectedLayerId,
                        soloLayerId = state.displayOptions.soloLayerId,
                        onSelectLayer = viewModel::selectLayer,
                        onToggleVisibility = viewModel::toggleLayerVisibility,
                        onToggleLock = viewModel::toggleLayerLock,
                        onMoveZOrder = viewModel::moveLayerZOrder,
                        onDuplicateLayer = viewModel::duplicateSelectedLayer,
                        onDeleteLayer = viewModel::deleteSelectedLayer,
                        onAddPartLayer = { launchSingleImagePickerForRole(PartRole.CUSTOM) },
                        onReplaceSprite = ::launchReplaceSpritePicker,
                        onAiRedoLayer = viewModel::redoSingleLayerWithAi,
                        onToggleSolo = viewModel::toggleSoloLayer,
                        onUpdateLayer = viewModel::updateLayerProperties,
                      )
                    InspectorDockTab.PHYSICS ->
                      PhysicsAndPresetsPanel(
                        modifier = Modifier.fillMaxSize(),
                        physics = state.physicsConfig,
                        onUpdatePhysics = viewModel::updatePhysicsConfig,
                        onApplyPreset = viewModel::applyPhysicsPreset,
                      )
                    InspectorDockTab.PARTS ->
                      PartDecompositionPreviewGrid(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        layers = state.layers,
                        selectedLayerId = state.selectedLayerId,
                        soloLayerId = state.displayOptions.soloLayerId,
                        onSelectLayer = viewModel::selectLayer,
                        onToggleSolo = viewModel::toggleSoloLayer,
                        onReplaceSprite = ::launchReplaceSpritePicker,
                        onAiExtractLayer = viewModel::redoSingleLayerWithAi,
                      )
                    InspectorDockTab.CUTOUT ->
                      CutoutAndImportPanel(
                        modifier = Modifier.fillMaxSize(),
                        layers = state.layers,
                        hasImportedImage = state.importedFullBitmap != null,
                        aiState = state.aiState,
                        onPickFullCharacter = {
                          fullCharacterPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                          )
                        },
                        onBatchPickParts = {
                          batchPartsPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                          )
                        },
                        onPickPartForRole = ::launchSingleImagePickerForRole,
                        onImportJsonProject = {
                          jsonProjectPicker.launch(arrayOf("application/json", "*/*"))
                        },
                        onAutoDecompose = viewModel::autoDecomposeCurrentImage,
                        onRedoLayerWithAi = viewModel::redoSingleLayerWithAi,
                        onStopAi = viewModel::stopAiSequence,
                        onClearAiError = viewModel::clearAiError,
                      )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 1. Confirmation before launching Auto-Decompose Parts (displays request count & skips absent parts)
    if (state.aiState.showDecomposeConfirmDialog) {
      val selectedCount = state.aiState.selectedDecomposeRoles.size
      AlertDialog(
        onDismissRequest = viewModel::dismissDecomposeConfirmDialog,
        containerColor = StudioPanelBg,
        titleContentColor = StudioCyan,
        textContentColor = StudioTextSecondary,
        title = {
          Text("Découpe IA — $selectedCount demande${if (selectedCount > 1) "s" else ""}")
        },
        text = {
          Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(
              text =
                "Modèle : gemini-nano-banana-2.1 (1 demande à la fois). Décochez les pièces absentes de votre image :",
              style = MaterialTheme.typography.bodySmall,
              color = StudioTextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            AI_DECOMPOSE_ROLES.forEach { role ->
              val checked = role in state.aiState.selectedDecomposeRoles
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { viewModel.toggleDecomposeRole(role) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { viewModel.toggleDecomposeRole(role) },
                  colors = CheckboxDefaults.colors(checkedColor = StudioCyan),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = role.aiPromptPartName,
                  style = MaterialTheme.typography.bodyMedium,
                  color = if (checked) StudioTextPrimary else StudioTextSecondary,
                )
              }
            }
          }
        },
        confirmButton = {
          TextButton(
            onClick = viewModel::confirmAndStartAutoDecompose,
            enabled = selectedCount > 0,
            colors = ButtonDefaults.textButtonColors(contentColor = StudioEmerald),
            modifier = Modifier.testTag("btn_confirm_auto_decompose"),
          ) {
            Text("Lancer ($selectedCount)")
          }
        },
        dismissButton = {
          TextButton(
            onClick = viewModel::dismissDecomposeConfirmDialog,
            colors = ButtonDefaults.textButtonColors(contentColor = StudioTextSecondary),
          ) {
            Text("Annuler")
          }
        },
      )
    }

    // 2. Preview modal after each AI response with "Valider" and "Refaire"
    val preview = state.aiState.previewReview
    if (preview != null) {
      AlertDialog(
        onDismissRequest = { /* Keep explicit choice between Valider / Refaire / Arrêter */ },
        containerColor = StudioPanelBg,
        titleContentColor = StudioCyan,
        textContentColor = StudioTextSecondary,
        title = {
          Text("Aperçu : ${preview.partName} (${preview.stepNumber}/${preview.totalSteps})")
        },
        text = {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 180.dp, max = 260.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(CheckerDark)
                  .border(1.dp, StudioBorder, RoundedCornerShape(8.dp)),
              contentAlignment = Alignment.Center,
            ) {
              Image(
                bitmap = preview.bitmap.asImageBitmap(),
                contentDescription = preview.partName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(8.dp),
              )
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = "Fond vert #00FF00 retiré sans rognage. Vérifiez la pièce avant de continuer.",
              style = MaterialTheme.typography.bodySmall,
              color = StudioTextSecondary,
            )
          }
        },
        confirmButton = {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
              onClick = viewModel::redoPreviewPart,
              colors = ButtonDefaults.textButtonColors(contentColor = StudioCyan),
              modifier = Modifier.testTag("btn_preview_refaire"),
            ) {
              Text("Refaire")
            }
            TextButton(
              onClick = viewModel::validatePreviewPart,
              colors = ButtonDefaults.textButtonColors(contentColor = StudioEmerald),
              modifier = Modifier.testTag("btn_preview_valider"),
            ) {
              Text("Valider", fontWeight = FontWeight.Bold)
            }
          }
        },
        dismissButton = {
          TextButton(
            onClick = viewModel::stopAiSequence,
            colors = ButtonDefaults.textButtonColors(contentColor = StudioCrimson),
            modifier = Modifier.testTag("btn_preview_arreter"),
          ) {
            Text("Arrêter")
          }
        },
      )
    }
  }
}
