package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

/**
 * Servicio para el flujo OAuth "Device Code" de Google — el mismo mecanismo
 * que usan YouTube o Netflix en TVs: la TV muestra un código de 8 caracteres,
 * el usuario lo ingresa en google.com/device desde su celular o compu, y la
 * TV recibe un access_token + refresh_token reales sin copiar/pegar nada.
 *
 * Referencia oficial:
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device
 */
interface AuthApiService {

  @FormUrlEncoded
  @POST("device/code")
  suspend fun requestDeviceCode(
    @Field("client_id") clientId: String,
    @Field("scope") scope: String
  ): DeviceCodeResponse

  // Devuelto como Response<> (no lanza excepción en 4xx) porque mientras el
  // usuario todavía no confirmó desde el celular, Google responde con un
  // HTTP 400 y body {"error":"authorization_pending"} — es una respuesta
  // esperada del polling, no una falla real.
  @FormUrlEncoded
  @POST("token")
  suspend fun pollDeviceToken(
    @Field("client_id") clientId: String,
    @Field("client_secret") clientSecret: String,
    @Field("device_code") deviceCode: String,
    @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code"
  ): Response<DeviceTokenResponse>

  @FormUrlEncoded
  @POST("token")
  suspend fun refreshAccessToken(
    @Field("client_id") clientId: String,
    @Field("client_secret") clientSecret: String,
    @Field("refresh_token") refreshToken: String,
    @Field("grant_type") grantType: String = "refresh_token"
  ): RefreshTokenResponse

  companion object {
    private const val BASE_URL = "https://oauth2.googleapis.com/"

    fun create(): AuthApiService {
      val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()
        .create(AuthApiService::class.java)
    }
  }
}

@JsonClass(generateAdapter = true)
data class DeviceCodeResponse(
  @Json(name = "device_code") val deviceCode: String,
  @Json(name = "user_code") val userCode: String,
  // Google históricamente usa "verification_url"; el estándar RFC 8628 usa
  // "verification_uri". Se aceptan ambos por las dudas.
  @Json(name = "verification_url") val verificationUrl: String? = null,
  @Json(name = "verification_uri") val verificationUri: String? = null,
  @Json(name = "expires_in") val expiresIn: Int,
  @Json(name = "interval") val interval: Int = 5
) {
  val verificationLink: String
    get() = verificationUrl ?: verificationUri ?: "https://www.google.com/device"
}

@JsonClass(generateAdapter = true)
data class DeviceTokenResponse(
  @Json(name = "access_token") val accessToken: String? = null,
  @Json(name = "refresh_token") val refreshToken: String? = null,
  @Json(name = "expires_in") val expiresIn: Int? = null,
  @Json(name = "error") val error: String? = null
)

@JsonClass(generateAdapter = true)
data class RefreshTokenResponse(
  @Json(name = "access_token") val accessToken: String,
  @Json(name = "expires_in") val expiresIn: Int
)
