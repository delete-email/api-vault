package com.apikeyvault.app

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.res.Configuration

class ApiVaultApplication : Application() {

  override fun onCreate() {
    super.onCreate()
    syncLauncherIconWithSystemTheme(resources.configuration)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    syncLauncherIconWithSystemTheme(newConfig)
  }

  private fun syncLauncherIconWithSystemTheme(configuration: Configuration) {
    val isSystemDark =
      (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    val lightAlias = ComponentName(packageName, "$packageName.LauncherLightAlias")
    val darkAlias = ComponentName(packageName, "$packageName.LauncherDarkAlias")
    val pm = packageManager

    val targetAlias = if (isSystemDark) darkAlias else lightAlias
    val otherAlias = if (isSystemDark) lightAlias else darkAlias

    val targetState = pm.getComponentEnabledSetting(targetAlias)
    val otherState = pm.getComponentEnabledSetting(otherAlias)

    if (targetState != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
      pm.setComponentEnabledSetting(
        targetAlias,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
      )
    }
    if (otherState != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
      pm.setComponentEnabledSetting(
        otherAlias,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
      )
    }
  }
}
