package com.example.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

data class OAuthResponse(
    val access_token: String,
    val expires_in: String
)

data class StkPushRequest(
    val BusinessShortCode: String,
    val Password: String,
    val Timestamp: String,
    val TransactionType: String, // CustomerPayBillOnline
    val Amount: String,
    val PartyA: String, // phone number 2547XXXXXXXX
    val PartyB: String, // Shortcode
    val PhoneNumber: String, // phone number 2547XXXXXXXX
    val CallBackURL: String,
    val AccountReference: String,
    val TransactionDesc: String
)

data class StkPushResponse(
    val MerchantRequestID: String,
    val CheckoutRequestID: String,
    val ResponseCode: String,
    val ResponseDescription: String,
    val CustomerMessage: String
)

interface DarajaApi {
    @GET("oauth/v1/generate")
    suspend fun getAccessToken(
        @Header("Authorization") basicAuthHeader: String,
        @Query("grant_type") grantType: String = "client_credentials"
    ): Response<OAuthResponse>

    @POST("mpesa/stkpush/v1/processrequest")
    suspend fun getStkPush(
        @Header("Authorization") bearerTokenHeader: String,
        @Body request: StkPushRequest
    ): Response<StkPushResponse>
}
