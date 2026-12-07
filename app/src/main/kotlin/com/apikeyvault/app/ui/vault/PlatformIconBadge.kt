package com.apikeyvault.app.ui.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apikeyvault.app.ui.theme.LocalVaultDarkTheme
import com.apikeyvault.app.ui.theme.accentGradientColors
import kotlinx.coroutines.delay

@Composable
fun PlatformIconBadge(
  serviceName: String,
  apiKey: String,
  endpointUrl: String = "",
  size: Dp = 44.dp,
  cornerRadius: Dp = 14.dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val darkTheme = LocalVaultDarkTheme.current
  val domain = remember(serviceName, apiKey, endpointUrl) {
    PlatformIconResolver.resolveDomain(serviceName, apiKey, endpointUrl)
  }
  var iconBitmap by remember(domain) { mutableStateOf<ImageBitmap?>(null) }

  LaunchedEffect(domain) {
    iconBitmap = null
    if (domain != null) {
      delay(450)
      iconBitmap = PlatformIconCache.loadIcon(context, domain)
    }
  }

  val shape = RoundedCornerShape(cornerRadius)
  val loaded = iconBitmap

  if (loaded != null) {
    Box(
      modifier = modifier
        .size(size)
        .clip(shape)
        .background(if (darkTheme) Color.White.copy(alpha = 0.92f) else Color.White)
        .border(
          width = 1.dp,
          color = if (darkTheme) Color(0xFFD8B4FE).copy(alpha = 0.55f) else Color.White,
          shape = shape,
        )
        .padding(7.dp),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        bitmap = loaded,
        contentDescription = serviceName.ifBlank { domain ?: "Platform icon" },
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    }
  } else {
    val label = serviceName.trim().take(2).uppercase()
    Box(
      modifier = modifier
        .size(size)
        .clip(shape)
        .background(Brush.linearGradient(accentGradientColors(darkTheme)))
        .border(1.dp, Color.White.copy(alpha = 0.45f), shape),
      contentAlignment = Alignment.Center,
    ) {
      if (label.isNotEmpty()) {
        Text(
          text = label,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
      } else {
        Icon(
          imageVector = Icons.Outlined.Key,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(size * 0.48f),
        )
      }
    }
  }
}
