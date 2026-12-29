package com.sehatsaathi.app.data.remote

import com.sehatsaathi.app.BuildConfig
import com.sehatsaathi.app.data.local.DailyHealthEntity
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class AiChatRequest(
    val message: String,
    val language: String = "hinglish",
    val provider: String = "gemini",
    val history: List<Map<String, String>> = emptyList(),
    val healthContext: Map<String, Any?>? = null
)

data class AiChatResponse(
    val reply: String,
    val provider: String
)

data class NutritionParseRequest(
    val text: String,
    val provider: String = "gemini"
)

data class NutritionItemDto(
    val name: String,
    val quantity: String,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double
)

data class NutritionParseResponse(
    val items: List<NutritionItemDto>,
    val note: String?
)

data class HealthSyncRequest(
    val records: List<DailyHealthEntity>
)

interface SehatSaathiApi {
    @GET("api/health/status")
    suspend fun checkStatus(): Response<Map<String, Any>>

    @POST("api/ai/chat")
    suspend fun chat(@Body request: AiChatRequest): AiChatResponse

    @POST("api/ai/nutrition")
    suspend fun parseNutrition(@Body request: NutritionParseRequest): NutritionParseResponse

    @POST("api/health/sync")
    suspend fun syncHealthRecords(@Body request: HealthSyncRequest): Response<Map<String, Any>>

    @POST("api/health/pending")
    suspend fun pushPendingChange(
        @Query("type") actionType: String,
        @Body payloadJson: String
    ): Response<Map<String, Any>>

    @DELETE("api/health/data")
    suspend fun deleteAllCloudData(): Response<Map<String, Any>>
}

object BackendClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val api: SehatSaathiApi by lazy {
        val base = BuildConfig.BACKEND_BASE_URL.trimEnd('/') + "/"
        Retrofit.Builder()
            .baseUrl(base)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SehatSaathiApi::class.java)
    }
}
