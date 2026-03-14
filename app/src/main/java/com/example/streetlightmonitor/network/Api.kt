package com.example.streetlightmonitor.network

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

object NetworkConfig {
    const val BASE_URL = "http://192.168.0.205:8000/"
}

data class HealthResponse(@SerializedName("ok") val ok: Boolean)

data class EventUploadDto(
    @SerializedName("created_at_ms") val createdAtMs: Long,
    @SerializedName("lat") val lat: Double,
    @SerializedName("lon") val lon: Double,
    @SerializedName("probability") val probability: Double,
    @SerializedName("frame_id") val frameId: Long
)

data class UploadResponse(@SerializedName("stored") val stored: Int)

// ✅ Incidents DTO
data class IncidentDto(
    @SerializedName("incident_id") val incidentId: Int,
    @SerializedName("count") val count: Int,
    @SerializedName("center_lat") val centerLat: Double,
    @SerializedName("center_lon") val centerLon: Double,
    @SerializedName("first_time_ms") val firstTimeMs: Long,
    @SerializedName("last_time_ms") val lastTimeMs: Long,
    @SerializedName("max_probability") val maxProbability: Double
)

data class IncidentsResponseDto(
    @SerializedName("eps_m") val epsM: Double,
    @SerializedName("min_samples") val minSamples: Int,
    @SerializedName("points_total") val pointsTotal: Int,
    @SerializedName("points_used") val pointsUsed: Int,
    @SerializedName("noise_points") val noisePoints: Int,
    @SerializedName("incidents") val incidents: List<IncidentDto>
)

interface ApiService {
    @GET("health")
    suspend fun health(): HealthResponse

    @POST("events")
    suspend fun uploadEvents(@Body events: List<EventUploadDto>): UploadResponse

    @GET("incidents")
    suspend fun getIncidents(
        @Query("eps_m") epsM: Double = 40.0,
        @Query("min_samples") minSamples: Int = 3,
        @Query("prob_threshold") probThreshold: Double = 0.85
    ): IncidentsResponseDto
}

object ApiClient {
    val api: ApiService by lazy {
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(NetworkConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}