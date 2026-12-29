package com.rider.app.ui.screens.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.R
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
  repository: RiderRepository,
  onSignedIn: () -> Unit,
) {
  val users by repository.users.collectAsState()
  val scope = rememberCoroutineScope()
  var isRegisterMode by remember { mutableStateOf(false) }
  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var homeCity by remember { mutableStateOf("Pune") }
  var bikeModel by remember { mutableStateOf("") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var infoMessage by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(Brush.linearGradient(listOf(PrimaryIndigo, SecondaryViolet)))
        .padding(horizontal = RiderSpacing.xl, vertical = 40.dp),
    ) {
      Column(
        modifier = Modifier.widthIn(max = 560.dp).align(Alignment.CenterStart),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
      ) {
        Image(
          painter = painterResource(id = R.drawable.rider_brand_logo),
          contentDescription = "Rider App Icon",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape),
        )
        Text("Rider", style = MaterialTheme.typography.displaySmall, color = Color.White)
        Text(
          "Group Tour Planner, Smart Holiday Finder, Live Convoy GPS & Shared Ledger",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.86f),
        )
      }
    }

    Column(
      modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(RiderSpacing.lg),
      verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
    ) {
      errorMessage?.let { RiderInlineError(it) }
      infoMessage?.let { msg ->
        RiderHairlineCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
          Text(msg, modifier = Modifier.padding(RiderSpacing.sm), style = MaterialTheme.typography.bodySmall)
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
        FilterChip(
          selected = !isRegisterMode,
          onClick = { isRegisterMode = false; errorMessage = null },
          label = { Text("Quick Sign-In") },
        )
        FilterChip(
          selected = isRegisterMode,
          onClick = { isRegisterMode = true; errorMessage = null; infoMessage = null },
          label = { Text("New Member Registration") },
        )
      }

      AnimatedContent(
        targetState = isRegisterMode,
        transitionSpec = {
          fadeIn(tween(RiderMotion.NormalMs, easing = RiderMotion.EaseOutExpo)) togetherWith
            fadeOut(tween(RiderMotion.FastMs, easing = RiderMotion.EaseOutExpo))
        },
        label = "authMode",
      ) { register ->
        if (!register) {
          Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            RiderSectionHeader(title = "Select Account / Role Profile")
            users.forEach { user: RiderUser ->
              RiderHairlineCard(
                onClick = {
                  if (user.status != RegistrationStatus.APPROVED) {
                    errorMessage = "${user.name} is ${user.status.name}. Approve this user from Admin Console first."
                  } else {
                    errorMessage = null
                    repository.switchUser(user.id)
                    onSignedIn()
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                val typeLabel = when {
                  user.isSuperAdmin -> "SUPER ADMIN"
                  user.role == UserRole.ADMIN || user.role == UserRole.LEADER -> "ADMIN"
                  else -> "MEMBER"
                }
                val typeDesc = when {
                  user.isSuperAdmin -> "Creates Rider Groups with assigned Admin"
                  user.role == UserRole.ADMIN || user.role == UserRole.LEADER -> "Adds members, creates polls & tours"
                  else -> "Votes, views calendar & tour details"
                }
                Row(
                  modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${user.email} • ${user.homeCity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(typeDesc, style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                  }
                  Spacer(Modifier.width(8.dp))
                  BadgeChip(
                    label = "$typeLabel • ${user.status.name}",
                    containerColor = if (user.status == RegistrationStatus.APPROVED) RiderEmerald.copy(0.14f) else RiderAmber.copy(0.16f),
                    contentColor = if (user.status == RegistrationStatus.APPROVED) RiderEmerald else RiderAmber,
                  )
                }
              }
            }
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            OutlinedTextField(value = name, onValueChange = { name = it; errorMessage = null }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it; errorMessage = null }, label = { Text("Email *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+91...)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = homeCity, onValueChange = { homeCity = it }, label = { Text("Home / Departure City") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bikeModel, onValueChange = { bikeModel = it }, label = { Text("Motorcycle / Vehicle (optional)") }, modifier = Modifier.fillMaxWidth())
            Button(
              onClick = {
                if (name.isBlank() || email.isBlank()) {
                  errorMessage = "Please enter both your full name and email address."
                } else {
                  errorMessage = null
                  scope.launch {
                    repository.registerUser(name, email, phone, homeCity, bikeModel)
                    infoMessage = "Registration submitted for $name! An Admin can approve your account in the Admin Console."
                    isRegisterMode = false
                  }
                }
              },
              shape = RoundedCornerShape(RiderRadii.pill),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Submit Registration for Admin Approval")
            }
          }
        }
      }
    }
  }
}
