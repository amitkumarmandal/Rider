package com.rider.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import com.rider.app.ui.theme.HighwayGreen
import com.rider.app.ui.theme.MilestoneAsphalt
import com.rider.app.ui.theme.MilestoneYellow
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSlate
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.RiderTheme
import com.rider.app.ui.theme.RiderThemeTokens

/**
 * Indian highway milestone marker avatar: rounded-top road marker whose top cap color
 * communicates the rider's role (Admin/SuperAdmin = Milestone Yellow, Leader = Highway Green,
 * Member = Slate). Role is always written in text alongside the row as well.
 */
@Composable
fun MilestoneAvatar(
  name: String,
  role: UserRole,
  isSuperAdmin: Boolean = false,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val initials = remember(name) {
    name.trim()
      .split(Regex("\\s+"))
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifBlank { "R" }
  }
  val capColor = when {
    isSuperAdmin || role == UserRole.ADMIN -> MilestoneYellow
    role == UserRole.LEADER -> HighwayGreen
    else -> RiderSlate.s500
  }
  val shape = RoundedCornerShape(topStart = size * 0.5f, topEnd = size * 0.5f, bottomStart = 6.dp, bottomEnd = 6.dp)
  Surface(
    shape = shape,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.size(width = size, height = size),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(size * 0.28f)
          .background(capColor),
      )
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = initials,
          fontSize = (size.value * 0.32f).sp,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
fun RegistrationStatusBadge(
  status: RegistrationStatus,
  modifier: Modifier = Modifier,
) {
  val colors = RiderThemeTokens.colors
  val fg = when (status) {
    RegistrationStatus.APPROVED -> colors.successText
    RegistrationStatus.PENDING -> colors.warningText
    RegistrationStatus.REJECTED,
    RegistrationStatus.SUSPENDED -> colors.dangerText
  }
  val label = when (status) {
    RegistrationStatus.APPROVED -> "Approved"
    RegistrationStatus.PENDING -> "Pending"
    RegistrationStatus.REJECTED -> "Declined"
    RegistrationStatus.SUSPENDED -> "Suspended"
  }
  BadgeChip(
    label = label,
    containerColor = fg.copy(alpha = 0.14f),
    contentColor = fg,
    modifier = modifier,
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersonRow(
  user: RiderUser,
  roleLabel: String,
  subtitle: String,
  selected: Boolean = false,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  trailingContent: (@Composable RowScope.() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = RiderThemeTokens.colors
  val bgColor = if (selected) colors.primaryAction.copy(alpha = 0.14f) else Color.Transparent
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(RiderRadii.sm))
        .background(bgColor)
        .combinedClickable(
          onClick = onClick,
          onLongClick = onLongClick,
        )
        .padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.sm)
        .semantics(mergeDescendants = true) {},
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
    ) {
      if (selected) {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = "Selected",
          tint = colors.successText,
          modifier = Modifier.size(28.dp),
        )
      } else {
        MilestoneAvatar(
          name = user.name,
          role = user.role,
          isSuperAdmin = user.isSuperAdmin,
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
        ) {
          Text(
            text = user.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Text(
            text = roleLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (trailingContent != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
          content = trailingContent,
        )
      } else {
        Icon(
          imageVector = Icons.Default.ChevronRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))
  }
}

@Composable
fun RiderFormField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  placeholder: String? = null,
  errorText: String? = null,
  enabled: Boolean = true,
  isPassword: Boolean = false,
  keyboardType: KeyboardType = KeyboardType.Text,
  imeAction: ImeAction = ImeAction.Next,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  singleLine: Boolean = true,
) {
  var showPassword by remember { mutableStateOf(false) }
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    placeholder = placeholder?.let { { Text(it) } },
    enabled = enabled,
    isError = !errorText.isNullOrBlank(),
    supportingText = errorText?.takeIf { it.isNotBlank() }?.let { msg -> { Text(msg) } },
    singleLine = singleLine,
    visualTransformation = if (isPassword && !showPassword) PasswordVisualTransformation() else VisualTransformation.None,
    trailingIcon = if (isPassword) {
      {
        IconButton(onClick = { showPassword = !showPassword }) {
          Icon(
            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
            contentDescription = if (showPassword) "Hide password" else "Show password",
          )
        }
      }
    } else null,
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    keyboardActions = keyboardActions,
    shape = RoundedCornerShape(RiderRadii.sm),
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
fun RiderConfirmDestructiveDialog(
  title: String,
  body: String,
  confirmLabel: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = RiderThemeTokens.colors
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(RiderRadii.lg),
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(
          containerColor = colors.dangerText,
          contentColor = Color.White,
        ),
        shape = RoundedCornerShape(RiderRadii.pill),
      ) {
        Text(confirmLabel, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun PeopleComponentsPreviewBody() {
  val sampleAdmin = RiderUser(
    id = "u1",
    name = "Priya Das",
    email = "priya@rider.in",
    phone = "9830011223",
    role = UserRole.ADMIN,
    status = RegistrationStatus.APPROVED,
    homeCity = "Kolkata",
    defaultBikeModel = "Himalayan 450",
  )
  val samplePending = RiderUser(
    id = "u2",
    name = "Arjun Sen",
    email = "arjun@rider.in",
    phone = "9830044556",
    role = UserRole.MEMBER,
    status = RegistrationStatus.PENDING,
    homeCity = "Howrah",
  )
  val colors = RiderThemeTokens.colors
  Surface(color = colors.background) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = RiderSpacing.sm)) {
      PersonRow(
        user = sampleAdmin,
        roleLabel = "Admin",
        subtitle = "Kolkata, Himalayan 450",
        onClick = {},
      )
      PersonRow(
        user = samplePending,
        roleLabel = "Pending",
        subtitle = "Howrah",
        onClick = {},
        trailingContent = {
          RegistrationStatusBadge(RegistrationStatus.PENDING)
        },
      )
      Spacer(Modifier.height(RiderSpacing.xs))
      Row(
        modifier = Modifier.padding(horizontal = RiderSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
      ) {
        RegistrationStatusBadge(RegistrationStatus.APPROVED)
        RegistrationStatusBadge(RegistrationStatus.REJECTED)
        RegistrationStatusBadge(RegistrationStatus.SUSPENDED)
      }
      Spacer(Modifier.height(RiderSpacing.xs))
      Button(
        onClick = {},
        colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAction, contentColor = colors.onPrimaryAction),
        shape = RoundedCornerShape(RiderRadii.pill),
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md),
      ) {
        Text("Add member", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Preview(name = "People Components - Light", showBackground = true)
@Composable
private fun PeopleComponentsLightPreview() {
  RiderTheme(darkTheme = false) { PeopleComponentsPreviewBody() }
}

@Preview(name = "People Components - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun PeopleComponentsDarkPreview() {
  RiderTheme(darkTheme = true) { PeopleComponentsPreviewBody() }
}

@Preview(name = "People Components - 200% Font", fontScale = 2.0f, showBackground = true)
@Composable
private fun PeopleComponentsLargeFontPreview() {
  RiderTheme(darkTheme = false) { PeopleComponentsPreviewBody() }
}
