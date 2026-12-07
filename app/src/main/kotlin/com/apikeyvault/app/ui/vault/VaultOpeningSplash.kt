package com.apikeyvault.app.ui.vault

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apikeyvault.app.R
import com.apikeyvault.app.ui.theme.LiquidGlassBackdrop
import com.apikeyvault.app.ui.theme.LocalVaultDarkTheme
import com.apikeyvault.app.ui.theme.accentGradientColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VaultOpeningSplash(
  onFinished: () -> Unit,
) {
  val darkTheme = LocalVaultDarkTheme.current
  val accentColors = accentGradientColors(darkTheme)
  val logoRes = if (darkTheme) R.drawable.ic_vault_logo_dark else R.drawable.ic_vault_logo_light

  val logoScale = remember { Animatable(0.62f) }
  val logoAlpha = remember { Animatable(0f) }
  val ringSweep = remember { Animatable(0f) }
  val pulseScale = remember { Animatable(0.75f) }
  val pulseAlpha = remember { Animatable(0.55f) }
  val textAlpha = remember { Animatable(0f) }
  val textOffsetY = remember { Animatable(20f) }

  LaunchedEffect(Unit) {
    launch {
      logoAlpha.animateTo(1f, tween(320))
    }
    launch {
      logoScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessLow,
        ),
      )
    }
    launch {
      ringSweep.animateTo(
        targetValue = 360f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
      )
    }
    launch {
      pulseScale.animateTo(1.55f, tween(880, easing = FastOutSlowInEasing))
    }
    launch {
      pulseAlpha.animateTo(0f, tween(880, easing = FastOutSlowInEasing))
    }
    delay(180)
    launch {
      textAlpha.animateTo(1f, tween(420))
    }
    launch {
      textOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
    }
    delay(920)
    onFinished()
  }

  LiquidGlassBackdrop(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier.size(164.dp),
        contentAlignment = Alignment.Center,
      ) {
        // Expanding liquid glass ripple + sweeping specular arc
        Canvas(modifier = Modifier.fillMaxSize()) {
          val radius = size.minDimension / 2f
          drawCircle(
            color = accentColors.first().copy(alpha = pulseAlpha.value * 0.45f),
            radius = radius * 0.68f * pulseScale.value,
            style = Stroke(width = 2.5.dp.toPx()),
          )
          drawArc(
            brush = Brush.sweepGradient(
              colors = listOf(
                Color.Transparent,
                accentColors.first().copy(alpha = 0.85f),
                accentColors.last().copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.85f),
              )
            ),
            startAngle = -90f,
            sweepAngle = ringSweep.value,
            useCenter = false,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
          )
        }

        Image(
          painter = painterResource(id = logoRes),
          contentDescription = "API Vault",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(104.dp)
            .scale(logoScale.value)
            .alpha(logoAlpha.value)
            .shadow(
              elevation = 20.dp,
              shape = RoundedCornerShape(30.dp),
              ambientColor = accentColors.first().copy(alpha = 0.50f),
              spotColor = accentColors.last().copy(alpha = 0.50f),
            )
            .clip(RoundedCornerShape(30.dp)),
        )
      }

      Spacer(modifier = Modifier.height(22.dp))

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .offset(y = textOffsetY.value.dp)
          .alpha(textAlpha.value),
      ) {
        Text(
          text = "API Vault",
          style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = (-0.5).sp),
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Private Key Manager",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
