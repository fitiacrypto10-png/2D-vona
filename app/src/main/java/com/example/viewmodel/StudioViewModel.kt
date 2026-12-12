package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NanoBananaAiEngine
import com.example.engine.AnimationEngine
import com.example.engine.AutoRigger
import com.example.engine.DemoRigFactory
import com.example.engine.GreenScreenProcessor
import com.example.engine.ProjectExporter
import com.example.engine.PuppetFrameRenderer
import com.example.model.AI_DECOMPOSE_ROLES
import com.example.model.BezierEasing
import com.example.model.EvaluatedLayerTransform
import com.example.model.ExportFormat
import com.example.model.InspectorDockTab
import com.example.model.Keyframe
import com.example.model.PartRole
import com.example.model.PhysicsConfig
import com.example.model.PhysicsPreset
import com.example.model.PuppetLayer
import com.example.model.RigBone
import com.example.model.STAGE_HEIGHT
import com.example.model.STAGE_WIDTH
import com.example.model.SpringState
import com.example.model.StageDisplayOptions
import com.example.model.StudioSnapshot
import com.example.model.StudioTab
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "StudioViewModel"

data class PartPreviewReview(
  val layerId: String,
  val role: PartRole,
  val partName: String,
  val bitmap: Bitmap,
  val stepNumber: Int,
  val totalSteps: Int,
  val fromSequence: Boolean,
)

data class AiPipelineState(
  val isBusy: Boolean = false,
  val taskLabel: String? = null,
  val progress: Float = 0f,
  val errorMessage: String? = null,
  val showDecomposeConfirmDialog: Boolean = false,
  val selectedDecomposeRoles: Set<PartRole> = AI_DECOMPOSE_ROLES.toSet(),
  val pendingQueue: List<PartRole> = emptyList(),
  val completedInSequence: Int = 0,
  val totalInSequence: Int = 0,
  val previewReview: PartPreviewReview? = null,
)

data class ExportState(
  val isExporting: Boolean = false,
  val progress: Float = 0f,
  val lastExportedFile: File? = null,
  val lastExportMime: String = "",
  val message: String? = null,
)

data class StudioUiState(
  val activeTab: StudioTab = StudioTab.ANIMATE,
  val mobileDockTab: InspectorDockTab = InspectorDockTab.TIMELINE,
  val importedSourceLabel: String = "Demo_CyberValkyrie_Rig.kinecut",
  val importedFullBitmap: Bitmap? = null,
  val layers: List<PuppetLayer> = emptyList(),
  val selectedLayerId: String? = null,
  val bones: List<RigBone> = emptyList(),
  val keyframes: List<Keyframe> = emptyList(),
  val selectedKeyframeId: String? = null,
  val physicsConfig: PhysicsConfig = PhysicsPreset.LOSYASH_SPRING.config,
  val displayOptions: StageDisplayOptions = StageDisplayOptions(),
  val currentFrame: Float = 24f,
  val totalFrames: Int = 120,
  val fps: Int = 60,
  val isPlaying: Boolean = false,
  val worldTransforms: Map<String, EvaluatedLayerTransform> = emptyMap(),
  val onionPrevTransforms: Map<String, EvaluatedLayerTransform> = emptyMap(),
  val onionNextTransforms: Map<String, EvaluatedLayerTransform> = emptyMap(),
  val statusMessage: String? = null,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val aiState: AiPipelineState = AiPipelineState(),
  val exportState: ExportState = ExportState(),
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

  private val _uiState = MutableStateFlow(StudioUiState())
  val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

  private val springStates = mutableMapOf<String, SpringState>()
  private val undoStack = ArrayDeque<StudioSnapshot>()
  private val redoStack = ArrayDeque<StudioSnapshot>()
  private var simLoopJob: Job? = null
  private var activeAiJob: Job? = null
  private var simTimeSeconds = 0f
  @Volatile private var settleTicksRemaining = 0

  init {
    loadDemoProject()
    startSimulationLoop()
  }

  fun resetDemoProject() {
    activeAiJob?.cancel()
    pushUndoSnapshot()
    springStates.clear()
    loadDemoProject()
    _uiState.update {
      it.copy(
        importedFullBitmap = null,
        importedSourceLabel = "<IMAGE_0>",
        aiState = AiPipelineState(),
        statusMessage = "Reset to Demo Valkyrie Rig",
      )
    }
  }

  private fun loadDemoProject() {
    val demoLayers = DemoRigFactory.createDemoPuppetLayers()
    val bones = AutoRigger.generateRig(demoLayers)
    val starterKeyframes = AutoRigger.createStarterKeyframes(demoLayers)
    val physics = PhysicsPreset.LOSYASH_SPRING.config
    val initialTransforms =
      AnimationEngine.computeWorldTransforms(
        layers = demoLayers,
        keyframes = starterKeyframes,
        physics = physics,
        springStates = springStates,
        frame = 24f,
        timeSeconds = 0.4f,
        usePhysics = false,
      )
    _uiState.update {
      it.copy(
        layers = demoLayers,
        selectedLayerId = demoLayers.firstOrNull()?.id,
        bones = bones,
        keyframes = starterKeyframes,
        selectedKeyframeId = starterKeyframes.firstOrNull()?.id,
        worldTransforms = initialTransforms,
        importedSourceLabel = "<IMAGE_0>",
      )
    }
  }

  private fun markTransformDirty(settleTicks: Int = 45) {
    settleTicksRemaining = maxOf(settleTicksRemaining, settleTicks)
  }

  private fun startSimulationLoop() {
    simLoopJob?.cancel()
    simLoopJob =
      viewModelScope.launch {
        var lastTickNs = System.nanoTime()
        while (isActive) {
          val nowNs = System.nanoTime()
          val dt = ((nowNs - lastTickNs) / 1_000_000_000f).coerceIn(0.004f, 0.04f)
          lastTickNs = nowNs

          val state = _uiState.value
          val shouldSimulate = state.isPlaying || settleTicksRemaining > 0

          if (!shouldSimulate) {
            delay(48L)
            lastTickNs = System.nanoTime()
            continue
          }

          if (!state.isPlaying && settleTicksRemaining > 0) {
            settleTicksRemaining--
          }

          val nextFrame =
            if (state.isPlaying) {
              val advanced = state.currentFrame + dt * state.fps
              if (advanced > state.totalFrames) {
                if (state.displayOptions.loopPlayback) 0f else state.totalFrames.toFloat()
              } else {
                advanced
              }
            } else {
              state.currentFrame
            }

          val shouldStopAtEnd =
            state.isPlaying && !state.displayOptions.loopPlayback && nextFrame >= state.totalFrames

          if (state.isPlaying) {
            simTimeSeconds += dt
          }

          val usePhys = state.physicsConfig.enabled && (state.isPlaying || settleTicksRemaining > 0)
          if (usePhys) {
            AnimationEngine.stepPhysics(
              layers = state.layers,
              keyframes = state.keyframes,
              physics = state.physicsConfig,
              springStates = springStates,
              frame = nextFrame,
              fps = state.fps,
              dtSeconds = dt,
              timeSeconds = simTimeSeconds,
            )
          }

          val world =
            AnimationEngine.computeWorldTransforms(
              layers = state.layers,
              keyframes = state.keyframes,
              physics = state.physicsConfig,
              springStates = springStates,
              frame = nextFrame,
              timeSeconds = simTimeSeconds,
              usePhysics = usePhys,
            )

          val onionPrev =
            if (state.displayOptions.showOnionSkin) {
              AnimationEngine.computeWorldTransforms(
                layers = state.layers,
                keyframes = state.keyframes,
                physics = state.physicsConfig,
                springStates = emptyMap(),
                frame = (nextFrame - 6f).coerceAtLeast(0f),
                timeSeconds = simTimeSeconds - 0.1f,
                usePhysics = false,
              )
            } else {
              emptyMap()
            }

          val onionNext =
            if (state.displayOptions.showOnionSkin) {
              AnimationEngine.computeWorldTransforms(
                layers = state.layers,
                keyframes = state.keyframes,
                physics = state.physicsConfig,
                springStates = emptyMap(),
                frame = (nextFrame + 6f).coerceAtMost(state.totalFrames.toFloat()),
                timeSeconds = simTimeSeconds + 0.1f,
                usePhysics = false,
              )
            } else {
              emptyMap()
            }

          _uiState.update {
            it.copy(
              currentFrame = nextFrame,
              isPlaying = if (shouldStopAtEnd) false else it.isPlaying,
              worldTransforms = world,
              onionPrevTransforms = onionPrev,
              onionNextTransforms = onionNext,
            )
          }

          delay(16L)
        }
      }
  }

  private fun pushUndoSnapshot() {
    val s = _uiState.value
    if (undoStack.size >= 30) undoStack.removeFirst()
    undoStack.addLast(StudioSnapshot(s.layers, s.bones, s.keyframes, s.physicsConfig))
    redoStack.clear()
    _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    val current = _uiState.value
    redoStack.addLast(
      StudioSnapshot(current.layers, current.bones, current.keyframes, current.physicsConfig)
    )
    val prev = undoStack.removeLast()
    _uiState.update {
      withRecomputedTransforms(
        it.copy(
          layers = prev.layers,
          bones = prev.bones,
          keyframes = prev.keyframes,
          physicsConfig = prev.physicsConfig,
          canUndo = undoStack.isNotEmpty(),
          canRedo = redoStack.isNotEmpty(),
          statusMessage = "Undid last edit",
        )
      )
    }
    markTransformDirty(24)
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    val current = _uiState.value
    undoStack.addLast(
      StudioSnapshot(current.layers, current.bones, current.keyframes, current.physicsConfig)
    )
    val next = redoStack.removeLast()
    _uiState.update {
      withRecomputedTransforms(
        it.copy(
          layers = next.layers,
          bones = next.bones,
          keyframes = next.keyframes,
          physicsConfig = next.physicsConfig,
          canUndo = undoStack.isNotEmpty(),
          canRedo = redoStack.isNotEmpty(),
          statusMessage = "Redid edit",
        )
      )
    }
    markTransformDirty(24)
  }

  fun selectTab(tab: StudioTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun selectMobileDockTab(tab: InspectorDockTab) {
    _uiState.update { it.copy(mobileDockTab = tab) }
  }

  fun showStatusMessage(message: String) {
    _uiState.update { it.copy(statusMessage = message) }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun selectLayer(layerId: String) {
    val firstKf =
      _uiState.value.keyframes
        .filter { it.layerId == layerId }
        .minByOrNull { kotlin.math.abs(it.frame - _uiState.value.currentFrame) }
        ?.id
    _uiState.update { it.copy(selectedLayerId = layerId, selectedKeyframeId = firstKf) }
  }

  private fun withRecomputedTransforms(state: StudioUiState, usePhysics: Boolean = false): StudioUiState {
    val world =
      AnimationEngine.computeWorldTransforms(
        layers = state.layers,
        keyframes = state.keyframes,
        physics = state.physicsConfig,
        springStates = springStates,
        frame = state.currentFrame,
        timeSeconds = simTimeSeconds,
        usePhysics = usePhysics,
      )
    val onionPrev =
      if (state.displayOptions.showOnionSkin) {
        AnimationEngine.computeWorldTransforms(
          layers = state.layers,
          keyframes = state.keyframes,
          physics = state.physicsConfig,
          springStates = emptyMap(),
          frame = (state.currentFrame - 6f).coerceAtLeast(0f),
          timeSeconds = simTimeSeconds - 0.1f,
          usePhysics = false,
        )
      } else {
        emptyMap()
      }
    val onionNext =
      if (state.displayOptions.showOnionSkin) {
        AnimationEngine.computeWorldTransforms(
          layers = state.layers,
          keyframes = state.keyframes,
          physics = state.physicsConfig,
          springStates = emptyMap(),
          frame = (state.currentFrame + 6f).coerceAtMost(state.totalFrames.toFloat()),
          timeSeconds = simTimeSeconds + 0.1f,
          usePhysics = false,
        )
      } else {
        emptyMap()
      }
    return state.copy(
      worldTransforms = world,
      onionPrevTransforms = onionPrev,
      onionNextTransforms = onionNext,
    )
  }

  fun togglePlayPause() {
    _uiState.update {
      val nextPlay = !it.isPlaying
      val restartFrame =
        if (nextPlay && it.currentFrame >= it.totalFrames - 0.5f) 0f else it.currentFrame
      it.copy(isPlaying = nextPlay, currentFrame = restartFrame)
    }
  }

  fun scrubToFrame(frame: Float) {
    val clamped = frame.coerceIn(0f, _uiState.value.totalFrames.toFloat())
    _uiState.update {
      withRecomputedTransforms(it.copy(currentFrame = clamped, isPlaying = false), usePhysics = false)
    }
  }

  fun stepFrame(delta: Int) {
    scrubToFrame(_uiState.value.currentFrame + delta)
  }

  fun setFps(fps: Int) {
    _uiState.update { it.copy(fps = fps, statusMessage = "Framerate set to $fps FPS") }
  }

  fun setTotalFrames(frames: Int) {
    _uiState.update {
      withRecomputedTransforms(
        it.copy(
          totalFrames = frames,
          currentFrame = it.currentFrame.coerceAtMost(frames.toFloat()),
        )
      )
    }
  }

  fun updateDisplayOptions(transform: (StageDisplayOptions) -> StageDisplayOptions) {
    _uiState.update {
      withRecomputedTransforms(it.copy(displayOptions = transform(it.displayOptions)))
    }
  }

  fun resetStageView() {
    _uiState.update {
      it.copy(displayOptions = it.displayOptions.copy(zoom = 1f, panX = 0f, panY = 0f))
    }
  }

  fun toggleSoloLayer(layerId: String) {
    _uiState.update {
      val nextSolo = if (it.displayOptions.soloLayerId == layerId) null else layerId
      it.copy(displayOptions = it.displayOptions.copy(soloLayerId = nextSolo))
    }
  }

  // --- Layer Editing ---

  fun toggleLayerVisibility(layerId: String) {
    pushUndoSnapshot()
    _uiState.update { s ->
      s.copy(layers = s.layers.map { if (it.id == layerId) it.copy(visible = !it.visible) else it })
    }
  }

  fun toggleLayerLock(layerId: String) {
    pushUndoSnapshot()
    _uiState.update { s ->
      s.copy(layers = s.layers.map { if (it.id == layerId) it.copy(locked = !it.locked) else it })
    }
  }

  fun moveLayerZOrder(layerId: String, moveUp: Boolean) {
    val sorted = _uiState.value.layers.sortedByDescending { it.zIndex }.toMutableList()
    val idx = sorted.indexOfFirst { it.id == layerId }
    if (idx < 0) return
    val targetIdx = if (moveUp) idx - 1 else idx + 1
    if (targetIdx !in sorted.indices) return
    pushUndoSnapshot()
    val item = sorted.removeAt(idx)
    sorted.add(targetIdx, item)
    val reassigned = sorted.mapIndexed { i, layer -> layer.copy(zIndex = sorted.size - i) }
    _uiState.update { it.copy(layers = reassigned) }
  }

  fun updateLayerProperties(layerId: String, updater: (PuppetLayer) -> PuppetLayer) {
    _uiState.update { s ->
      val updated = s.layers.map { if (it.id == layerId) updater(it) else it }
      withRecomputedTransforms(s.copy(layers = updated, bones = AutoRigger.generateRig(updated)))
    }
    markTransformDirty(18)
  }

  fun duplicateSelectedLayer() {
    val id = _uiState.value.selectedLayerId ?: return
    val src = _uiState.value.layers.firstOrNull { it.id == id } ?: return
    pushUndoSnapshot()
    val copy =
      src.copy(
        id = "layer_${UUID.randomUUID().toString().take(6)}",
        name = "${src.name}_Copy",
        zIndex = (_uiState.value.layers.maxOfOrNull { it.zIndex } ?: 1) + 1,
        stageX = src.stageX + 24f,
        stageY = src.stageY + 24f,
      )
    val nextLayers = (_uiState.value.layers + copy).sortedByDescending { it.zIndex }
    _uiState.update {
      it.copy(
        layers = nextLayers,
        selectedLayerId = copy.id,
        bones = AutoRigger.generateRig(nextLayers),
        statusMessage = "Duplicated ${src.name}",
      )
    }
  }

  fun deleteSelectedLayer() {
    val id = _uiState.value.selectedLayerId ?: return
    if (_uiState.value.layers.size <= 1) return
    pushUndoSnapshot()
    val remaining = _uiState.value.layers.filterNot { it.id == id }
    _uiState.update { s ->
      s.copy(
        layers = remaining,
        selectedLayerId = remaining.firstOrNull()?.id,
        bones = AutoRigger.generateRig(remaining),
        keyframes = s.keyframes.filterNot { it.layerId == id },
        statusMessage = "Removed layer",
      )
    }
  }

  // --- Stage Direct Manipulation ---

  fun dragLayerPivot(layerId: String, deltaStageX: Float, deltaStageY: Float) {
    val layer = _uiState.value.layers.firstOrNull { it.id == layerId } ?: return
    if (layer.locked) return
    val newStageX = (layer.stageX + deltaStageX).coerceIn(40f, STAGE_WIDTH - 40f)
    val newStageY = (layer.stageY + deltaStageY).coerceIn(40f, STAGE_HEIGHT - 40f)
    updateLayerProperties(layerId) { it.copy(stageX = newStageX, stageY = newStageY) }
  }

  fun dragPoseBone(layerId: String, newRotationDeg: Float, deltaOffsetX: Float = 0f, deltaOffsetY: Float = 0f) {
    val s = _uiState.value
    val layer = s.layers.firstOrNull { it.id == layerId } ?: return
    if (layer.locked) return
    val frameInt = s.currentFrame.toInt()
    val existing = s.keyframes.firstOrNull { it.layerId == layerId && it.frame == frameInt }
    val basePose = AnimationEngine.evaluateTrackAtFrame(layer, s.keyframes, s.currentFrame)

    if (s.displayOptions.autoKey || existing != null) {
      val updatedKf =
        existing?.copy(
          rotationDeg = newRotationDeg,
          offsetX = existing.offsetX + deltaOffsetX,
          offsetY = existing.offsetY + deltaOffsetY,
        )
          ?: Keyframe(
            id = "kf_${layerId}_$frameInt",
            layerId = layerId,
            frame = frameInt,
            rotationDeg = newRotationDeg,
            offsetX = basePose.offsetX + deltaOffsetX,
            offsetY = basePose.offsetY + deltaOffsetY,
            scale = basePose.scale,
            opacity = basePose.opacity,
          )
      val nextKfs =
        (s.keyframes.filterNot { it.layerId == layerId && it.frame == frameInt } + updatedKf)
          .sortedBy { it.frame }
      _uiState.update {
        withRecomputedTransforms(it.copy(keyframes = nextKfs, selectedKeyframeId = updatedKf.id))
      }
      markTransformDirty(28)
    } else {
      updateLayerProperties(layerId) {
        it.copy(
          rotationDeg = newRotationDeg,
          stageX = it.stageX + deltaOffsetX,
          stageY = it.stageY + deltaOffsetY,
        )
      }
    }
  }

  // --- Keyframe & Curve Editor ---

  fun addOrUpdateKeyframeAtPlayhead() {
    val s = _uiState.value
    val layerId = s.selectedLayerId ?: return
    val layer = s.layers.firstOrNull { it.id == layerId } ?: return
    pushUndoSnapshot()
    val frameInt = s.currentFrame.toInt()
    val pose = AnimationEngine.evaluateTrackAtFrame(layer, s.keyframes, s.currentFrame)
    val kf =
      Keyframe(
        id = "kf_${layerId}_$frameInt",
        layerId = layerId,
        frame = frameInt,
        rotationDeg = pose.rotationDeg,
        offsetX = pose.offsetX,
        offsetY = pose.offsetY,
        scale = pose.scale,
        opacity = pose.opacity,
        easing = BezierEasing.FluidSCurve,
      )
    val nextKfs =
      (s.keyframes.filterNot { it.layerId == layerId && it.frame == frameInt } + kf)
        .sortedBy { it.frame }
    _uiState.update {
      it.copy(
        keyframes = nextKfs,
        selectedKeyframeId = kf.id,
        statusMessage = "Keyframe set at frame $frameInt",
      )
    }
  }

  fun deleteSelectedKeyframe() {
    val kfId = _uiState.value.selectedKeyframeId ?: return
    pushUndoSnapshot()
    _uiState.update { s ->
      val remaining = s.keyframes.filterNot { it.id == kfId }
      s.copy(
        keyframes = remaining,
        selectedKeyframeId = remaining.firstOrNull { it.layerId == s.selectedLayerId }?.id,
        statusMessage = "Deleted keyframe",
      )
    }
  }

  fun duplicateSelectedKeyframe() {
    val s = _uiState.value
    val kf = s.keyframes.firstOrNull { it.id == s.selectedKeyframeId } ?: return
    val targetFrame = (kf.frame + 12).coerceAtMost(s.totalFrames)
    pushUndoSnapshot()
    val dup =
      kf.copy(
        id = "kf_${kf.layerId}_${targetFrame}_${UUID.randomUUID().toString().take(4)}",
        frame = targetFrame,
      )
    val nextKfs =
      (s.keyframes.filterNot { it.layerId == kf.layerId && it.frame == targetFrame } + dup)
        .sortedBy { it.frame }
    _uiState.update {
      it.copy(
        keyframes = nextKfs,
        selectedKeyframeId = dup.id,
        currentFrame = targetFrame.toFloat(),
        statusMessage = "Duplicated keyframe to frame $targetFrame",
      )
    }
  }

  fun selectKeyframe(kf: Keyframe) {
    _uiState.update {
      withRecomputedTransforms(
        it.copy(
          selectedLayerId = kf.layerId,
          selectedKeyframeId = kf.id,
          currentFrame = kf.frame.toFloat(),
          isPlaying = false,
        )
      )
    }
  }

  fun updateSelectedKeyframeEasing(easing: BezierEasing) {
    val kfId = _uiState.value.selectedKeyframeId ?: return
    _uiState.update { s ->
      withRecomputedTransforms(
        s.copy(keyframes = s.keyframes.map { if (it.id == kfId) it.copy(easing = easing) else it })
      )
    }
  }

  // --- Physics & Auto-Rigging ---

  fun updatePhysicsConfig(updater: (PhysicsConfig) -> PhysicsConfig) {
    _uiState.update {
      withRecomputedTransforms(it.copy(physicsConfig = updater(it.physicsConfig)), usePhysics = true)
    }
    markTransformDirty(48)
  }

  fun applyPhysicsPreset(preset: PhysicsPreset) {
    pushUndoSnapshot()
    _uiState.update {
      withRecomputedTransforms(
        it.copy(
          physicsConfig = preset.config,
          statusMessage = "Applied ${preset.title} physics preset",
        ),
        usePhysics = true,
      )
    }
    markTransformDirty(56)
  }

  fun regenerateRig() {
    pushUndoSnapshot()
    val s = _uiState.value
    val bones = AutoRigger.generateRig(s.layers)
    val kfs = if (s.keyframes.isEmpty()) AutoRigger.createStarterKeyframes(s.layers) else s.keyframes
    _uiState.update {
      withRecomputedTransforms(
        it.copy(
          bones = bones,
          keyframes = kfs,
          displayOptions = it.displayOptions.copy(showBones = true),
          statusMessage = "Generated ${bones.size}-bone FK rig hierarchy",
        )
      )
    }
  }

  // --- Image Import & AI Sequential Decomposition (gemini-nano-banana-2.1 ONLY) ---

  fun clearAiError() {
    _uiState.update { it.copy(aiState = it.aiState.copy(errorMessage = null)) }
  }

  fun importFullCharacterImage(uri: Uri) {
    val ctx = getApplication<Application>()
    activeAiJob?.cancel()
    viewModelScope.launch {
      val bmp = withContext(Dispatchers.IO) { GreenScreenProcessor.loadBitmapFromUri(ctx, uri, 1400) }
      if (bmp == null) {
        _uiState.update { it.copy(statusMessage = "Impossible de charger l'image sélectionnée.") }
        return@launch
      }
      pushUndoSnapshot()
      springStates.clear()
      _uiState.update {
        it.copy(
          importedFullBitmap = bmp,
          importedSourceLabel = uri.lastPathSegment ?: "Character.png",
          layers = emptyList(),
          selectedLayerId = null,
          bones = emptyList(),
          keyframes = emptyList(),
          selectedKeyframeId = null,
          worldTransforms = emptyMap(),
          isPlaying = false,
          aiState = AiPipelineState(),
          statusMessage = "Image importée. Appuyez sur Auto-Decompose Parts.",
        )
      }
    }
  }

  fun autoDecomposeCurrentImage() {
    val s = _uiState.value
    if (s.aiState.isBusy) return
    val bmp = s.importedFullBitmap ?: renderPreviewSnapshotBitmap()
    _uiState.update {
      it.copy(
        importedFullBitmap = bmp,
        aiState =
          it.aiState.copy(
            showDecomposeConfirmDialog = true,
            errorMessage = null,
          ),
      )
    }
  }

  fun toggleDecomposeRole(role: PartRole) {
    _uiState.update { s ->
      val current = s.aiState.selectedDecomposeRoles
      val updated = if (role in current) current - role else current + role
      s.copy(aiState = s.aiState.copy(selectedDecomposeRoles = updated))
    }
  }

  fun dismissDecomposeConfirmDialog() {
    _uiState.update {
      it.copy(aiState = it.aiState.copy(showDecomposeConfirmDialog = false))
    }
  }

  fun confirmAndStartAutoDecompose() {
    val s = _uiState.value
    val selected = s.aiState.selectedDecomposeRoles
    val ordered = AI_DECOMPOSE_ROLES.filter { it in selected }
    if (ordered.isEmpty()) {
      dismissDecomposeConfirmDialog()
      return
    }
    pushUndoSnapshot()
    springStates.clear()
    _uiState.update {
      it.copy(
        aiState =
          it.aiState.copy(
            showDecomposeConfirmDialog = false,
            errorMessage = null,
            pendingQueue = ordered.drop(1),
            completedInSequence = 0,
            totalInSequence = ordered.size,
            previewReview = null,
          )
      )
    }
    runSinglePiece(
      role = ordered.first(),
      stepNumber = 1,
      totalSteps = ordered.size,
      fromSequence = true,
    )
  }

  fun redoSingleLayerWithAi(layerId: String) {
    val s = _uiState.value
    if (s.aiState.isBusy) return
    val layer = s.layers.firstOrNull { it.id == layerId } ?: return
    if (layer.role == PartRole.BACKGROUND) return
    val source = s.importedFullBitmap ?: renderPreviewSnapshotBitmap()
    _uiState.update { it.copy(importedFullBitmap = source) }
    runSinglePiece(
      role = layer.role,
      stepNumber = 1,
      totalSteps = 1,
      fromSequence = false,
      targetLayerId = layer.id,
      customPartName = if (layer.role == PartRole.CUSTOM) layer.name else null,
    )
  }

  fun validatePreviewPart() {
    val review = _uiState.value.aiState.previewReview ?: return
    val queue = _uiState.value.aiState.pendingQueue

    _uiState.update { s ->
      val updatedLayers =
        s.layers.map { cur ->
          if (cur.id == review.layerId) cur.copy(aiValidated = true) else cur
        }
      val hasQueue = review.fromSequence && queue.isNotEmpty()
      val nextKfs =
        if (!hasQueue && s.keyframes.isEmpty()) AutoRigger.createStarterKeyframes(updatedLayers)
        else s.keyframes
      withRecomputedTransforms(
        s.copy(
          layers = updatedLayers,
          bones = AutoRigger.generateRig(updatedLayers),
          keyframes = nextKfs,
          aiState =
            s.aiState.copy(
              previewReview = null,
              completedInSequence = if (review.fromSequence) review.stepNumber else s.aiState.completedInSequence,
              pendingQueue = if (hasQueue) queue.drop(1) else emptyList(),
            ),
          statusMessage =
            if (hasQueue) "Pièce validée : ${review.partName}"
            else "Pièce validée : ${review.partName}",
        )
      )
    }
    markTransformDirty(20)

    if (review.fromSequence && queue.isNotEmpty()) {
      val nextRole = queue.first()
      runSinglePiece(
        role = nextRole,
        stepNumber = review.stepNumber + 1,
        totalSteps = review.totalSteps,
        fromSequence = true,
      )
    }
  }

  fun redoPreviewPart() {
    val review = _uiState.value.aiState.previewReview ?: return
    _uiState.update {
      it.copy(aiState = it.aiState.copy(previewReview = null))
    }
    runSinglePiece(
      role = review.role,
      stepNumber = review.stepNumber,
      totalSteps = review.totalSteps,
      fromSequence = review.fromSequence,
      targetLayerId = review.layerId,
      customPartName = if (review.role == PartRole.CUSTOM) review.partName else null,
    )
  }

  fun stopAiSequence() {
    activeAiJob?.cancel()
    _uiState.update {
      it.copy(
        aiState =
          it.aiState.copy(
            isBusy = false,
            taskLabel = null,
            pendingQueue = emptyList(),
            previewReview = null,
          ),
        statusMessage = "Découpe IA interrompue — pièces déjà faites conservées.",
      )
    }
  }

  private fun runSinglePiece(
    role: PartRole,
    stepNumber: Int,
    totalSteps: Int,
    fromSequence: Boolean,
    targetLayerId: String? = null,
    customPartName: String? = null,
  ) {
    val source = _uiState.value.importedFullBitmap ?: renderPreviewSnapshotBitmap()
    val partName = customPartName?.takeIf { it.isNotBlank() } ?: role.aiPromptPartName

    activeAiJob?.cancel()
    activeAiJob =
      viewModelScope.launch {
        _uiState.update {
          it.copy(
            aiState =
              it.aiState.copy(
                isBusy = true,
                taskLabel = "IA ($stepNumber/$totalSteps) : $partName...",
                progress = ((stepNumber - 0.5f) / totalSteps.coerceAtLeast(1)).coerceIn(0.08f, 0.98f),
                errorMessage = null,
                previewReview = null,
              )
          )
        }

        try {
          val greenResult = NanoBananaAiEngine.generateSinglePartLayer(source, partName)
          val staged =
            withContext(Dispatchers.Default) {
              val transparent = GreenScreenProcessor.removeChromaKeyGreenBackground(greenResult)
              GreenScreenProcessor.placeFullFrameOnStage(transparent, source.width, source.height)
            }
          val (sx, sy) =
            GreenScreenProcessor.stagePositionForPivot(
              stageWidthPx = staged.width,
              stageHeightPx = staged.height,
              pivotX = role.defaultPivotX,
              pivotY = role.defaultPivotY,
            )

          val layerId = targetLayerId ?: canonicalLayerId(role)
          _uiState.update { s ->
            val existingIdx =
              s.layers.indexOfFirst { it.id == layerId || (targetLayerId == null && it.role == role) }
            val updatedLayers =
              if (existingIdx >= 0) {
                s.layers.mapIndexed { idx, cur ->
                  if (idx == existingIdx) {
                    cur.copy(
                      pivotX = role.defaultPivotX,
                      pivotY = role.defaultPivotY,
                      stageX = sx,
                      stageY = sy,
                      aiValidated = false,
                      bitmap = staged,
                    )
                  } else {
                    cur
                  }
                }
              } else {
                val created =
                  PuppetLayer(
                    id = layerId,
                    name = role.defaultLayerName,
                    role = role,
                    zIndex = role.defaultZIndex,
                    pivotX = role.defaultPivotX,
                    pivotY = role.defaultPivotY,
                    stageX = sx,
                    stageY = sy,
                    parentLayerId = GreenScreenProcessor.defaultParentFor(role),
                    aiValidated = false,
                    bitmap = staged,
                  )
                (s.layers + created).sortedByDescending { it.zIndex }
              }

            val resolvedLayerId =
              updatedLayers.firstOrNull { it.id == layerId || (targetLayerId == null && it.role == role) }?.id
                ?: layerId

            withRecomputedTransforms(
              s.copy(
                layers = updatedLayers,
                selectedLayerId = resolvedLayerId,
                bones = AutoRigger.generateRig(updatedLayers),
                aiState =
                  s.aiState.copy(
                    isBusy = false,
                    taskLabel = null,
                    progress = stepNumber / totalSteps.coerceAtLeast(1).toFloat(),
                    errorMessage = null,
                    previewReview =
                      PartPreviewReview(
                        layerId = resolvedLayerId,
                        role = role,
                        partName = partName,
                        bitmap = staged,
                        stepNumber = stepNumber,
                        totalSteps = totalSteps,
                        fromSequence = fromSequence,
                      ),
                  ),
              )
            )
          }
          markTransformDirty(18)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Throwable) {
          // Stop immediately, keep completed layers untouched, and do NOT auto-retry
          val shortMsg = NanoBananaAiEngine.formatShortQuotaOrError(e)
          Log.w(TAG, "AI piece generation stopped at $partName: ${e.message}", e)
          _uiState.update { s ->
            s.copy(
              aiState =
                s.aiState.copy(
                  isBusy = false,
                  taskLabel = null,
                  pendingQueue = emptyList(),
                  previewReview = null,
                  errorMessage = shortMsg,
                )
            )
          }
        }
      }
  }

  private fun canonicalLayerId(role: PartRole): String =
    when (role) {
      PartRole.HALO_ACCESSORY -> "layer_halo_accessory"
      PartRole.HAIR_FRONT -> "layer_hair_front"
      PartRole.HEAD_FACE -> "layer_head_face"
      PartRole.ARM_LEFT -> "layer_arm_left"
      PartRole.ARM_RIGHT -> "layer_arm_right"
      PartRole.TORSO_BODY -> "layer_torso_body"
      PartRole.PELVIS_LEGS -> "layer_pelvis_legs"
      PartRole.HAIR_BACK -> "layer_hair_back"
      PartRole.BACKGROUND -> "layer_background"
      PartRole.CUSTOM -> "layer_custom_${UUID.randomUUID().toString().take(4)}"
    }

  // --- Manual PNG Import (same #00FF00 green transparency without cropping) ---

  fun importPartForRole(role: PartRole, uri: Uri) {
    val ctx = getApplication<Application>()
    val refBmp = _uiState.value.importedFullBitmap

    viewModelScope.launch {
      val raw = withContext(Dispatchers.IO) { GreenScreenProcessor.loadBitmapFromUri(ctx, uri, 1400) }
      if (raw == null) {
        _uiState.update { it.copy(statusMessage = "Impossible de charger ce PNG.") }
        return@launch
      }
      val refW = refBmp?.width ?: raw.width
      val refH = refBmp?.height ?: raw.height
      val staged =
        withContext(Dispatchers.Default) {
          val transparent = GreenScreenProcessor.removeChromaKeyGreenBackground(raw)
          GreenScreenProcessor.placeFullFrameOnStage(transparent, refW, refH)
        }
      val (sx, sy) =
        GreenScreenProcessor.stagePositionForPivot(
          stageWidthPx = staged.width,
          stageHeightPx = staged.height,
          pivotX = role.defaultPivotX,
          pivotY = role.defaultPivotY,
        )

      pushUndoSnapshot()
      _uiState.update { s ->
        val existingIdx = s.layers.indexOfFirst { it.role == role }
        val updatedLayers =
          if (existingIdx >= 0) {
            s.layers.mapIndexed { idx, layer ->
              if (idx == existingIdx) {
                layer.copy(
                  pivotX = role.defaultPivotX,
                  pivotY = role.defaultPivotY,
                  stageX = sx,
                  stageY = sy,
                  bitmap = staged,
                )
              } else {
                layer
              }
            }
          } else {
            val newLayer =
              PuppetLayer(
                id = canonicalLayerId(role),
                name = role.defaultLayerName,
                role = role,
                zIndex = role.defaultZIndex,
                pivotX = role.defaultPivotX,
                pivotY = role.defaultPivotY,
                stageX = sx,
                stageY = sy,
                parentLayerId = GreenScreenProcessor.defaultParentFor(role),
                bitmap = staged,
              )
            (s.layers + newLayer).sortedByDescending { it.zIndex }
          }
        val targetId = updatedLayers.firstOrNull { it.role == role }?.id ?: s.selectedLayerId
        withRecomputedTransforms(
          s.copy(
            layers = updatedLayers,
            selectedLayerId = targetId,
            bones = AutoRigger.generateRig(updatedLayers),
            statusMessage = "PNG importé (${role.displayLabel})",
          )
        )
      }
      markTransformDirty(20)
    }
  }

  fun replaceLayerSprite(layerId: String, uri: Uri) {
    val ctx = getApplication<Application>()
    val targetLayer = _uiState.value.layers.firstOrNull { it.id == layerId }
    val refBmp = _uiState.value.importedFullBitmap

    viewModelScope.launch {
      val raw = withContext(Dispatchers.IO) { GreenScreenProcessor.loadBitmapFromUri(ctx, uri, 1400) }
      if (raw == null) return@launch
      val refW = refBmp?.width ?: raw.width
      val refH = refBmp?.height ?: raw.height
      val staged =
        withContext(Dispatchers.Default) {
          val transparent = GreenScreenProcessor.removeChromaKeyGreenBackground(raw)
          GreenScreenProcessor.placeFullFrameOnStage(transparent, refW, refH)
        }
      val role = targetLayer?.role ?: PartRole.CUSTOM
      val (sx, sy) =
        GreenScreenProcessor.stagePositionForPivot(
          stageWidthPx = staged.width,
          stageHeightPx = staged.height,
          pivotX = targetLayer?.pivotX ?: role.defaultPivotX,
          pivotY = targetLayer?.pivotY ?: role.defaultPivotY,
        )

      pushUndoSnapshot()
      _uiState.update { s ->
        val updated =
          s.layers.map {
            if (it.id == layerId) it.copy(stageX = sx, stageY = sy, bitmap = staged) else it
          }
        withRecomputedTransforms(
          s.copy(
            layers = updated,
            bones = AutoRigger.generateRig(updated),
            statusMessage = "PNG remplacé (${staged.width}×${staged.height})",
          )
        )
      }
      markTransformDirty(20)
    }
  }

  fun batchImportCutouts(uris: List<Uri>) {
    if (uris.isEmpty()) return
    val ctx = getApplication<Application>()
    val refBmp = _uiState.value.importedFullBitmap

    viewModelScope.launch {
      val newLayers =
        withContext(Dispatchers.Default) {
          uris.mapIndexedNotNull { idx, uri ->
            val raw = GreenScreenProcessor.loadBitmapFromUri(ctx, uri, 1400) ?: return@mapIndexedNotNull null
            val role = AI_DECOMPOSE_ROLES.getOrElse(idx) { PartRole.CUSTOM }
            val refW = refBmp?.width ?: raw.width
            val refH = refBmp?.height ?: raw.height
            val transparent = GreenScreenProcessor.removeChromaKeyGreenBackground(raw)
            val staged = GreenScreenProcessor.placeFullFrameOnStage(transparent, refW, refH)
            val (sx, sy) =
              GreenScreenProcessor.stagePositionForPivot(
                stageWidthPx = staged.width,
                stageHeightPx = staged.height,
                pivotX = role.defaultPivotX,
                pivotY = role.defaultPivotY,
              )
            PuppetLayer(
              id = canonicalLayerId(role),
              name = if (idx < AI_DECOMPOSE_ROLES.size) role.defaultLayerName else "Custom_Part_${idx + 1}",
              role = role,
              zIndex = if (idx < AI_DECOMPOSE_ROLES.size) role.defaultZIndex else (10 + idx),
              pivotX = role.defaultPivotX,
              pivotY = role.defaultPivotY,
              stageX = sx,
              stageY = sy,
              parentLayerId = GreenScreenProcessor.defaultParentFor(role),
              bitmap = staged,
            )
          }.sortedByDescending { it.zIndex }
        }

      if (newLayers.isEmpty()) return@launch
      pushUndoSnapshot()
      val bones = AutoRigger.generateRig(newLayers)
      val kfs = AutoRigger.createStarterKeyframes(newLayers)
      springStates.clear()
      _uiState.update {
        withRecomputedTransforms(
          it.copy(
            layers = newLayers,
            selectedLayerId = newLayers.firstOrNull()?.id,
            bones = bones,
            keyframes = kfs,
            selectedKeyframeId = kfs.firstOrNull()?.id,
            importedSourceLabel = "Manual_PNG_${newLayers.size}Parts",
            statusMessage = "${newLayers.size} PNG importés (fond vert retiré)",
          )
        )
      }
      markTransformDirty(30)
    }
  }

  // --- Exports & Project Load ---

  fun exportAnimation(format: ExportFormat, shareAfter: Boolean = true) {
    val ctx = getApplication<Application>()
    val s = _uiState.value
    if (s.exportState.isExporting) return

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          exportState =
            ExportState(
              isExporting = true,
              progress = 0.02f,
              message = "Rendering ${format.label}...",
            )
        )
      }

      val result =
        runCatching {
          withContext(Dispatchers.Default) {
            when (format) {
              ExportFormat.PNG_ZIP ->
                ProjectExporter.exportPngSequenceZip(
                  ctx,
                  s.layers,
                  s.keyframes,
                  s.physicsConfig,
                  s.totalFrames,
                  s.fps,
                ) { p ->
                  _uiState.update { st -> st.copy(exportState = st.exportState.copy(progress = p)) }
                }
              ExportFormat.GIF ->
                ProjectExporter.exportAnimatedGif(
                  ctx,
                  s.layers,
                  s.keyframes,
                  s.physicsConfig,
                  s.totalFrames,
                  s.fps,
                ) { p ->
                  _uiState.update { st -> st.copy(exportState = st.exportState.copy(progress = p)) }
                }
              ExportFormat.MP4 ->
                ProjectExporter.exportMp4Video(
                  ctx,
                  s.layers,
                  s.keyframes,
                  s.physicsConfig,
                  s.totalFrames,
                  s.fps,
                ) { p ->
                  _uiState.update { st -> st.copy(exportState = st.exportState.copy(progress = p)) }
                }
              ExportFormat.SPRITE_SHEET ->
                ProjectExporter.exportSpriteSheetPng(
                  ctx,
                  s.layers,
                  s.keyframes,
                  s.physicsConfig,
                  s.totalFrames,
                  s.fps,
                ) { p ->
                  _uiState.update { st -> st.copy(exportState = st.exportState.copy(progress = p)) }
                }
              ExportFormat.PROJECT_JSON ->
                ProjectExporter.exportJsonProject(
                  ctx,
                  s.layers,
                  s.bones,
                  s.keyframes,
                  s.physicsConfig,
                  s.totalFrames,
                  s.fps,
                )
            }
          }
        }

      result.fold(
        onSuccess = { file ->
          _uiState.update {
            it.copy(
              exportState =
                ExportState(
                  isExporting = false,
                  progress = 1f,
                  lastExportedFile = file,
                  lastExportMime = format.mimeType,
                  message = "Exported ${file.name} (${file.length() / 1024} KB)",
                ),
              statusMessage = "Ready: ${file.name}",
            )
          }
          if (shareAfter) {
            runCatching { ProjectExporter.shareExportedFile(ctx, file, format.mimeType) }
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              exportState =
                ExportState(
                  isExporting = false,
                  progress = 0f,
                  message = "Export failed: ${err.localizedMessage ?: "codec unavailable"}",
                )
            )
          }
        },
      )
    }
  }

  fun importJsonProjectUri(uri: Uri) {
    val ctx = getApplication<Application>()
    viewModelScope.launch {
      val result =
        runCatching {
          withContext(Dispatchers.IO) {
            val text =
              ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot read JSON file")
            ProjectExporter.importJsonProject(text)
          }
        }
      result.fold(
        onSuccess = { data ->
          pushUndoSnapshot()
          springStates.clear()
          _uiState.update {
            withRecomputedTransforms(
              it.copy(
                layers = data.layers,
                selectedLayerId = data.layers.firstOrNull()?.id,
                bones = data.bones,
                keyframes = data.keyframes,
                selectedKeyframeId = data.keyframes.firstOrNull()?.id,
                physicsConfig = data.physics,
                totalFrames = data.totalFrames,
                fps = data.fps,
                importedSourceLabel = uri.lastPathSegment ?: "Loaded_Project.json",
                statusMessage = "Loaded JSON project (${data.layers.size} layers)",
              )
            )
          }
          markTransformDirty(24)
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(statusMessage = "Invalid project JSON: ${err.localizedMessage}")
          }
        },
      )
    }
  }

  fun renderPreviewSnapshotBitmap(): Bitmap {
    val s = _uiState.value
    return PuppetFrameRenderer.renderToBitmap(500, 600, s.layers, s.worldTransforms, null)
  }

  override fun onCleared() {
    simLoopJob?.cancel()
    activeAiJob?.cancel()
    super.onCleared()
  }
}
