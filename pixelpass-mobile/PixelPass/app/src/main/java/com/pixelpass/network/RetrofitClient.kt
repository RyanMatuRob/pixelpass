package com.pixelpass.network

import com.pixelpass.BuildConfig
import com.pixelpass.core.PixelPassLog
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.Response
import java.util.concurrent.TimeUnit
import com.pixelpass.network.ScanRequest
import com.pixelpass.network.ScanResponse

data class LoginRequest(
    val identifier: String,
    val password: String,
    val keepSignedIn: Boolean = true // Default to true or map to a mobile checkbox
)
data class LoginResponse(val message: String, val token: String, val role: String)
data class PassStatusResponse(
    val used: Boolean = false,
    val decision: String? = null,
    val scannedAt: String? = null
)
data class FallbackApproveRequest(val nonce: String)
data class FallbackApproveResponse(val approved: Boolean = false, val decision: String? = null)

interface PixelPassApi {
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/scan")
    suspend fun verifyScan(@Body request: ScanRequest): Response<ScanResponse>

    @GET("api/scan/status/{nonce}")
    suspend fun getPassStatus(
        @Header("Authorization") authorization: String,
        @Path("nonce") nonce: String
    ): Response<PassStatusResponse>

    @POST("api/scan/fallback-approve")
    suspend fun approveFallback(
        @Header("Authorization") authorization: String,
        @Body request: FallbackApproveRequest
    ): Response<FallbackApproveResponse>
}

object RetrofitClient {
    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        // Only log network traffic in Debug mode to protect sensitive data in Production
        if (BuildConfig.DEBUG) {
            val loggingInterceptor = HttpLoggingInterceptor { message ->
                PixelPassLog.d(PixelPassLog.NET, message)
            }.apply {
                // Full bodies are visible in Logcat and the Network Inspector while
                // credentials are stripped from the headers before they are logged.
                level = HttpLoggingInterceptor.Level.BODY
                redactHeader("Authorization")
                redactHeader("Cookie")
            }
            builder.addInterceptor(loggingInterceptor)
        }

        builder.build()
    }

    val instance: PixelPassApi by lazy {
        Retrofit.Builder()
            // Dynamically pulls the URL based on the current build     type (Debug vs Release)
            .baseUrl(BuildConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PixelPassApi::class.java)
    }
}