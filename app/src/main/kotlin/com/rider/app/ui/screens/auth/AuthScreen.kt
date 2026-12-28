package com.rider.app.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderUser
import com.rider.app.data.RiderRepository
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderTeal
import com.rider.app.ui.theme.RiderTealDark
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
  var statusBanner by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(Brush.linearGradient(listOf(RiderTealDark, RiderTeal, RiderAmber)))
        .padding(horizontal = 24.dp, vertical = 40.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.TwoWheeler, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
        Text("Rider", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
        Text("Group Tour Planner, Smart Holiday Finder, Live Convoy GPS & Shared Ledger", color = Color.White.copy(alpha = 0.9f))
      }
    }

    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      statusBanner?.let { msg ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
          Text(msg, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(selected = !isRegisterMode, onClick = { isRegisterMode = false }, label = { Text("Quick Sign-In") })
        FilterChip(selected = isRegisterMode, onClick = { isRegisterMode = true }, label = { Text("New Member Registration") })
      }

      if (!isRegisterMode) {
        Text("Select Account / Role Profile", style = MaterialTheme.typography.titleMedium)
        users.forEach { user: RiderUser ->
          OutlinedCard(
            onClick = {
              if (user.status != RegistrationStatus.APPROVED) {
                statusBanner = "${user.name} is ${user.status.name}. Approve this user from Admin Console first."
              } else {
                repository.switchUser(user.id)
                onSignedIn()
              }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(user.name, fontWeight = FontWeight.Bold)
                Text("${user.email} • ${user.homeCity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              AssistChip(
                onClick = {},
                label = { Text("${user.role.name} (${user.status.name})") },
              )
            }
          }
        }
      } else {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+91...)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = homeCity, onValueChange = { homeCity = it }, label = { Text("Home / Departure City") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = bikeModel, onValueChange = { bikeModel = it }, label = { Text("Motorcycle / Vehicle (optional)") }, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            if (name.isBlank() || email.isBlank()) {
              statusBanner = "Please enter your name and email."
            } else {
              scope.launch {
                repository.registerUser(name, email, phone, homeCity, bikeModel)
                statusBanner = "Registration submitted for $name! An Admin can approve your account in the Admin tab."
                isRegisterMode = false
              }
            }
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Submit Registration for Admin Approval")
        }
      }
    }
  }
}
