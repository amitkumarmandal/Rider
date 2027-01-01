package com.rider.app.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.MilestoneRouteStrip
import com.rider.app.ui.components.RiderHairlineCard

@Composable
private fun MilestoneThemePreviewSample() {
  val colors = RiderThemeTokens.colors
  Surface(color = colors.background) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
      verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
    ) {
      RiderHairlineCard(radius = RiderRadii.lg) {
        Column(
          modifier = Modifier.padding(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
        ) {
          Text("Kolkata to Darjeeling", style = MaterialTheme.typography.titleLarge)
          Text("12–15 Feb • 6 riders", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          MilestoneRouteStrip(
            origin = "Kolkata",
            viaStops = listOf("Siliguri", "Kurseong"),
            destination = "Darjeeling",
            onDarkSurface = false,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BadgeChip("Confirmed", colors.successText.copy(alpha = 0.14f), colors.successText)
            BadgeChip("Pending", colors.warningText.copy(alpha = 0.14f), colors.warningText)
            BadgeChip("Alert", colors.dangerText.copy(alpha = 0.14f), colors.dangerText)
          }
          Button(
            onClick = {},
            colors = ButtonDefaults.buttonColors(
              containerColor = colors.primaryAction,
              contentColor = colors.onPrimaryAction,
            ),
            shape = RoundedCornerShape(RiderRadii.pill),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Open Ride", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Preview(name = "Light Theme", showBackground = true)
@Composable
private fun PreviewMilestoneLight() {
  RiderTheme(darkTheme = false) { MilestoneThemePreviewSample() }
}

@Preview(name = "Dark Theme", showBackground = true)
@Composable
private fun PreviewMilestoneDark() {
  RiderTheme(darkTheme = true) { MilestoneThemePreviewSample() }
}

@Preview(name = "200% Font Scale", fontScale = 2.0f, showBackground = true)
@Composable
private fun PreviewMilestoneLargeFont() {
  RiderTheme(darkTheme = false) { MilestoneThemePreviewSample() }
}
