package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.network.DeviceCodeResponse
import com.example.data.repository.AccountRepository
import com.example.data.repository.DevicePollResult
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimaryCyan
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceVariant
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

/**
 * Login "tipo TV": muestra un código de 8 caracteres y un link corto.
 * El usuario entra a ese link desde su celular, ingresa el código, confirma
 * su cuenta de Google, y esta pantalla detecta la confirmación sola
 * (haciendo polling) sin que haya que copiar ni pegar ningún token.
 */
@Composable
fun DeviceCodeLoginDialog(
  accountRepository: AccountRepository,
  onDismiss: () -> Unit,
  onSuccess: (token: String, refreshToken: String?, expiresInSeconds: Int) -> Unit
) {
  var deviceCode by remember { mutableStateOf<DeviceCodeResponse?>(null) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var statusMessage by remember { mutableStateOf("Generando código...") }
  var finished by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    val result = accountRepository.requestDeviceCode()
    result.onSuccess { deviceCode = it }
    result.onFailure { errorMessage = it.localizedMessage ?: "No se pudo generar el código" }
  }

  LaunchedEffect(deviceCode) {
    val code = deviceCode ?: return@LaunchedEffect
    var intervalMs = code.interval.coerceAtLeast(3) * 1000L
    val deadline = System.currentTimeMillis() + code.expiresIn * 1000L

    while (System.currentTimeMillis() < deadline && !finished) {
      delay(intervalMs)
      when (val result = accountRepository.pollDeviceToken(code.deviceCode)) {
        is DevicePollResult.Success -> {
          finished = true
          statusMessage = "¡Cuenta conectada!"
          onSuccess(result.accessToken, result.refreshToken, result.expiresInSeconds)
          return@LaunchedEffect
        }
        is DevicePollResult.Pending -> statusMessage = "Esperando que confirmes desde tu celular..."
        is DevicePollResult.SlowDown -> intervalMs += 2000L
        is DevicePollResult.Error -> {
          errorMessage = result.message
          return@LaunchedEffect
        }
      }
    }
    if (!finished && errorMessage == null) {
      errorMessage = "El código expiró. Cerrá esta ventana e intentá de nuevo."
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = TvSurface,
      border = BorderStroke(2.dp, TvPrimaryCyan.copy(alpha = 0.5f)),
      modifier = Modifier
        .fillMaxWidth(0.8f)
        .padding(16.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Conectar con Google",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TvTextPrimary
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = TvTextSecondary)
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        when {
          errorMessage != null -> {
            Icon(
              imageVector = Icons.Default.ErrorOutline,
              contentDescription = null,
              tint = TvError,
              modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = errorMessage.orEmpty(),
              color = TvTextPrimary,
              fontSize = 14.sp,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
          }

          deviceCode == null -> {
            CircularProgressIndicator(color = TvPrimaryCyan)
            Spacer(modifier = Modifier.height(12.dp))
            Text("Generando código...", color = TvTextSecondary)
          }

          else -> {
            Text(
              text = "1. Desde tu celular o computadora, entrá a:",
              color = TvTextSecondary,
              fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = deviceCode!!.verificationLink,
              color = TvPrimaryCyan,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
              text = "2. Ingresá este código:",
              color = TvTextSecondary,
              fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = TvSurfaceVariant,
              border = BorderStroke(2.dp, TvPrimaryCyan)
            ) {
              Text(
                text = deviceCode!!.userCode,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = TvPrimaryCyan,
                letterSpacing = 4.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
              )
            }

            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator(color = TvPrimaryCyan, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(statusMessage, color = TvTextSecondary, fontSize = 13.sp)
          }
        }
      }
    }
  }
}
