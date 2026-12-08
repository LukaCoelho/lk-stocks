package com.example.data.remote

import com.example.data.remote.dto.ApiResponse
import com.example.data.remote.dto.CreateAlertRequest
import com.example.data.remote.dto.RemoteAlertDto
import com.example.data.remote.dto.RemoteAssetDto
import com.example.data.remote.dto.RemoteQuoteDto
import com.example.data.remote.dto.UpdateAlertRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface BackendApiService {

    @GET("api/health")
    suspend fun checkHealth(): Response<Map<String, Any>>

    // ASSETS
    @GET("api/assets/search")
    suspend fun searchAssets(
        @Query("q") query: String,
        @Query("category") category: String? = null
    ): Response<ApiResponse<List<com.example.data.remote.dto.CatalogInstrumentDto>>>

    @GET("api/assets")
    suspend fun getAssets(
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<List<RemoteAssetDto>>>

    @POST("api/assets")
    suspend fun createAsset(
        @Body asset: RemoteAssetDto,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<RemoteAssetDto>>

    @DELETE("api/assets/{symbol}")
    suspend fun deleteAsset(
        @Path("symbol") symbol: String,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<Unit>>

    // ALERTS
    @GET("api/alerts")
    suspend fun getAlerts(
        @Header("x-user-id") userId: String = "default_user",
        @Query("status") status: String? = null,
        @Query("asset") asset: String? = null
    ): Response<ApiResponse<List<RemoteAlertDto>>>

    @GET("api/alerts/{id}")
    suspend fun getAlertById(
        @Path("id") id: String,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<RemoteAlertDto>>

    @POST("api/alerts")
    suspend fun createAlert(
        @Body request: CreateAlertRequest,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<RemoteAlertDto>>

    @PUT("api/alerts/{id}")
    suspend fun updateAlert(
        @Path("id") id: String,
        @Body request: UpdateAlertRequest,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<RemoteAlertDto>>

    @DELETE("api/alerts/{id}")
    suspend fun deleteAlert(
        @Path("id") id: String,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<Unit>>

    @DELETE("api/alerts/asset/{symbol}")
    suspend fun deleteAlertsForAsset(
        @Path("symbol") symbol: String,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<Unit>>

    @POST("api/alerts/reset")
    suspend fun resetAlerts(
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<List<RemoteAlertDto>>>

    // PRICES
    @GET("api/prices")
    suspend fun getPrices(): Response<ApiResponse<Map<String, RemoteQuoteDto>>>

    @GET("api/prices/{symbol}")
    suspend fun getPriceForSymbol(
        @Path("symbol") symbol: String
    ): Response<ApiResponse<RemoteQuoteDto>>

    // FCM PUSH NOTIFICATIONS & TEST TRIGGER
    @POST("api/fcm/token")
    suspend fun registerFcmToken(
        @Body request: com.example.data.remote.dto.RegisterFcmTokenRequest,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<Any>>

    @POST("api/alerts/test-trigger")
    suspend fun triggerTestAlert(
        @Body request: com.example.data.remote.dto.TestTriggerAlertRequest,
        @Header("x-user-id") userId: String = "default_user"
    ): Response<ApiResponse<RemoteAlertDto>>
}
