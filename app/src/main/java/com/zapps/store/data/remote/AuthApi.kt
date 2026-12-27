package com.zapps.store.data.remote

import com.zapps.store.data.model.ApiEnvelope
import com.zapps.store.data.model.AuthResult
import com.zapps.store.data.model.DeveloperStats
import com.zapps.store.data.model.StoreApp
import com.zapps.store.data.model.UserProfile
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class SignInRequest(val email: String, val password: String, val twoFactorCode: String? = null)
data class SignUpRequest(val name: String, val email: String, val password: String)
data class OtpRequest(val email: String, val otp: String)
data class ResendOtpRequest(val email: String)
data class VerifyTwoFactorRequest(val tempToken: String, val code: String)

interface AuthApi {
    @POST("auth/sign-in")
    suspend fun signIn(@Body body: SignInRequest): ApiEnvelope<AuthResult>

    @POST("auth/sign-up")
    suspend fun signUp(@Body body: SignUpRequest): ApiEnvelope<Map<String, String>>

    @POST("auth/verify-otp")
    suspend fun verifyOtp(@Body body: OtpRequest): ApiEnvelope<Any>

    @POST("auth/resend-otp")
    suspend fun resendOtp(@Body body: ResendOtpRequest): ApiEnvelope<Map<String, String>>

    @POST("auth/verify-2fa")
    suspend fun verifyTwoFactor(@Body body: VerifyTwoFactorRequest): ApiEnvelope<AuthResult>

    @GET("auth/me")
    suspend fun getMe(): ApiEnvelope<UserProfile>

    @POST("auth/refresh")
    suspend fun refresh(): ApiEnvelope<AuthResult>

    @GET("auth/clear-session")
    suspend fun signOut(): ApiEnvelope<Any>
}
