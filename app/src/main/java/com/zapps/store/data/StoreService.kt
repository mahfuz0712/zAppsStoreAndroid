package com.zapps.store.data

import com.google.gson.JsonElement
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

typealias Body_ = Map<String, @JvmSuppressWildcards Any>
typealias Done = ApiEnvelope<JsonElement>

/** The same HTTP contract the web app uses. */
interface StoreService {
    // Catalog
    @GET("apps/get-apps") suspend fun apps(): ApiEnvelope<List<StoreApp>>
    @GET("apps/{id}") suspend fun app(@Path("id") id: String): ApiEnvelope<StoreApp>
    @GET("apps/{id}/releases") suspend fun releases(@Path("id") id: String): ApiEnvelope<List<Release>>
    @POST("apps/{id}/track-download") suspend fun trackDownload(@Path("id") id: String): Done

    // Reviews
    @GET("apps/{id}/reviews") suspend fun reviews(@Path("id") id: String, @Query("page") page: Int, @Query("sort") sort: String): ApiEnvelope<ReviewPage>
    @GET("apps/{id}/reviews/summary") suspend fun reviewSummary(@Path("id") id: String): ApiEnvelope<ReviewSummary>
    @GET("apps/{id}/reviews/my-review") suspend fun myReview(@Path("id") id: String): ApiEnvelope<MyReview>
    @POST("apps/{id}/reviews") suspend fun addReview(@Path("id") id: String, @Body body: Body_): Done
    @PATCH("apps/{id}/reviews/{review}") suspend fun editReview(@Path("id") id: String, @Path("review") review: String, @Body body: Body_): Done
    @DELETE("apps/{id}/reviews/{review}") suspend fun deleteReview(@Path("id") id: String, @Path("review") review: String): Done
    @POST("apps/{id}/reviews/{review}/helpful") suspend fun helpful(@Path("id") id: String, @Path("review") review: String): ApiEnvelope<HelpfulResult>

    // Authentication
    @POST("auth/sign-up") suspend fun signUp(@Body body: Body_): Done
    @POST("auth/verify-otp") suspend fun verifyOtp(@Body body: Body_): Done
    @POST("auth/resend-otp") suspend fun resendOtp(@Body body: Body_): Done
    @POST("auth/sign-in") suspend fun signIn(@Body body: Body_): ApiEnvelope<AuthResult>
    @POST("auth/verify-2fa") suspend fun verifyTwoFactor(@Body body: Body_): ApiEnvelope<AuthResult>
    @POST("auth/oauth/exchange") suspend fun exchangeCode(@Body body: Body_): ApiEnvelope<AuthResult>
    @POST("auth/github/link-ticket") suspend fun linkTicket(): ApiEnvelope<LinkTicket>
    @GET("auth/me") suspend fun me(): ApiEnvelope<User>
    @GET("auth/clear-session") suspend fun signOut(): Done
    @GET("auth/clear-session-all-device") suspend fun signOutEverywhere(): Done
    @POST("auth/forgot-password") suspend fun forgotPassword(@Body body: Body_): Done
    @POST("auth/verify-forgot-otp") suspend fun verifyForgotOtp(@Body body: Body_): ApiEnvelope<ResetToken>
    @POST("auth/resend-forgot-otp") suspend fun resendForgotOtp(@Body body: Body_): Done
    @POST("auth/reset-password") suspend fun resetPassword(@Body body: Body_): Done

    // Account
    @GET("users/get-avatar-url/{file}") suspend fun avatarUrl(@Path("file") file: String): ApiEnvelope<String>
    @GET("users/developer/{id}") suspend fun developer(@Path("id") id: String): ApiEnvelope<DeveloperProfile>
    @PATCH("users/update-profile") suspend fun updateProfile(@Body body: Body_): Done
    @Multipart @PATCH("users/update-avatar") suspend fun updateAvatar(@Part avatar: MultipartBody.Part): Done
    @PATCH("users/change-password") suspend fun changePassword(@Body body: Body_): Done
    @PATCH("users/update-preferences") suspend fun updatePreferences(@Body body: Body_): Done
    @PATCH("users/update-notification-settings") suspend fun updateNotificationSettings(@Body body: Body_): Done
    @DELETE("users/delete-account") suspend fun deleteAccount(): Done
    @POST("users/apply-dev") suspend fun applyForDeveloper(): Done
    @POST("users/like-app/{id}") suspend fun toggleLike(@Path("id") id: String): ApiEnvelope<LikeResult>
    @GET("users/liked-apps") suspend fun likedApps(): ApiEnvelope<List<StoreApp>>
    @POST("users/2fa/setup") suspend fun setupTwoFactor(): ApiEnvelope<TwoFactorSetup>
    @POST("users/2fa/verify-setup") suspend fun verifyTwoFactorSetup(@Body body: Body_): Done
    @PATCH("users/toggle-two-factor") suspend fun toggleTwoFactor(@Body body: Body_): Done

    // Notifications
    @GET("notifications") suspend fun notifications(): ApiEnvelope<List<AppNotification>>
    @PATCH("notifications/read-all") suspend fun readAllNotifications(): Done
    @PATCH("notifications/{id}/read") suspend fun readNotification(@Path("id") id: String): Done
    @DELETE("notifications/{id}") suspend fun deleteNotification(@Path("id") id: String): Done

    // Push
    @POST("devices") suspend fun registerDevice(@Body body: Body_): Done
    @HTTP(method = "DELETE", path = "devices", hasBody = true) suspend fun removeDevice(@Body body: Body_): Done

    // Payments
    @GET("payment-methods") suspend fun paymentMethods(): ApiEnvelope<List<PaymentMethod>>
    @POST("payment-methods/card") suspend fun addCard(@Body body: Body_): Done
    @POST("payment-methods/mobile-banking") suspend fun addMobileBanking(@Body body: Body_): Done
    @PATCH("payment-methods/{id}/set-default") suspend fun setDefaultPayment(@Path("id") id: String): Done
    @DELETE("payment-methods/{id}") suspend fun removePayment(@Path("id") id: String): Done
    @GET("purchases/my-purchases") suspend fun purchases(): ApiEnvelope<List<Purchase>>
    @GET("purchases/status/{id}") suspend fun purchaseStatus(@Path("id") id: String): ApiEnvelope<PurchaseStatus>
    @POST("purchases") suspend fun purchase(@Body body: Body_): Done

    // Developer
    @GET("apps/dev/stats") suspend fun devStats(): ApiEnvelope<DevStats>
    @GET("apps/my-apps") suspend fun publishedByMe(): ApiEnvelope<List<StoreApp>>
    @GET("users/get-public-repos") suspend fun repos(): ApiEnvelope<List<Repo>>
    @POST("apps/create-app") suspend fun createApp(@Body body: Body_): Done

    // Admin
    @GET("apps/admin/all") suspend fun allApps(): ApiEnvelope<List<StoreApp>>
    @PATCH("apps/publish/{id}") suspend fun publish(@Path("id") id: String): Done
    @PATCH("apps/{id}/unpublish") suspend fun unpublish(@Path("id") id: String): Done
    @DELETE("apps/{id}") suspend fun deleteApp(@Path("id") id: String): Done
    @GET("users/get-all-users") suspend fun users(): ApiEnvelope<List<User>>
    @PATCH("users/update-user/{id}") suspend fun updateUser(@Path("id") id: String, @Body body: Body_): Done
    @PATCH("users/disable-enable/{id}") suspend fun toggleUser(@Path("id") id: String): Done
    @DELETE("users/delete-user/{id}") suspend fun deleteUser(@Path("id") id: String): Done
    @PATCH("users/approve-dev/{id}") suspend fun approveDeveloper(@Path("id") id: String): Done
}

data class TwoFactorSetup(
    val secret: String = "",
    val provisioningUri: String = "",
    val backupCodes: List<String> = emptyList()
)
