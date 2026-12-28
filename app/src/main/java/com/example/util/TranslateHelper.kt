package com.example.util

import java.net.URLEncoder

data class TranslationLanguage(
    val code: String,
    val label: String,
)

object TranslateHelper {
    private val LANG_CODE_REGEX = Regex("^[a-zA-Z]{2,3}(-[a-zA-Z]{2,4})?$")

    val supportedLanguages: List<TranslationLanguage> = listOf(
        TranslationLanguage("en", "English"),
        TranslationLanguage("es", "Spanish"),
        TranslationLanguage("fr", "French"),
        TranslationLanguage("de", "German"),
        TranslationLanguage("pt", "Portuguese"),
        TranslationLanguage("it", "Italian"),
        TranslationLanguage("ja", "Japanese"),
        TranslationLanguage("ko", "Korean"),
        TranslationLanguage("zh-CN", "Chinese (Simplified)"),
        TranslationLanguage("bn", "Bengali"),
    )

    /**
     * Builds a free Google Translate Web URL for public http/https pages only.
     * Rejects local files, javascript:, data:, and invalid language codes.
     */
    fun buildTranslateUrl(sourceUrl: String, targetLanguageCode: String): String? {
        val cleanUrl = sourceUrl.trim()
        val isHttp = cleanUrl.startsWith("https://", ignoreCase = true) ||
            cleanUrl.startsWith("http://", ignoreCase = true)
        if (!isHttp) return null
        val cleanLang = targetLanguageCode.trim()
        if (!LANG_CODE_REGEX.matches(cleanLang)) return null
        val encodedUrl = runCatching { URLEncoder.encode(cleanUrl, "UTF-8") }.getOrNull() ?: return null
        return "https://translate.google.com/translate?sl=auto&tl=$cleanLang&u=$encodedUrl"
    }
}
