package com.rider.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.model.AppSettingsConfig
import com.rider.app.core.model.AppThemeMode
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppSettingsScreen(
  repository: RiderRepository,
) {
  val settings by repository.appSettings.collectAsState()
  val scope = rememberCoroutineScope()

  var appTitle by remember(settings.appTitle) { mutableStateOf(settings.appTitle) }
  var appSubtitle by remember(settings.appSubtitle) { mutableStateOf(settings.appSubtitle) }
  var defaultHubCity by remember(settings.defaultHubCity) { mutableStateOf(settings.defaultHubCity) }
  var themeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
  var pollAlerts by remember(settings.enablePollNotifications) { mutableStateOf(settings.enablePollNotifications) }
  var chatAlerts by remember(settings.enableChatNotifications) { mutableStateOf(settings.enableChatNotifications) }
  var savedBanner by remember { mutableStateOf<String?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    item {
      RiderSectionHeader(
        title = "Application Settings",
        subtitle = "Customize app title, club branding, theme mode & notifications",
      )
    }

    savedBanner?.let { msg ->
      item {
        Surface(
          shape = RoundedCornerShape(RiderRadii.md),
          color = RiderEmerald.copy(alpha = 0.14f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(RiderSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Default.Check, null, tint = RiderEmerald, modifier = Modifier.size(18.dp))
            Text(msg, style = MaterialTheme.typography.bodySmall, color = RiderEmerald, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }

    // Card 1: Branding & Identity
    item {
      RiderHairlineCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Tune, null, tint = PrimaryIndigo, modifier = Modifier.size(18.dp))
            Text("Application Branding", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          }
          OutlinedTextField(
            value = appTitle,
            onValueChange = { appTitle = it; savedBanner = null },
            label = { Text("Application Title") },
            placeholder = { Text("e.g. Rider") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = appSubtitle,
            onValueChange = { appSubtitle = it; savedBanner = null },
            label = { Text("Club Subtitle / Tagline") },
            placeholder = { Text("e.g. Club Touring & Ride Companion") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = defaultHubCity,
            onValueChange = { defaultHubCity = it; savedBanner = null },
            label = { Text("Default Club Hub City") },
            placeholder = { Text("e.g. Kolkata") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    // Card 2: Appearance & Notifications
    item {
      RiderHairlineCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Palette, null, tint = PrimaryIndigo, modifier = Modifier.size(18.dp))
            Text("Theme & Preferences", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AppThemeMode.entries.forEach { mode ->
              val selected = themeMode == mode
              FilterChip(
                selected = selected,
                onClick = { themeMode = mode; savedBanner = null },
                leadingIcon = if (selected) {
                  { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                } else null,
                label = { Text(mode.label) },
              )
            }
          }
          RiderDivider()
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Poll & Voting Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text("Notify on new polls and voting deadlines", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = pollAlerts, onCheckedChange = { pollAlerts = it; savedBanner = null })
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Group Chat Notifications", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text("Alerts for @mentions and pinned announcements", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = chatAlerts, onCheckedChange = { chatAlerts = it; savedBanner = null })
          }
        }
      }
    }

    // Actions
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        OutlinedButton(
          onClick = {
            scope.launch {
              repository.resetAppSettings()
              savedBanner = "Settings reset to Rider defaults."
            }
          },
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Reset")
        }
        Button(
          onClick = {
            scope.launch {
              repository.updateAppSettings(
                AppSettingsConfig(
                  appTitle = appTitle,
                  appSubtitle = appSubtitle,
                  defaultHubCity = defaultHubCity,
                  themeMode = themeMode,
                  enablePollNotifications = pollAlerts,
                  enableChatNotifications = chatAlerts,
                )
              )
              savedBanner = "Saved! App title & preferences updated."
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.weight(1.4f),
        ) {
          Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Save Settings")
        }
      }
    }
  }
}
