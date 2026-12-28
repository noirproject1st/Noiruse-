package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SpeechState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val chunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val speechRate: Float = 1.0f,
    val error: String? = null,
)

class PageSpeechHelper(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var pendingStart: Boolean = false
    private var chunks: List<String> = emptyList()
    private var currentIndex: Int = 0

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    fun speak(title: String, fullText: String, rate: Float = _state.value.speechRate) {
        val cleanChunks = chunkText(fullText)
        if (cleanChunks.isEmpty()) {
            _state.value = SpeechState(error = "No readable text found on this page.")
            return
        }
        chunks = cleanChunks
        currentIndex = 0
        val clampedRate = rate.coerceIn(0.6f, 2.0f)
        _state.value = SpeechState(
            isActive = true,
            isPlaying = true,
            title = title,
            chunkIndex = 0,
            totalChunks = chunks.size,
            speechRate = clampedRate,
            error = null,
        )
        if (isInitialized && tts != null) {
            speakCurrentChunk()
        } else {
            pendingStart = true
            ensureInitialized()
        }
    }

    fun pause() {
        tts?.stop()
        _state.value = _state.value.copy(isPlaying = false)
    }

    fun resume() {
        if (!_state.value.isActive || chunks.isEmpty()) return
        _state.value = _state.value.copy(isPlaying = true, error = null)
        if (isInitialized && tts != null) {
            speakCurrentChunk()
        } else {
            pendingStart = true
            ensureInitialized()
        }
    }

    fun setRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        tts?.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
        if (_state.value.isActive && _state.value.isPlaying && isInitialized) {
            speakCurrentChunk()
        }
    }

    fun stop() {
        pendingStart = false
        chunks = emptyList()
        currentIndex = 0
        runCatching { tts?.stop() }
        _state.value = SpeechState(speechRate = _state.value.speechRate)
    }

    fun release() {
        pendingStart = false
        chunks = emptyList()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isInitialized = false
        _state.value = SpeechState()
    }

    private fun ensureInitialized() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.language = Locale.getDefault()
                tts?.setSpeechRate(_state.value.speechRate)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        if (!_state.value.isPlaying || !_state.value.isActive) return
                        val next = currentIndex + 1
                        if (next < chunks.size) {
                            currentIndex = next
                            _state.value = _state.value.copy(chunkIndex = next)
                            speakCurrentChunk()
                        } else {
                            stop()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(isPlaying = false, error = "Speech playback failed.")
                    }
                })
                if (pendingStart && _state.value.isActive) {
                    pendingStart = false
                    speakCurrentChunk()
                }
            } else {
                pendingStart = false
                _state.value = _state.value.copy(
                    isPlaying = false,
                    error = "Text-to-speech engine is unavailable on this device.",
                )
            }
        }
    }

    private fun speakCurrentChunk() {
        val engine = tts ?: return
        val text = chunks.getOrNull(currentIndex) ?: return
        engine.setSpeechRate(_state.value.speechRate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "noiruse_chunk_$currentIndex")
    }

    companion object {
        const val DEFAULT_MAX_CHUNK_CHARS = 3500

        /**
         * Splits long articles at sentence boundaries so Android TextToSpeech never hits its
         * 4,000-character utterance limit.
         */
        fun chunkText(text: String, maxChars: Int = DEFAULT_MAX_CHUNK_CHARS): List<String> {
            val clean = text.replace(Regex("\\s+"), " ").trim()
            if (clean.isEmpty()) return emptyList()
            val safeMax = maxChars.coerceAtLeast(40)
            if (clean.length <= safeMax) return listOf(clean)

            val result = mutableListOf<String>()
            var start = 0
            while (start < clean.length) {
                val end = (start + safeMax).coerceAtMost(clean.length)
                if (end == clean.length) {
                    result.add(clean.substring(start).trim())
                    break
                }
                val slice = clean.substring(start, end)
                val sentenceCut = maxOf(
                    slice.lastIndexOf(". "),
                    slice.lastIndexOf("! "),
                    slice.lastIndexOf("? "),
                )
                val splitAt = when {
                    sentenceCut >= safeMax / 3 -> start + sentenceCut + 1
                    slice.lastIndexOf(' ') >= safeMax / 3 -> start + slice.lastIndexOf(' ')
                    else -> end
                }
                val piece = clean.substring(start, splitAt).trim()
                if (piece.isNotEmpty()) result.add(piece)
                start = splitAt
                while (start < clean.length && clean[start].isWhitespace()) start++
            }
            return result
        }
    }
}
