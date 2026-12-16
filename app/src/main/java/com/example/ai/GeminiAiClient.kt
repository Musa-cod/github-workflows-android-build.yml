package com.example.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.WritingStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

enum class AiAction {
  SUMMARIZE,
  REWRITE,
  EXPAND,
  FIX_GRAMMAR,
  TRANSLATE,
  GENERATE_TITLE,
  GENERATE_TAGS,
  CREATE_TODO,
  ASK_QUESTION,
}

sealed class AiResult {
  data class Success(val text: String) : AiResult()
  data object MissingApiKey : AiResult()
  data object Offline : AiResult()
  data class Error(val message: String) : AiResult()
}

/**
 * Invokes the Gemini API ONLY when the user explicitly requests an AI assistant action.
 * Uses the user's own encrypted Gemini API key stored via Keystore in PreferencesRepository.
 */
@Singleton
class GeminiAiClient @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val okHttpClient: OkHttpClient,
  private val preferencesRepository: PreferencesRepository,
) {

  suspend fun runAssistantAction(
    action: AiAction,
    noteTitle: String,
    noteContent: String,
    writingStyle: WritingStyle,
    targetLanguage: String = "English",
    userQuestion: String = "",
  ): AiResult =
    withContext(Dispatchers.IO) {
      if (!isNetworkAvailable()) {
        return@withContext AiResult.Offline
      }

      val apiKey = preferencesRepository.getGeminiApiKey()?.trim()
      if (apiKey.isNullOrBlank()) {
        return@withContext AiResult.MissingApiKey
      }

      val prompt =
        buildPrompt(
          action = action,
          noteTitle = noteTitle,
          noteContent = noteContent,
          writingStyle = writingStyle,
          targetLanguage = targetLanguage,
          userQuestion = userQuestion,
        )

      val requestBodyJson =
        JSONObject().apply {
          put(
            "contents",
            JSONArray().apply {
              put(
                JSONObject().apply {
                  put(
                    "parts",
                    JSONArray().apply {
                      put(JSONObject().apply { put("text", prompt) })
                    },
                  )
                }
              )
            },
          )
        }

      val request =
        Request.Builder()
          .url(GEMINI_ENDPOINT)
          .addHeader("Content-Type", "application/json")
          .addHeader("x-goog-api-key", apiKey)
          .post(requestBodyJson.toString().toRequestBody("application/json".toMediaType()))
          .build()

      runCatching {
        okHttpClient.newCall(request).execute().use { response ->
          val bodyStr = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            val apiError =
              runCatching {
                JSONObject(bodyStr).optJSONObject("error")?.optString("message")
              }.getOrNull()
            return@withContext AiResult.Error(
              apiError?.takeIf { it.isNotBlank() } ?: "Gemini API error (${response.code})"
            )
          }

          val root = JSONObject(bodyStr)
          val text =
            root
              .optJSONArray("candidates")
              ?.optJSONObject(0)
              ?.optJSONObject("content")
              ?.optJSONArray("parts")
              ?.optJSONObject(0)
              ?.optString("text")
              ?.trim()

          if (text.isNullOrBlank()) {
            AiResult.Error("Gemini returned an empty response.")
          } else {
            AiResult.Success(text)
          }
        }
      }.getOrElse { throwable ->
        AiResult.Error(throwable.localizedMessage ?: "Failed to connect to Gemini.")
      }
    }

  private fun buildPrompt(
    action: AiAction,
    noteTitle: String,
    noteContent: String,
    writingStyle: WritingStyle,
    targetLanguage: String,
    userQuestion: String,
  ): String {
    val styleGuide = "Writing style requirement: ${writingStyle.displayName} (${writingStyle.promptInstruction})"
    val contextBlock = "Note Title: ${noteTitle.ifBlank { "(Untitled)" }}\n\nNote Content:\n$noteContent"

    return when (action) {
      AiAction.SUMMARIZE ->
        "$styleGuide\n\nSummarize the following note clearly with key takeaways:\n\n$contextBlock"
      AiAction.REWRITE ->
        "$styleGuide\n\nRewrite the following note preserving all facts and formatting in Markdown:\n\n$contextBlock"
      AiAction.EXPAND ->
        "$styleGuide\n\nExpand and enrich the following note with helpful detail and structure in Markdown:\n\n$contextBlock"
      AiAction.FIX_GRAMMAR ->
        "$styleGuide\n\nFix grammar, spelling, and punctuation while preserving the original meaning and Markdown:\n\n$contextBlock"
      AiAction.TRANSLATE ->
        "$styleGuide\n\nTranslate the following note naturally into $targetLanguage while preserving Markdown formatting:\n\n$contextBlock"
      AiAction.GENERATE_TITLE ->
        "$styleGuide\n\nGenerate ONE concise, fitting title (no quotes, max 10 words) for this note:\n\n$contextBlock"
      AiAction.GENERATE_TAGS ->
        "Return 3 to 6 relevant single-word or hyphenated tags separated by commas (no # symbols, no extra explanation) for this note:\n\n$contextBlock"
      AiAction.CREATE_TODO ->
        "$styleGuide\n\nExtract actionable to-do items from this note. Return one task per line with no bullets or numbering:\n\n$contextBlock"
      AiAction.ASK_QUESTION ->
        "$styleGuide\n\nAnswer the user's question based on the note below.\n\nQuestion: $userQuestion\n\n$contextBlock"
    }
  }

  private fun isNetworkAvailable(): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  companion object {
    private const val GEMINI_ENDPOINT =
      "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
  }
}
