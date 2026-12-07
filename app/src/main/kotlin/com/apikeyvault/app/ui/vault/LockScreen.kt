package com.apikeyvault.app.ui.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.apikeyvault.app.R
import com.apikeyvault.app.ui.theme.LiquidGlassBackdrop
import com.apikeyvault.app.ui.theme.LiquidGlassCard
import com.apikeyvault.app.ui.theme.LocalVaultDarkTheme

@Composable
fun LockScreen(
  biometricAvailable: Boolean,
  biometricEnabled: Boolean,
  errorMessage: String?,
  onUnlockWithPin: (String) -> Unit,
  onClearError: () -> Unit,
  onRequestBiometric: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var pin by rememberSaveable { mutableStateOf("") }
  var showPin by rememberSaveable { mutableStateOf(false) }

  LiquidGlassBackdrop(modifier = modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .imePadding()
        .padding(horizontal = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      LiquidGlassCard(
        shape = RoundedCornerShape(32.dp),
        elevation = 14.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          val logoRes = if (LocalVaultDarkTheme.current) R.drawable.ic_vault_logo_dark else R.drawable.ic_vault_logo_light
          Image(
            painter = painterResource(id = logoRes),
            contentDescription = "API Vault",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(80.dp)
              .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
              )
              .clip(RoundedCornerShape(24.dp)),
          )

          Spacer(modifier = Modifier.height(20.dp))

          Text(
            text = "API Vault",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Enter your PIN or use biometrics to unlock.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(24.dp))

          OutlinedTextField(
            value = pin,
            onValueChange = {
              pin = it
              if (errorMessage != null) onClearError()
            },
            label = { Text("Master PIN") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            isError = errorMessage != null,
            supportingText = if (errorMessage != null) {
              { Text(errorMessage) }
            } else null,
            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showPin = !showPin }) {
                Icon(
                  imageVector = if (showPin) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                  contentDescription = if (showPin) "Hide PIN" else "Show PIN",
                )
              }
            },
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.NumberPassword,
              imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
              onDone = {
                if (pin.isNotEmpty()) onUnlockWithPin(pin)
              }
            ),
            modifier = Modifier.fillMaxWidth(),
          )

          Spacer(modifier = Modifier.height(16.dp))

          Button(
            onClick = { onUnlockWithPin(pin) },
            enabled = pin.length >= 4,
            shape = CircleShape,
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp),
          ) {
            Text("Unlock Vault", fontWeight = FontWeight.SemiBold)
          }

          if (biometricEnabled && biometricAvailable) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
              onClick = onRequestBiometric,
              shape = CircleShape,
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Fingerprint,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Unlock with Biometrics")
            }
          }
        }
      }
    }
  }
}
