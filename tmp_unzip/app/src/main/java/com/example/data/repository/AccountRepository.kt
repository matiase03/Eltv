package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.data.model.GoogleAccount
import com.example.data.network.AuthApiService
import com.example.data.network.DeviceCodeResponse
import com.example.data.network.DriveApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Resultado de cada intento de "polling" contra el endpoint de token
 * mientras esperamos que el usuario confirme el login desde su celular.
 */
sealed class DevicePollResult {
  data class Success(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Int
  ) : DevicePollResult()

  object Pending : DevicePollResult()
  object SlowDown : DevicePollResult()
  data class Error(val message: String) : DevicePollResult()
}

class AccountRepository(
  private val context: Context,
  private val apiService: DriveApiService = DriveApiService.create(),
  private val authApi: AuthApiService = AuthApiService.create()
) {
  private val prefs: SharedPreferences =
    context.getSharedPreferences("drive_tv_accounts", Context.MODE_PRIVATE)

  private val _accounts = MutableStateFlow<List<GoogleAccount>>(emptyList())
  val accounts: StateFlow<List<GoogleAccount>> = _accounts.asStateFlow()

  private val _currentAccount = MutableStateFlow<GoogleAccount?>(null)
  val currentAccount: StateFlow<GoogleAccount?> = _currentAccount.asStateFlow()

  init {
    loadAccounts()
  }

  private fun loadAccounts() {
    val accountsJson = prefs.getString("saved_accounts", "[]") ?: "[]"
    val activeId = prefs.getString("active_account_id", null)
    val list = mutableListOf<GoogleAccount>()

    try {
      val array = JSONArray(accountsJson)
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val id = obj.getString("id")
        val account = GoogleAccount(
          id = id,
          email = obj.getString("email"),
          displayName = obj.optString("displayName", "Usuario"),
          avatarUrl = obj.optString("avatarUrl", null).takeIf { it?.isNotBlank() == true },
          accessToken = obj.getString("accessToken"),
          refreshToken = obj.optString("refreshToken", null).takeIf { it?.isNotBlank() == true },
          expiresAt = obj.optLong("expiresAt", 0L),
          isCurrent = id == activeId
        )
        list.add(account)
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }

    if (list.isEmpty()) {
      // Create a default initial profile or demo setup for testing if desired
      val defaultDemo = GoogleAccount(
        id = "demo_account_1",
        email = "usuario.demo@gmail.com",
        displayName = "Mi Cuenta Google (TV)",
        avatarUrl = null,
        accessToken = "",
        refreshToken = null,
        expiresAt = System.currentTimeMillis() + 86400000L,
        isCurrent = true
      )
      list.add(defaultDemo)
    }

    _accounts.value = list
    val current = list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    _currentAccount.value = current
  }

  private fun saveAccounts(list: List<GoogleAccount>, activeId: String?) {
    try {
      val array = JSONArray()
      for (acc in list) {
        val obj = JSONObject().apply {
          put("id", acc.id)
          put("email", acc.email)
          put("displayName", acc.displayName)
          put("avatarUrl", acc.avatarUrl ?: "")
          put("accessToken", acc.accessToken)
          put("refreshToken", acc.refreshToken ?: "")
          put("expiresAt", acc.expiresAt)
        }
        array.put(obj)
      }
      prefs.edit()
        .putString("saved_accounts", array.toString())
        .putString("active_account_id", activeId)
        .apply()
    } catch (e: Exception) {
      e.printStackTrace()
    }
  }

  suspend fun switchAccount(accountId: String) {
    val list = _accounts.value.map {
      it.copy(isCurrent = it.id == accountId)
    }
    _accounts.value = list
    _currentAccount.value = list.firstOrNull { it.id == accountId }
    saveAccounts(list, accountId)
  }

  suspend fun addOrUpdateAccount(
    token: String,
    customEmail: String? = null,
    customName: String? = null,
    refreshToken: String? = null,
    expiresInSeconds: Int = 3600
  ): Result<GoogleAccount> = withContext(Dispatchers.IO) {
    try {
      var email = customEmail ?: "cuenta_${System.currentTimeMillis()}@gmail.com"
      var name = customName ?: "Usuario Google"
      var avatar: String? = null

      if (token.isNotBlank()) {
        try {
          val userInfo = apiService.getUserInfo("Bearer $token")
          if (!userInfo.email.isNullOrBlank()) {
            email = userInfo.email
          }
          if (!userInfo.name.isNullOrBlank()) {
            name = userInfo.name
          }
          avatar = userInfo.picture
        } catch (e: Exception) {
          // Fallback to provided info if userInfo call fails
        }
      }

      val existing = _accounts.value.firstOrNull { it.email.equals(email, ignoreCase = true) }
      val id = existing?.id ?: UUID.randomUUID().toString()

      val newAccount = GoogleAccount(
        id = id,
        email = email,
        displayName = name,
        avatarUrl = avatar,
        accessToken = token,
        refreshToken = refreshToken ?: existing?.refreshToken,
        expiresAt = System.currentTimeMillis() + (expiresInSeconds * 1000L),
        isCurrent = true
      )

      val updatedList = _accounts.value
        .filterNot { it.id == id }
        .map { it.copy(isCurrent = false) } + newAccount

      _accounts.value = updatedList
      _currentAccount.value = newAccount
      saveAccounts(updatedList, id)

      Result.success(newAccount)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun removeAccount(accountId: String) {
    val updatedList = _accounts.value.filterNot { it.id == accountId }
    val newActive = updatedList.firstOrNull()?.id
    val finalList = updatedList.map { it.copy(isCurrent = it.id == newActive) }
    _accounts.value = finalList
    _currentAccount.value = finalList.firstOrNull { it.id == newActive }
    saveAccounts(finalList, newActive)
  }

  // ---------------------------------------------------------------------
  // Device Flow (login "tipo TV": código + verificación desde el celular)
  // ---------------------------------------------------------------------

  suspend fun requestDeviceCode(): Result<DeviceCodeResponse> = withContext(Dispatchers.IO) {
    try {
      val clientId = BuildConfig.GOOGLE_CLIENT_ID
      if (clientId.isBlank() || clientId == "TU_GOOGLE_CLIENT_ID") {
        return@withContext Result.failure(
          IllegalStateException(
            "Falta configurar GOOGLE_CLIENT_ID (y GOOGLE_CLIENT_SECRET) en el archivo .env del proyecto."
          )
        )
      }
      val scope = "https://www.googleapis.com/auth/drive.readonly email profile"
      Result.success(authApi.requestDeviceCode(clientId, scope))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun pollDeviceToken(deviceCode: String): DevicePollResult = withContext(Dispatchers.IO) {
    try {
      val clientId = BuildConfig.GOOGLE_CLIENT_ID
      val clientSecret = BuildConfig.GOOGLE_CLIENT_SECRET
      val response = authApi.pollDeviceToken(clientId, clientSecret, deviceCode)

      if (response.isSuccessful) {
        val body = response.body()
        val token = body?.accessToken
        if (!token.isNullOrBlank()) {
          DevicePollResult.Success(token, body.refreshToken, body.expiresIn ?: 3600)
        } else {
          DevicePollResult.Error("Respuesta inválida del servidor de Google")
        }
      } else {
        val errBody = response.errorBody()?.string().orEmpty()
        when {
          errBody.contains("authorization_pending") -> DevicePollResult.Pending
          errBody.contains("slow_down") -> DevicePollResult.SlowDown
          errBody.contains("expired_token") -> DevicePollResult.Error("El código expiró. Generá uno nuevo.")
          errBody.contains("access_denied") -> DevicePollResult.Error("Cancelaste el acceso desde tu celular.")
          else -> DevicePollResult.Error("Error de Google (${response.code()}). Revisá el Client ID/Secret.")
        }
      }
    } catch (e: Exception) {
      DevicePollResult.Error(e.localizedMessage ?: "Error de red")
    }
  }

  // ---------------------------------------------------------------------
  // Refresh automático: se llama antes de cada request a Drive. Si el
  // access_token está vencido o por vencer y hay refresh_token guardado,
  // pide uno nuevo solo, sin que el usuario tenga que hacer nada.
  // ---------------------------------------------------------------------

  suspend fun getValidAccessToken(): String? = withContext(Dispatchers.IO) {
    val account = _currentAccount.value ?: return@withContext null
    val fiveMinutesMs = 5 * 60 * 1000L
    val needsRefresh = account.accessToken.isBlank() ||
      System.currentTimeMillis() >= (account.expiresAt - fiveMinutesMs)

    if (!needsRefresh) {
      return@withContext account.accessToken
    }

    val refreshToken = account.refreshToken
    if (refreshToken.isNullOrBlank()) {
      // No hay refresh_token (por ejemplo, cuentas cargadas con el método
      // manual de pegar token): no podemos renovar solos.
      return@withContext account.accessToken.ifBlank { null }
    }

    try {
      val clientId = BuildConfig.GOOGLE_CLIENT_ID
      val clientSecret = BuildConfig.GOOGLE_CLIENT_SECRET
      val result = authApi.refreshAccessToken(clientId, clientSecret, refreshToken)

      val updated = account.copy(
        accessToken = result.accessToken,
        expiresAt = System.currentTimeMillis() + (result.expiresIn * 1000L)
      )
      val updatedList = _accounts.value.map { if (it.id == updated.id) updated else it }
      _accounts.value = updatedList
      _currentAccount.value = updated
      saveAccounts(updatedList, updated.id)

      updated.accessToken
    } catch (e: Exception) {
      e.printStackTrace()
      account.accessToken.ifBlank { null }
    }
  }
}
