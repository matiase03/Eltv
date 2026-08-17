package com.example.ui.components

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.TvPrimaryBlue
import com.example.ui.theme.TvPrimaryCyan
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceVariant
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun GoogleOAuthLoginDialog(
  onDismiss: () -> Unit,
  onTokenExtracted: (token: String, email: String?, name: String?) -> Unit
) {
  val context = LocalContext.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var manualToken by remember { mutableStateOf("") }
  var manualEmail by remember { mutableStateOf("") }
  var manualName by remember { mutableStateOf("") }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = TvSurface,
      border = BorderStroke(2.dp, TvPrimaryCyan.copy(alpha = 0.5f)),
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .fillMaxHeight(0.92f)
        .padding(16.dp)
        .testTag("google_oauth_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(20.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = CircleShape,
              color = TvPrimaryCyan.copy(alpha = 0.15f),
              modifier = Modifier.size(36.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Security,
                  contentDescription = null,
                  tint = TvPrimaryCyan,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "Conectar Google Drive",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TvTextPrimary
              )
              Text(
                text = "Accede a tus películas y series de 'Compartido conmigo'",
                fontSize = 12.sp,
                color = TvTextSecondary
              )
            }
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("btn_close_google_oauth")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Cerrar",
              tint = TvTextSecondary
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Tabs
        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = TvSurfaceVariant,
          contentColor = TvPrimaryCyan,
          indicator = { tabPositions ->
            TabRowDefaults.SecondaryIndicator(
              modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
              color = TvPrimaryCyan
            )
          }
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = {
              Text(
                text = "📱 Autorizar con Celular / Navegador",
                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp,
                color = if (selectedTab == 0) TvPrimaryCyan else TvTextSecondary
              )
            }
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = {
              Text(
                text = "⚡ Pegar Token y Conectar",
                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp,
                color = if (selectedTab == 1) TvPrimaryCyan else TvTextSecondary
              )
            }
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedTab) {
          0 -> {
            // Tab 0: Phone / Browser Authorization
            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              Card(
                colors = CardDefaults.cardColors(containerColor = TvSurfaceVariant),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, TvPrimaryBlue.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(16.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Default.PhoneAndroid,
                      contentDescription = null,
                      tint = TvPrimaryCyan,
                      modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                      text = "¿Por qué Google bloquea las vistas web internas?",
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Bold,
                      color = TvTextPrimary
                    )
                  }

                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = "Google no permite ingresar contraseñas dentro de componentes web integrados (WebView) por normas de seguridad contra phishing. Para autenticarte de forma 100% segura:",
                    color = TvTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                  )

                  Spacer(modifier = Modifier.height(12.dp))
                  Text(
                    text = "Paso 1: Toca el botón de abajo para abrir el navegador oficial de Google.\n" +
                      "Paso 2: En la lista de permisos, selecciona 'Drive API v3' -> 'drive.readonly'.\n" +
                      "Paso 3: Inicia sesión con tu cuenta de Google y confirma en tu celular.\n" +
                      "Paso 4: Toca 'Exchange authorization code for tokens', copia el Access Token y pégalo en la pestaña siguiente.",
                    color = TvTextPrimary,
                    fontSize = 13.sp,
                    lineHeight = 21.sp
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                TvPrimaryButton(
                  text = "🌐 Abrir Google en Navegador",
                  icon = Icons.Default.OpenInBrowser,
                  onClick = {
                    try {
                      val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://developers.google.com/oauthplayground")
                      )
                      context.startActivity(intent)
                    } catch (e: Exception) {
                      e.printStackTrace()
                    }
                  },
                  modifier = Modifier.weight(1f),
                  testTag = "btn_open_google_browser"
                )

                TvSecondaryButton(
                  text = "⚡ Ir a Pegar Token",
                  icon = Icons.Default.Key,
                  onClick = { selectedTab = 1 },
                  modifier = Modifier.weight(1f)
                )
              }
            }
          }

          1 -> {
            // Tab 1: Paste token
            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = TvSurfaceVariant,
                border = BorderStroke(1.dp, TvPrimaryCyan.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = TvPrimaryCyan,
                    modifier = Modifier.size(20.dp)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = "Pega el token recién generado (comienza con ya29...).",
                    fontSize = 12.sp,
                    color = TvTextPrimary
                  )
                }
              }

              OutlinedTextField(
                value = manualName,
                onValueChange = { manualName = it },
                label = { Text("Nombre del perfil (ej. Mi Google Drive)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                  focusedTextColor = TvTextPrimary,
                  unfocusedTextColor = TvTextPrimary,
                  focusedBorderColor = TvPrimaryCyan,
                  unfocusedBorderColor = TvSurfaceVariant,
                  focusedLabelColor = TvPrimaryCyan,
                  unfocusedLabelColor = TvTextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
              )

              OutlinedTextField(
                value = manualEmail,
                onValueChange = { manualEmail = it },
                label = { Text("Correo Gmail") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                  focusedTextColor = TvTextPrimary,
                  unfocusedTextColor = TvTextPrimary,
                  focusedBorderColor = TvPrimaryCyan,
                  unfocusedBorderColor = TvSurfaceVariant,
                  focusedLabelColor = TvPrimaryCyan,
                  unfocusedLabelColor = TvTextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
              )

              OutlinedTextField(
                value = manualToken,
                onValueChange = { manualToken = it },
                label = { Text("Token OAuth (ya29...)") },
                trailingIcon = {
                  IconButton(onClick = {
                    try {
                      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                      if (clipboard.hasPrimaryClip()) {
                        val item = clipboard.primaryClip?.getItemAt(0)
                        val text = item?.text?.toString() ?: ""
                        if (text.isNotBlank()) {
                          manualToken = text.trim()
                        }
                      }
                    } catch (e: Exception) {
                      e.printStackTrace()
                    }
                  }) {
                    Icon(
                      imageVector = Icons.Default.ContentPaste,
                      contentDescription = "Pegar del portapapeles",
                      tint = TvPrimaryCyan
                    )
                  }
                },
                singleLine = false,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                  focusedTextColor = TvTextPrimary,
                  unfocusedTextColor = TvTextPrimary,
                  focusedBorderColor = TvPrimaryCyan,
                  unfocusedBorderColor = TvSurfaceVariant,
                  focusedLabelColor = TvPrimaryCyan,
                  unfocusedLabelColor = TvTextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
              )

              Spacer(modifier = Modifier.height(4.dp))

              TvPrimaryButton(
                text = "Guardar y Conectar Cuenta",
                icon = Icons.Default.CheckCircle,
                onClick = {
                  if (manualToken.isNotBlank()) {
                    onTokenExtracted(
                      manualToken.trim(),
                      manualEmail.ifBlank { "cuenta.google@gmail.com" }.trim(),
                      manualName.ifBlank { "Cuenta Google Drive" }.trim()
                    )
                    onDismiss()
                  }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_save_manual_token"
              )
            }
          }
        }
      }
    }
  }
}
