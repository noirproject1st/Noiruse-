package com.example.util

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * On-device ML Kit translation specifically supporting English <-> Bangla.
 * Translates text chunks privately on device after downloading the ~30MB model if needed.
 */
object MlKitTranslateHelper {
    fun supportsOnDevicePair(targetLanguageCode: String): Boolean {
        val code = targetLanguageCode.lowercase()
        return code == "en" || code == "bn"
    }

    /**
     * Translates [paragraphs] into [targetLangCode] ("en" or "bn") using ML Kit.
     * Infers the opposite source language (bn -> en, or en -> bn) so no extra detection dependency is needed.
     */
    suspend fun translateParagraphs(
        paragraphs: List<String>,
        targetLangCode: String,
        sourceLangCode: String? = null,
    ): Result<List<String>> {
        val target = when (targetLangCode.lowercase()) {
            "bn" -> TranslateLanguage.BENGALI
            "en" -> TranslateLanguage.ENGLISH
            else -> return Result.failure(IllegalArgumentException("Unsupported ML Kit language: $targetLangCode"))
        }
        val inferredSource = sourceLangCode ?: detectRoughLanguage(paragraphs)
        val source = if (inferredSource == target) {
            if (target == TranslateLanguage.ENGLISH) TranslateLanguage.BENGALI else TranslateLanguage.ENGLISH
        } else {
            inferredSource
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source)
            .setTargetLanguage(target)
            .build()
        val translator = Translation.getClient(options)

        return try {
            val conditions = DownloadConditions.Builder().build()
            val modelReady = suspendCancellableCoroutine { cont ->
                translator.downloadModelIfNeeded(conditions)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
            }
            if (modelReady.isFailure) {
                return Result.failure(modelReady.exceptionOrNull() ?: IllegalStateException("Model download failed"))
            }

            val translated = ArrayList<String>(paragraphs.size)
            for (text in paragraphs) {
                if (text.isBlank()) {
                    translated.add(text)
                    continue
                }
                val chunkResult = suspendCancellableCoroutine { cont ->
                    translator.translate(text)
                        .addOnSuccessListener { out -> if (cont.isActive) cont.resume(out) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(text) }
                }
                translated.add(chunkResult)
            }
            Result.success(translated)
        } catch (err: Exception) {
            Result.failure(err)
        } finally {
            runCatching { translator.close() }
        }
    }

    /**
     * Fast Unicode-range check for Bengali characters (U+0980..U+09FF).
     */
    fun detectRoughLanguage(paragraphs: List<String>): String {
        var bengaliChars = 0
        var latinChars = 0
        for (p in paragraphs) {
            for (ch in p) {
                if (ch in '\u0980'..'\u09FF') bengaliChars++
                else if (ch in 'a'..'z' || ch in 'A'..'Z') latinChars++
            }
            if (bengaliChars + latinChars > 400) break
        }
        return if (bengaliChars > latinChars / 3 && bengaliChars > 0) {
            TranslateLanguage.BENGALI
        } else {
            TranslateLanguage.ENGLISH
        }
    }
}
