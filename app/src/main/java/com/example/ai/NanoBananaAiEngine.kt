package com.example.ai

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlin.math.min
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val IMAGE_GEN_TIMEOUT_MS = 65_000L

object NanoBananaAiEngine {

  private val nanoBananaImageModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-nano-banana-2.1",
      generationConfig =
        generationConfig { responseModalities = listOf(ResponseModality.IMAGE) },
    )
  }

  fun buildPartInstruction(partName: String): String =
    """
    Tu prépares les calques d'un pantin 2D. À partir de l'image jointe, produis uniquement la pièce : $partName.
    1. Garde la même taille d'image, la même position, la même échelle, la même pose.
    2. Garde le style, les traits et les couleurs d'origine.
    3. Complète les zones de cette pièce cachées par d'autres pièces.
    4. N'ajoute aucune autre partie du corps ni aucun décor.
    5. Le personnage reste entièrement habillé : complète les vêtements là où ils sont cachés.
    6. Fond vert uni #00FF00, sans ombre.
    """.trimIndent()

  private fun preparePayloadBitmap(source: Bitmap, maxDim: Int = 1024): Bitmap {
    val scale = min(maxDim / source.width.toFloat(), maxDim / source.height.toFloat())
    if (scale >= 1f) return source
    val w = (source.width * scale).toInt().coerceAtLeast(64)
    val h = (source.height * scale).toInt().coerceAtLeast(64)
    return Bitmap.createScaledBitmap(source, w, h, true)
  }

  /**
   * Sends a single request to gemini-nano-banana-2.1 with the complete original image
   * and the exact instruction for [partName].
   */
  suspend fun generateSinglePartLayer(
    originalImage: Bitmap,
    partName: String,
  ): Bitmap {
    val payload = preparePayloadBitmap(originalImage, 1024)
    val prompt =
      content {
        image(payload)
        text(buildPartInstruction(partName))
      }
    val response =
      withTimeout(IMAGE_GEN_TIMEOUT_MS) {
        nanoBananaImageModel.generateContent(prompt)
      }
    val imagePart =
      response.candidates.firstOrNull()?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()
    return imagePart?.image
      ?: error("Aucune image renvoyée pour « $partName ».")
  }

  fun isQuotaError(e: Throwable): Boolean {
    if (e is QuotaExceededException) return true
    val msg = e.message.orEmpty().lowercase()
    return "quota" in msg || "429" in msg || "resource_exhausted" in msg || "rate limit" in msg
  }

  fun formatShortQuotaOrError(e: Throwable): String {
    val msg = e.message.orEmpty().lowercase()
    return when {
      ("free_tier" in msg || "free tier" in msg) && ("limit: 0" in msg || "limit:0" in msg) ->
        "Quota atteint (Free Tier limit: 0). Pièces déjà faites conservées."
      isQuotaError(e) ->
        "Quota IA atteint. Arrêt — les pièces déjà faites sont conservées."
      e is TimeoutCancellationException ->
        "Délai dépassé pour l'IA. Arrêt — pièces déjà faites conservées."
      else -> {
        val raw = e.localizedMessage?.lineSequence()?.firstOrNull { it.isNotBlank() }.orEmpty()
        if (raw.isBlank()) "Erreur IA. Arrêt." else raw.take(120)
      }
    }
  }
}
