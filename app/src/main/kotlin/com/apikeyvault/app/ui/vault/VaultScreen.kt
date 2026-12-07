package com.apikeyvault.app.ui.vault

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.apikeyvault.app.R
import com.apikeyvault.app.crypto.maskApiKey
import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.KeyEnvironment
import com.apikeyvault.app.model.KeyValidationStatus
import com.apikeyvault.app.ui.theme.LiquidGlassCard
import com.apikeyvault.app.ui.theme.LiquidGlassMeshCanvas
import com.apikeyvault.app.ui.theme.LiquidGlassWell
import com.apikeyvault.app.ui.theme.LocalAppBackdrop
import com.apikeyvault.app.ui.theme.LocalVaultDarkTheme
import com.apikeyvault.app.ui.theme.accentGradientColors
import com.apikeyvault.app.ui.theme.backdrop.backdrops.layerBackdrop
import com.apikeyvault.app.ui.theme.backdrop.backdrops.rememberLayerBackdrop
import com.apikeyvault.app.ui.theme.liquidGlassSurface

@Composable
fun VaultHomeScreen(
  uiState: VaultUiState,
  snackbarHostState: SnackbarHostState,
  onSearchQueryChange: (String) -> Unit,
  onEnvironmentSelected: (KeyEnvironment?) -> Unit,
  onToggleReveal: (String) -> Unit,
  onCopyKey: (ApiKeyEntry) -> Unit,
  onTogglePin: (String) -> Unit,
  onCheckKey: (ApiKeyEntry) -> Unit = {},
  onCheckAllKeys: () -> Unit = {},
  onEditKey: (ApiKeyEntry) -> Unit = {},
  onDeleteKey: (ApiKeyEntry) -> Unit = {},
  onEntryClick: (ApiKeyEntry) -> Unit,
  onAddClick: () -> Unit,
  onCycleTheme: (currentlyDark: Boolean) -> Unit,
  onSettingsClick: () -> Unit,
  onLockClick: () -> Unit,
  onOpenUpdate: (String) -> Unit = {},
  onDismissUpdate: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val bgBackdrop = rememberLayerBackdrop()
  val scrollBackdrop = rememberLayerBackdrop()
  val darkTheme = LocalVaultDarkTheme.current
  val haptics = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val themeShakeDp = remember { Animatable(0f) }
  val themeButtonTilt = remember { Animatable(0f) }

  val triggerSubtleThemeSwitch: (Boolean) -> Unit = { currentlyDark ->
    if (!themeShakeDp.isRunning) {
      coroutineScope.launch {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        launch {
          themeButtonTilt.animateTo(-14f, tween(90))
          themeButtonTilt.animateTo(14f, tween(110))
          themeButtonTilt.animateTo(-8f, tween(100))
          themeButtonTilt.animateTo(5f, tween(100))
          themeButtonTilt.animateTo(0f, tween(100))
        }
        themeShakeDp.animateTo(-4.5f, tween(90))
        themeShakeDp.animateTo(4.5f, tween(110))
        themeShakeDp.animateTo(-3f, tween(100))
        onCycleTheme(currentlyDark)
        themeShakeDp.animateTo(2f, tween(100))
        themeShakeDp.animateTo(0f, tween(100))
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .graphicsLayer {
        translationX = themeShakeDp.value.dp.toPx()
      },
  ) {
    LiquidGlassMeshCanvas(
      darkTheme = darkTheme,
      modifier = Modifier
        .fillMaxSize()
        .layerBackdrop(bgBackdrop),
    )

    CompositionLocalProvider(LocalAppBackdrop provides scrollBackdrop) {
      Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
          if (uiState.isLoaded && uiState.entries.isNotEmpty()) {
            LiquidGlassFab(onClick = onAddClick)
          }
        },
      ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
          // Layer 1: Background mesh + scrolling cards / empty state captured into scrollBackdrop
          Box(
            modifier = Modifier
              .fillMaxSize()
              .layerBackdrop(scrollBackdrop),
          ) {
            LiquidGlassMeshCanvas(darkTheme = darkTheme)
            CompositionLocalProvider(LocalAppBackdrop provides bgBackdrop) {
              if (!uiState.isLoaded) {
                Box(
                  modifier = Modifier.fillMaxSize(),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator()
                }
              } else if (uiState.filteredEntries.isEmpty()) {
                EmptyVaultState(
                  hasAnyKeys = uiState.entries.isNotEmpty(),
                  onAddClick = onAddClick,
                  modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 180.dp)
                    .navigationBarsPadding(),
                )
              } else {
                val baseTopPadding = if (!uiState.settings.isLockConfigured) 268.dp else 196.dp
                val topListPadding = baseTopPadding +
                  (if (uiState.clipboardClearSecondsRemaining != null) 40.dp else 0.dp) +
                  (if (uiState.availableUpdate != null) 72.dp else 0.dp)
                LazyColumn(
                  modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                  contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topListPadding,
                    bottom = 112.dp,
                  ),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  items(uiState.filteredEntries, key = { it.id }) { entry ->
                    ApiKeyCard(
                      entry = entry,
                      isRevealed = entry.id in uiState.revealedIds,
                      isChecking = entry.id in uiState.checkingIds,
                      isCopied = entry.id == uiState.lastCopiedId,
                      onClick = { onEntryClick(entry) },
                      onToggleReveal = { onToggleReveal(entry.id) },
                      onCopy = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCopyKey(entry)
                      },
                      onTogglePin = { onTogglePin(entry.id) },
                      onCheck = { onCheckKey(entry) },
                      onEdit = { onEditKey(entry) },
                      onDelete = { onDeleteKey(entry) },
                    )
                  }
                }
              }
            }
          }

          // Layer 2: Edge-to-edge top glass navbar + search + chips (never covers body)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.TopCenter),
          ) {
            VaultGlassHeader(
              entryCount = uiState.entries.size,
              themeIconRotation = themeButtonTilt.value,
              onToggleTheme = triggerSubtleThemeSwitch,
              onSettingsClick = onSettingsClick,
            )

            if (uiState.isLoaded) {
              uiState.availableUpdate?.let { update ->
                LiquidGlassCard(
                  shape = RoundedCornerShape(22.dp),
                  tint = Color(0xFFEA580C),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    LiquidGlassWell(
                      shape = CircleShape,
                      modifier = Modifier.size(34.dp),
                    ) {
                      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Outlined.SystemUpdate,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Update ${update.versionName} available",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = "New GitHub release ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassPillButton(
                      text = "Update",
                      highlighted = true,
                      onClick = { onOpenUpdate(update.apkDownloadUrl ?: update.releaseUrl) },
                    )
                    IconButton(onClick = onDismissUpdate, modifier = Modifier.size(28.dp)) {
                      Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss update",
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }

              if (!uiState.settings.isLockConfigured) {
                LiquidGlassCard(
                  shape = RoundedCornerShape(22.dp),
                  tint = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    LiquidGlassWell(
                      shape = CircleShape,
                      modifier = Modifier.size(34.dp),
                    ) {
                      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Outlined.Shield,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                      text = "Add a PIN lock to protect your keys",
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.Medium,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassPillButton(
                      text = "Setup",
                      onClick = onSettingsClick,
                      highlighted = true,
                    )
                  }
                }
              }

              uiState.clipboardClearSecondsRemaining?.let { secs ->
                LiquidGlassCard(
                  shape = CircleShape,
                  tint = MaterialTheme.colorScheme.tertiaryContainer,
                  modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .align(Alignment.CenterHorizontally),
                ) {
                  Text(
                    text = "Clipboard clears in ${secs}s",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                  )
                }
              }

              GlassSearchCapsule(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 8.dp),
              )

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (uiState.entries.isNotEmpty()) {
                  CheckAllGlassPill(
                    isCheckingAll = uiState.isCheckingAll,
                    onClick = onCheckAllKeys,
                  )
                }
                LiquidGlassPillButton(
                  text = "All",
                  highlighted = uiState.selectedEnvironment == null,
                  onClick = { onEnvironmentSelected(null) },
                )
                KeyEnvironment.entries.forEach { env ->
                  LiquidGlassPillButton(
                    text = env.displayName,
                    highlighted = uiState.selectedEnvironment == env,
                    onClick = { onEnvironmentSelected(env) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun VaultGlassHeader(
  entryCount: Int,
  themeIconRotation: Float,
  onToggleTheme: (currentlyDark: Boolean) -> Unit,
  onSettingsClick: () -> Unit,
) {
  val darkTheme = LocalVaultDarkTheme.current
  val themeIcon = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode
  val logoRes = if (darkTheme) R.drawable.ic_vault_logo_dark else R.drawable.ic_vault_logo_light
  val navShape = RoundedCornerShape(
    topStart = 0.dp,
    topEnd = 0.dp,
    bottomStart = 26.dp,
    bottomEnd = 26.dp,
  )
  val navGradient = if (darkTheme) {
    Brush.verticalGradient(
      colorStops = arrayOf(
        0.0f to Color(0xFF3A1206).copy(alpha = 0.88f),
        0.55f to Color(0xFF9A3412).copy(alpha = 0.72f),
        1.0f to Color(0xFFEA580C).copy(alpha = 0.54f),
      ),
    )
  } else {
    Brush.verticalGradient(
      colorStops = arrayOf(
        0.0f to Color(0xFF7C2D12).copy(alpha = 0.92f),
        0.55f to Color(0xFFC2410C).copy(alpha = 0.82f),
        1.0f to Color(0xFFF97316).copy(alpha = 0.68f),
      ),
    )
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .liquidGlassSurface(
        shape = navShape,
        surfaceBrush = navGradient,
        blurRadiusDp = 12f,
        lensHeightDp = 14f,
        lensAmountDp = 14f,
        highlightAlpha = 0.55f,
      ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Image(
        painter = painterResource(id = logoRes),
        contentDescription = "API Vault Logo",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(40.dp)
          .shadow(
            elevation = 8.dp,
            shape = CircleShape,
            ambientColor = Color(0xFF431407).copy(alpha = 0.45f),
          )
          .clip(CircleShape),
      )

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "API Vault",
          style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.3).sp),
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Text(
          text = "$entryCount key${if (entryCount == 1) "" else "s"} saved",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFFFEDD5).copy(alpha = 0.90f),
        )
      }

      Box(
        modifier = Modifier
          .padding(end = 8.dp)
          .size(38.dp)
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.16f))
          .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape)
          .graphicsLayer { rotationZ = themeIconRotation }
          .clickable { onToggleTheme(darkTheme) },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = themeIcon,
          contentDescription = if (darkTheme) "Switch to Light Mode" else "Switch to Dark Mode",
          tint = Color.White,
          modifier = Modifier.size(19.dp),
        )
      }

      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.16f))
          .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape)
          .clickable(onClick = onSettingsClick),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Settings,
          contentDescription = "Security & Backup",
          tint = Color.White,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

@Composable
private fun GlassSearchCapsule(
  query: String,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  LiquidGlassCard(
    shape = CircleShape,
    modifier = modifier.height(50.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.Search,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          Text(
            text = "Search service, label, category...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
          ),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (query.isNotEmpty()) {
        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(28.dp)) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Clear search",
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CheckAllGlassPill(
  isCheckingAll: Boolean,
  onClick: () -> Unit,
) {
  val darkTheme = LocalVaultDarkTheme.current
  val accentColors = accentGradientColors(darkTheme)
  val tint = accentColors.first().copy(alpha = if (darkTheme) 0.52f else 0.72f)

  Box(
    modifier = Modifier
      .liquidGlassSurface(
        shape = CircleShape,
        surfaceTint = tint,
        lensHeightDp = 16f,
        lensAmountDp = 16f,
      )
      .clickable(enabled = !isCheckingAll, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 9.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (isCheckingAll) {
        CircularProgressIndicator(
          modifier = Modifier.size(14.dp),
          strokeWidth = 2.dp,
          color = Color.White,
        )
      } else {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.FactCheck,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(16.dp),
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = if (isCheckingAll) "Checking..." else "Check All",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
      )
    }
  }
}

@Composable
private fun LiquidGlassPillButton(
  text: String,
  highlighted: Boolean,
  onClick: () -> Unit,
) {
  val darkTheme = LocalVaultDarkTheme.current
  val accentColors = accentGradientColors(darkTheme)
  val surfaceTint = if (highlighted) {
    accentColors.first().copy(alpha = if (darkTheme) 0.72f else 0.84f)
  } else if (darkTheme) {
    Color(0xFF170E28).copy(alpha = 0.42f)
  } else {
    Color.White.copy(alpha = 0.48f)
  }

  Box(
    modifier = Modifier
      .liquidGlassSurface(
        shape = CircleShape,
        surfaceTint = surfaceTint,
        lensHeightDp = 16f,
        lensAmountDp = 16f,
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 9.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
      color = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun LiquidGlassFab(onClick: () -> Unit) {
  val darkTheme = LocalVaultDarkTheme.current
  val accentColors = accentGradientColors(darkTheme)

  Box(
    modifier = Modifier
      .liquidGlassSurface(
        shape = CircleShape,
        surfaceTint = accentColors.first().copy(alpha = if (darkTheme) 0.78f else 0.88f),
        lensHeightDp = 22f,
        lensAmountDp = 22f,
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 20.dp, vertical = 15.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Outlined.Add,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Add Key",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
      )
    }
  }
}

@Composable
private fun ApiKeyCard(
  entry: ApiKeyEntry,
  isRevealed: Boolean,
  isChecking: Boolean,
  isCopied: Boolean,
  onClick: () -> Unit,
  onToggleReveal: () -> Unit,
  onCopy: () -> Unit,
  onTogglePin: () -> Unit,
  onCheck: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  LiquidGlassCard(
    shape = RoundedCornerShape(26.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PlatformIconBadge(
          serviceName = entry.serviceName,
          apiKey = entry.apiKey,
          endpointUrl = entry.endpointOrBaseUrl,
          size = 44.dp,
          cornerRadius = 14.dp,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = entry.serviceName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            EnvironmentBadge(entry.environment)
            if (isChecking || entry.lastValidationStatus != KeyValidationStatus.UNTESTED) {
              ValidationStatusBadge(
                status = entry.lastValidationStatus,
                isChecking = isChecking,
              )
            }
          }
          val subtitle = listOfNotNull(
            entry.label.takeIf { it.isNotBlank() },
            entry.category,
          ).joinToString(" • ")
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (entry.isPinned) {
          IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
            Icon(
              imageVector = Icons.Outlined.PushPin,
              contentDescription = "Pinned",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      LiquidGlassWell(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isRevealed) entry.apiKey else maskApiKey(entry.apiKey),
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onToggleReveal, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = if (isRevealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
              contentDescription = if (isRevealed) "Hide key" else "Reveal key",
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(onClick = onCopy, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = if (isCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
              contentDescription = if (isCopied) "Copied" else "Copy key",
              tint = if (isCopied) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      if (entry.lastValidationMessage.isNotBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = entry.lastValidationMessage,
          style = MaterialTheme.typography.labelSmall,
          color = validationStatusColor(entry.lastValidationStatus),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CardActionPill(
          label = if (isChecking) "Checking" else "Check",
          icon = Icons.AutoMirrored.Outlined.FactCheck,
          isLoading = isChecking,
          tint = MaterialTheme.colorScheme.primary,
          onClick = onCheck,
          modifier = Modifier.weight(1f),
        )
        CardActionPill(
          label = "Edit",
          icon = Icons.Outlined.Edit,
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onEdit,
          modifier = Modifier.weight(1f),
        )
        CardActionPill(
          label = "Delete",
          icon = Icons.Outlined.Delete,
          tint = MaterialTheme.colorScheme.error,
          onClick = onDelete,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun CardActionPill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isLoading: Boolean = false,
) {
  Surface(
    shape = CircleShape,
    color = tint.copy(alpha = 0.08f),
    border = androidx.compose.foundation.BorderStroke(0.75.dp, tint.copy(alpha = 0.24f)),
    modifier = modifier
      .clip(CircleShape)
      .clickable(enabled = !isLoading, onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(14.dp),
          strokeWidth = 1.8.dp,
          color = tint,
        )
      } else {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = tint,
          modifier = Modifier.size(15.dp),
        )
      }
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = tint,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun ValidationStatusBadge(
  status: KeyValidationStatus,
  isChecking: Boolean = false,
) {
  val accentColor = if (isChecking) MaterialTheme.colorScheme.primary else validationStatusColor(status)
  val labelText = if (isChecking) "Checking" else status.label
  Surface(
    shape = CircleShape,
    color = accentColor.copy(alpha = 0.14f),
    border = androidx.compose.foundation.BorderStroke(0.75.dp, accentColor.copy(alpha = 0.34f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      if (isChecking) {
        CircularProgressIndicator(
          modifier = Modifier.size(10.dp),
          strokeWidth = 1.5.dp,
          color = accentColor,
        )
      } else {
        val icon = when (status) {
          KeyValidationStatus.WORKING -> Icons.Outlined.CheckCircle
          KeyValidationStatus.INVALID, KeyValidationStatus.ERROR -> Icons.Outlined.ErrorOutline
          KeyValidationStatus.RATE_LIMITED -> Icons.Outlined.HourglassTop
          KeyValidationStatus.UNSUPPORTED, KeyValidationStatus.UNTESTED -> Icons.AutoMirrored.Outlined.FactCheck
        }
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(11.dp),
        )
      }
      Text(
        text = labelText,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = accentColor,
      )
    }
  }
}

fun validationStatusColor(status: KeyValidationStatus): Color =
  when (status) {
    KeyValidationStatus.WORKING -> Color(0xFF16A34A)
    KeyValidationStatus.INVALID -> Color(0xFFEF4444)
    KeyValidationStatus.RATE_LIMITED -> Color(0xFFEA580C)
    KeyValidationStatus.ERROR -> Color(0xFFDC2626)
    KeyValidationStatus.UNSUPPORTED, KeyValidationStatus.UNTESTED -> Color(0xFF6B7280)
  }

@Composable
fun EnvironmentBadge(environment: KeyEnvironment) {
  val (containerColor, contentColor) = when (environment) {
    KeyEnvironment.PRODUCTION -> Color(0xFFFF3B30).copy(alpha = 0.16f) to Color(0xFFEF4444)
    KeyEnvironment.STAGING -> Color(0xFFA855F7).copy(alpha = 0.16f) to Color(0xFFA855F7)
    KeyEnvironment.DEVELOPMENT -> Color(0xFFEA580C).copy(alpha = 0.16f) to Color(0xFFEA580C)
    KeyEnvironment.PERSONAL -> Color(0xFF22C55E).copy(alpha = 0.16f) to Color(0xFF16A34A)
  }
  Surface(
    shape = CircleShape,
    color = containerColor,
    border = androidx.compose.foundation.BorderStroke(0.75.dp, contentColor.copy(alpha = 0.32f)),
  ) {
    Text(
      text = environment.shortBadge,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = contentColor,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun EmptyVaultState(
  hasAnyKeys: Boolean,
  onAddClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val darkTheme = LocalVaultDarkTheme.current
  val accentColors = accentGradientColors(darkTheme)

  Box(
    modifier = modifier.padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    LiquidGlassCard(
      shape = RoundedCornerShape(30.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        val emptyLogoRes = if (darkTheme) R.drawable.ic_vault_logo_dark else R.drawable.ic_vault_logo_light
        Image(
          painter = painterResource(id = emptyLogoRes),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(76.dp)
            .shadow(
              elevation = 12.dp,
              shape = RoundedCornerShape(22.dp),
              ambientColor = accentColors.first().copy(alpha = 0.4f),
            )
            .clip(RoundedCornerShape(22.dp)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = if (hasAnyKeys) "No matching keys" else "Your API Vault is empty",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = if (hasAnyKeys) "Try clearing your search or environment filter."
          else "Keep your API keys organized and protected in one private place.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        if (!hasAnyKeys) {
          Spacer(modifier = Modifier.height(22.dp))
          Box(
            modifier = Modifier
              .shadow(
                elevation = 10.dp,
                shape = CircleShape,
                ambientColor = accentColors.first().copy(alpha = 0.35f),
              )
              .clip(CircleShape)
              .background(Brush.linearGradient(accentColors))
              .clickable(onClick = onAddClick)
              .padding(horizontal = 22.dp, vertical = 12.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Add Your First Key",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
              )
            }
          }
        }
      }
    }
  }
}
