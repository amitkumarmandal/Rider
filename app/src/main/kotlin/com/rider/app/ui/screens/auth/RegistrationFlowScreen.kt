package com.rider.app.ui.screens.auth

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.nio.ByteBuffer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rider.app.core.model.RiderUser
import com.rider.app.data.RiderRepository
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.viewmodel.RegistrationRoleOption
import com.rider.app.ui.viewmodel.RegistrationViewModel
import com.rider.app.ui.viewmodel.RiderViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private object RegGlassTokens {
  val BgTop = ChampagneGlassTokens.BgTop
  val BgBottom = ChampagneGlassTokens.BgBottom
  val TextPrimary = ChampagneGlassTokens.HeadingDark
  val TextSecondary = ChampagneGlassTokens.MutedSlate
  val MutedSlate = ChampagneGlassTokens.MutedSlate
  val GoldBright = ChampagneGlassTokens.GoldBright
  val GoldMid = ChampagneGlassTokens.GoldAccent
  val GoldDeep = ChampagneGlassTokens.BronzeGold

  val CardFill = Color.White.copy(alpha = 0.84f)
  val FieldFill = Color.White.copy(alpha = 0.90f)
  val FieldBorderIdle = ChampagneGlassTokens.GoldBorder
  val FieldBorderFocus = ChampagneGlassTokens.GoldAccent
  val FocusRing = Color(0xFFF59E0B).copy(alpha = 0.22f)

  val ActiveLime = Color(0xFFBEF264)
  val ActiveEmerald = Color(0xFF86EFAC)
  val ActiveBorder = Color(0xFF22C55E)
  val CtaStops = listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706))
  val CtaText = Color(0xFF1C1917)

  val ErrorBg = Color(0xFFFEE2E2)
  val ErrorBorder = Color(0xFFEF4444)
  val ErrorText = Color(0xFF991B1B)

  val CardRadius = 20.dp
  val FieldRadius = 11.dp
  val FieldHeight = 40.dp
  val ButtonHeight = 44.dp
  val PreviewSize = 62.dp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationFlowScreen(
  repository: RiderRepository,
  editingUser: RiderUser? = null,
  defaultGroupId: String? = null,
  onBack: () -> Unit,
  onDeleteMember: (() -> Unit)? = null,
  onDone: () -> Unit,
) {
  val vm: RegistrationViewModel = viewModel(factory = RiderViewModelFactory(repository))
  val state by vm.state.collectAsState()
  val currentUser by vm.currentUser.collectAsState()
  val canAssignSuperAdmin = currentUser?.isSuperAdmin == true

  var showPassword by remember { mutableStateOf(false) }
  var showRoleSheet by remember { mutableStateOf(false) }

  // Live Photo Preview state (debounce + async URL fetch)
  var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
  var previewLoading by remember { mutableStateOf(false) }
  var previewFailed by remember { mutableStateOf(false) }
  var previewRetryNonce by remember { mutableStateOf(0) }

  LaunchedEffect(editingUser?.id, defaultGroupId) {
    vm.initForMode(editingUser, defaultGroupId)
  }

  LaunchedEffect(state.imageUrl, previewRetryNonce) {
    val rawUrl = state.imageUrl.trim()
    if (!vm.isValidHttpUrl(rawUrl)) {
      previewBitmap = null
      previewLoading = false
      previewFailed = false
      return@LaunchedEffect
    }
    previewLoading = true
    previewFailed = false
    delay(350L)
    val loaded = withContext(Dispatchers.IO) {
      fetchBitmapFromUrl(rawUrl)
    }
    previewBitmap = loaded
    previewFailed = loaded == null
    previewLoading = false
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .wrapContentHeight()
      .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
      .background(Brush.verticalGradient(listOf(RegGlassTokens.BgTop, RegGlassTokens.BgBottom))),
  ) {
    // Background glossy translucent ribbons & specular highlights
    Canvas(modifier = Modifier.matchParentSize()) {
      val w = size.width
      val h = size.height

      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(RegGlassTokens.GoldMid.copy(alpha = 0.14f), Color.Transparent),
          center = Offset(w * 0.5f, h * 0.19f),
          radius = w * 0.45f,
        ),
        center = Offset(w * 0.5f, h * 0.19f),
        radius = w * 0.45f,
      )

      val ribbon1 = Path().apply {
        moveTo(-w * 0.08f, h * 0.24f)
        cubicTo(w * 0.26f, h * 0.10f, w * 0.68f, h * 0.34f, w * 1.08f, h * 0.12f)
      }
      drawPath(
        path = ribbon1,
        brush = Brush.horizontalGradient(
          colors = listOf(
            Color.White.copy(alpha = 0.85f),
            Color(0xFFCBD5E1).copy(alpha = 0.45f),
            RegGlassTokens.GoldMid.copy(alpha = 0.28f),
          ),
        ),
        style = Stroke(width = 26.dp.toPx(), cap = StrokeCap.Round),
      )

      val ribbon2 = Path().apply {
        moveTo(-w * 0.05f, h * 0.78f)
        cubicTo(w * 0.25f, h * 0.62f, w * 0.75f, h * 0.88f, w * 1.08f, h * 0.44f)
      }
      drawPath(
        path = ribbon2,
        brush = Brush.horizontalGradient(
          colors = listOf(
            RegGlassTokens.GoldMid.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.75f),
            Color(0xFFCBD5E1).copy(alpha = 0.35f),
          ),
        ),
        style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .wrapContentHeight()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Header with frosted-glass circular back button + "Member Registration"
      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterStart)
            .size(36.dp)
            .shadow(5.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.12f))
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.90f))
            .border(1.dp, Color.White, CircleShape)
            .clickable(role = Role.Button, onClick = onBack),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = RegGlassTokens.TextPrimary,
            modifier = Modifier.size(18.dp),
          )
        }

        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = RegGlassTokens.TextPrimary)) {
              append("Member ")
            }
            withStyle(SpanStyle(color = RegGlassTokens.GoldDeep)) {
              append("Registration")
            }
          },
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )

        if (editingUser != null && onDeleteMember != null) {
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .size(36.dp)
              .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.10f))
              .clip(CircleShape)
              .background(ChampagneGlassTokens.DangerBg)
              .border(1.dp, ChampagneGlassTokens.DangerBorder, CircleShape)
              .clickable(role = Role.Button, onClick = onDeleteMember),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Default.Delete,
              contentDescription = "Delete member",
              tint = ChampagneGlassTokens.DangerText,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(8.dp))

      // Live Circular Photo Preview (tap to retry if URL load failed)
      Box(
        modifier = Modifier
          .size(RegGlassTokens.PreviewSize)
          .shadow(
            elevation = 14.dp,
            shape = CircleShape,
            ambientColor = RegGlassTokens.GoldMid.copy(alpha = 0.35f),
            spotColor = RegGlassTokens.GoldBright.copy(alpha = 0.45f),
          )
          .clip(CircleShape)
          .background(
            Brush.radialGradient(
              colors = listOf(Color.White, Color(0xFFE2E8F0)),
              center = Offset(30f, 30f),
            ),
          )
          .border(
            width = 2.dp,
            brush = Brush.linearGradient(
              colors = listOf(RegGlassTokens.GoldBright, RegGlassTokens.GoldMid, RegGlassTokens.GoldDeep),
            ),
            shape = CircleShape,
          )
          .clickable(enabled = previewFailed && !previewLoading) { previewRetryNonce++ },
        contentAlignment = Alignment.Center,
      ) {
        val bmp = previewBitmap
        when {
          previewLoading -> {
            CircularProgressIndicator(
              color = RegGlassTokens.GoldMid,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(24.dp),
            )
          }
          bmp != null -> {
            Image(
              bitmap = bmp,
              contentDescription = "Member Photo Preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
          }
          else -> {
            Icon(
              imageVector = Icons.Default.AddLink,
              contentDescription = "Photo URL Placeholder",
              tint = RegGlassTokens.TextSecondary,
              modifier = Modifier.size(30.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(4.dp))
      Text(
        text = when {
          previewLoading -> "Loading photo preview..."
          previewFailed -> "Could not load photo (tap circle to retry)"
          else -> "Image will display if valid URL provided"
        },
        color = if (previewFailed) RegGlassTokens.ErrorText else RegGlassTokens.MutedSlate,
        fontSize = 11.sp,
        fontStyle = FontStyle.Italic,
      )

      Spacer(Modifier.height(8.dp))

      // Floating Glassmorphism Form Card
      Box(
        modifier = Modifier
          .widthIn(max = 460.dp)
          .fillMaxWidth()
          .shadow(
            elevation = 16.dp,
            shape = RoundedCornerShape(RegGlassTokens.CardRadius),
            ambientColor = Color(0xFF475569).copy(alpha = 0.14f),
            spotColor = RegGlassTokens.GoldMid.copy(alpha = 0.18f),
          )
          .clip(RoundedCornerShape(RegGlassTokens.CardRadius))
          .background(RegGlassTokens.CardFill)
          .border(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.White,
                Color.White.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.90f),
              ),
            ),
            shape = RoundedCornerShape(RegGlassTokens.CardRadius),
          )
          .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          AnimatedVisibility(
            visible = state.submitError != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
          ) {
            state.submitError?.let { err ->
              RegErrorBanner(err)
            }
          }

          // 1. Image URL
          RegGlassInputField(
            value = state.imageUrl,
            onValueChange = { next -> vm.update { it.copy(imageUrl = next, imageUrlError = null, submitError = null) } },
            placeholder = "Image URL",
            leadingIcon = Icons.Default.Link,
            errorText = state.imageUrlError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
          )

          // 2. Full Name
          RegGlassInputField(
            value = state.name,
            onValueChange = { next -> vm.update { it.copy(name = next, nameError = null, submitError = null) } },
            placeholder = "Full Name *",
            leadingIcon = Icons.Default.Person,
            errorText = state.nameError,
            keyboardOptions = KeyboardOptions(
              capitalization = KeyboardCapitalization.Words,
              imeAction = ImeAction.Next,
            ),
          )

          // 3. Phone Number
          RegGlassInputField(
            value = state.phone,
            onValueChange = { next -> vm.update { it.copy(phone = next, phoneError = null, submitError = null) } },
            placeholder = "Phone Number *",
            leadingIcon = Icons.Default.Phone,
            errorText = state.phoneError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
          )

          // 4. Bike Registration No.
          RegGlassInputField(
            value = state.bikeReg,
            onValueChange = { next -> vm.update { it.copy(bikeReg = next.uppercase(), submitError = null) } },
            placeholder = "Bike Registration No.",
            leadingIcon = Icons.Default.TwoWheeler,
            keyboardOptions = KeyboardOptions(
              capitalization = KeyboardCapitalization.Characters,
              imeAction = ImeAction.Next,
            ),
          )

          // 5. Role Selector (Direct Member / Admin pills + Super Admin if permitted)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Badge, contentDescription = null, tint = RegGlassTokens.MutedSlate, modifier = Modifier.size(20.dp))
              Text(
                text = "Role",
                color = RegGlassTokens.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
              )
            }
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(RegGlassTokens.FieldFill)
                .border(1.dp, RegGlassTokens.FieldBorderIdle, RoundedCornerShape(12.dp))
                .padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              val roleChoices = buildList {
                add(RegistrationRoleOption.MEMBER)
                add(RegistrationRoleOption.ADMIN)
                if (canAssignSuperAdmin) add(RegistrationRoleOption.SUPER_ADMIN)
              }
              roleChoices.forEach { option ->
                val isSelected = state.roleOption == option
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                      if (isSelected) {
                        Brush.horizontalGradient(listOf(RegGlassTokens.GoldBright, RegGlassTokens.GoldMid))
                      } else {
                        SolidColor(Color.Transparent)
                      },
                    )
                    .border(
                      width = 1.dp,
                      color = if (isSelected) RegGlassTokens.GoldDeep.copy(alpha = 0.65f) else Color.Transparent,
                      shape = RoundedCornerShape(9.dp),
                    )
                    .clickable(role = Role.Button) { vm.update { it.copy(roleOption = option) } }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = option.label,
                    color = if (isSelected) RegGlassTokens.TextPrimary else RegGlassTokens.MutedSlate,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }

          // 6. Login Username
          RegGlassInputField(
            value = state.username,
            onValueChange = { next ->
              val noSpaces = next.filterNot { it.isWhitespace() }
              vm.update { it.copy(username = noSpaces, usernameError = null, submitError = null) }
            },
            placeholder = "Login Username *",
            leadingIcon = Icons.Default.AlternateEmail,
            errorText = state.usernameError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
          )

          // 7. Password
          RegGlassInputField(
            value = state.password,
            onValueChange = { next -> vm.update { it.copy(password = next, passwordError = null, submitError = null) } },
            placeholder = "Password *",
            leadingIcon = Icons.Default.Lock,
            errorText = state.passwordError,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (showPassword) "Hide password" else "Show password",
                  tint = RegGlassTokens.MutedSlate,
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.submit(editingUser) { onDone() } }),
          )

          // 8. Member Status Row (Active / Inactive segmented pill toggle)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Member Status",
              color = RegGlassTokens.TextPrimary,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Medium,
            )
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(RegGlassTokens.FieldFill)
                .border(1.dp, RegGlassTokens.FieldBorderIdle, RoundedCornerShape(12.dp))
                .padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              StatusSegmentButton(
                label = "Active",
                selected = state.isActive,
                isActiveStyle = true,
                onClick = { vm.update { it.copy(isActive = true) } },
              )
              StatusSegmentButton(
                label = "Inactive",
                selected = !state.isActive,
                isActiveStyle = false,
                onClick = { vm.update { it.copy(isActive = false) } },
              )
            }
          }

          Spacer(Modifier.height(4.dp))

          // 9. Register / Update Member CTA
          RegisterMemberGoldButton(
            label = if (editingUser != null) "Update Member" else "Register Member",
            enabled = !state.isSubmitting,
            isLoading = state.isSubmitting,
            onClick = { vm.submit(editingUser) { onDone() } },
          )
        }
      }

      Spacer(Modifier.height(6.dp))
    }
  }

  // Role Selector Bottom Sheet
  if (showRoleSheet) {
    ModalBottomSheet(
      onDismissRequest = { showRoleSheet = false },
      containerColor = Color.White,
      contentColor = RegGlassTokens.TextPrimary,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Select Member Role", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = RegGlassTokens.TextPrimary)
        val options = RegistrationRoleOption.entries.filter {
          it != RegistrationRoleOption.SUPER_ADMIN || canAssignSuperAdmin
        }
        options.forEach { option ->
          val isSelected = state.roleOption == option
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (isSelected) RegGlassTokens.GoldBright.copy(alpha = 0.35f) else Color(0xFFF8FAFC))
              .border(
                width = 1.dp,
                color = if (isSelected) RegGlassTokens.GoldDeep else RegGlassTokens.FieldBorderIdle,
                shape = RoundedCornerShape(14.dp),
              )
              .clickable {
                vm.update { it.copy(roleOption = option) }
                showRoleSheet = false
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(option.label, color = RegGlassTokens.TextPrimary, fontSize = 15.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
            if (isSelected) {
              Icon(Icons.Default.Check, contentDescription = null, tint = RegGlassTokens.GoldDeep, modifier = Modifier.size(18.dp))
            }
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun RegGlassInputField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
  errorText: String? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val borderColor by animateColorAsState(
    targetValue = when {
      !errorText.isNullOrBlank() -> RegGlassTokens.ErrorBorder
      isFocused -> RegGlassTokens.FieldBorderFocus
      else -> RegGlassTokens.FieldBorderIdle
    },
    animationSpec = tween(180),
    label = "regFieldBorder",
  )
  val ringColor by animateColorAsState(
    targetValue = if (isFocused) RegGlassTokens.FocusRing else Color.Transparent,
    animationSpec = tween(180),
    label = "regFieldRing",
  )

  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .border(2.5.dp, ringColor, RoundedCornerShape(16.dp))
        .padding(1.5.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(RegGlassTokens.FieldHeight)
          .clip(RoundedCornerShape(RegGlassTokens.FieldRadius))
          .background(RegGlassTokens.FieldFill)
          .border(1.dp, borderColor, RoundedCornerShape(RegGlassTokens.FieldRadius))
          .padding(start = 14.dp, end = if (trailingIcon != null) 4.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(leadingIcon, contentDescription = null, tint = RegGlassTokens.MutedSlate, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
          if (value.isEmpty()) {
            Text(placeholder, color = RegGlassTokens.MutedSlate, fontSize = 14.sp)
          }
          BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = RegGlassTokens.TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(RegGlassTokens.GoldDeep),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (trailingIcon != null) trailingIcon()
      }
    }
    if (!errorText.isNullOrBlank()) {
      Text(text = errorText, color = RegGlassTokens.ErrorText, fontSize = 11.5.sp, modifier = Modifier.padding(start = 6.dp))
    }
  }
}

@Composable
private fun StatusSegmentButton(
  label: String,
  selected: Boolean,
  isActiveStyle: Boolean,
  onClick: () -> Unit,
) {
  val bg = when {
    selected && isActiveStyle -> Brush.horizontalGradient(
      listOf(RegGlassTokens.ActiveLime.copy(alpha = 0.72f), RegGlassTokens.ActiveEmerald.copy(alpha = 0.65f)),
    )
    selected -> SolidColor(Color(0xFFE2E8F0))
    else -> SolidColor(Color.Transparent)
  }
  val border = if (selected && isActiveStyle) RegGlassTokens.ActiveBorder.copy(alpha = 0.7f) else Color.Transparent

  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(9.dp))
      .background(bg)
      .border(1.dp, border, RoundedCornerShape(9.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 7.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) RegGlassTokens.TextPrimary else RegGlassTokens.MutedSlate,
      fontSize = 12.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
    )
  }
}

@Composable
private fun RegisterMemberGoldButton(
  label: String,
  enabled: Boolean,
  isLoading: Boolean,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(if (isPressed && enabled) 0.98f else 1f, tween(120), label = "regBtnScale")

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(RegGlassTokens.ButtonHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .shadow(
        elevation = 16.dp,
        shape = CircleShape,
        ambientColor = RegGlassTokens.GoldDeep.copy(alpha = 0.5f),
        spotColor = RegGlassTokens.GoldMid.copy(alpha = 0.65f),
      )
      .clip(CircleShape)
      .background(Brush.verticalGradient(RegGlassTokens.CtaStops))
      .border(
        width = 1.dp,
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.Transparent)),
        shape = CircleShape,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(horizontal = 16.dp, vertical = 3.dp)
        .fillMaxWidth()
        .height(14.dp)
        .clip(CircleShape)
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent))),
    )
    if (isLoading) {
      CircularProgressIndicator(color = RegGlassTokens.CtaText, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
    } else {
      Text(label, color = RegGlassTokens.CtaText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun RegErrorBanner(message: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(RegGlassTokens.ErrorBg)
      .border(1.dp, RegGlassTokens.ErrorBorder, RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = RegGlassTokens.ErrorText, modifier = Modifier.size(18.dp))
    Text(message, color = RegGlassTokens.ErrorText, fontSize = 12.5.sp)
  }
}

private fun normalizeGoogleImageUrl(rawUrl: String): List<String> {
  val trimmed = rawUrl.trim()
  val driveFileMatch = Regex("https?://drive\\.google\\.com/file/d/([A-Za-z0-9_-]+)").find(trimmed)
  if (driveFileMatch != null) {
    val id = driveFileMatch.groupValues[1]
    return listOf(
      "https://lh3.googleusercontent.com/d/$id=s512",
      "https://drive.google.com/thumbnail?id=$id&sz=w512",
      "https://drive.google.com/uc?export=view&id=$id",
    )
  }
  val driveOpenMatch = Regex("https?://drive\\.google\\.com/(?:open|uc)\\?(?:[^#]*&)?id=([A-Za-z0-9_-]+)").find(trimmed)
  if (driveOpenMatch != null) {
    val id = driveOpenMatch.groupValues[1]
    return listOf(
      "https://lh3.googleusercontent.com/d/$id=s512",
      "https://drive.google.com/thumbnail?id=$id&sz=w512",
      "https://drive.google.com/uc?export=view&id=$id",
    )
  }
  return listOf(trimmed)
}

private fun decodeHtmlEntitiesAndEscapes(value: String): String =
  value
    .replace("\\u003d", "=", ignoreCase = true)
    .replace("\\u0026", "&", ignoreCase = true)
    .replace("\\u002f", "/", ignoreCase = true)
    .replace("\\/", "/")
    .replace("&amp;", "&")
    .trim()

private fun extractImageOrRedirectFromHtml(html: String, baseUrl: String): String? {
  val ogMetaQuoted = Regex(
    """<meta[^>]+(?:property|name)\s*=\s*["']?(?:og:image|og:image:secure_url|twitter:image|twitter:image:src)["']?[^>]+content\s*=\s*["']([^"'>\s]+)["']""",
    RegexOption.IGNORE_CASE,
  ).find(html)?.groupValues?.getOrNull(1)
  val ogMetaReverse = Regex(
    """<meta[^>]+content\s*=\s*["']([^"'>\s]+)["'][^>]+(?:property|name)\s*=\s*["']?(?:og:image|og:image:secure_url|twitter:image|twitter:image:src)["']?""",
    RegexOption.IGNORE_CASE,
  ).find(html)?.groupValues?.getOrNull(1)
  val linkImageSrc = Regex(
    """<link[^>]+rel\s*=\s*["']?image_src["']?[^>]+href\s*=\s*["']([^"'>\s]+)["']""",
    RegexOption.IGNORE_CASE,
  ).find(html)?.groupValues?.getOrNull(1)
  val lh3Direct = Regex("""https:(?://|\\u002f\\u002f|\\/)lh3\.googleusercontent\.com(?:\\/|/)(?:pw|a|d|p)(?:\\/|/)[A-Za-z0-9_/\-=.\\u]+""").find(html)?.value
    ?: Regex("""https://lh3\.googleusercontent\.com/[A-Za-z0-9_/\-=.]{20,}""").find(html)?.value
  val metaRefresh = Regex(
    """<meta[^>]+http-equiv\s*=\s*["']?refresh["']?[^>]+content\s*=\s*["']\d+\s*;\s*url=([^"'>]+)["']""",
    RegexOption.IGNORE_CASE,
  ).find(html)?.groupValues?.getOrNull(1)
  val shareRedirect = Regex("""https://photos\.google\.com/share/[^\s"'<>]+""").find(html)?.value

  val rawCandidate = ogMetaQuoted ?: ogMetaReverse ?: linkImageSrc ?: lh3Direct ?: metaRefresh ?: shareRedirect ?: return null
  val cleaned = decodeHtmlEntitiesAndEscapes(rawCandidate)
  return runCatching { URL(URL(baseUrl), cleaned).toString() }.getOrDefault(cleaned)
}

private fun fetchBitmapWithUserAgent(rawUrl: String, userAgent: String, depth: Int = 0): ImageBitmap? {
  if (depth > 5) return null
  var currentUrl = rawUrl
  return runCatching {
    var conn: HttpURLConnection? = null
    for (hop in 0..6) {
      val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 9000
        readTimeout = 9000
        instanceFollowRedirects = false
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,text/html,*/*;q=0.8")
        setRequestProperty("Accept-Language", "en-US,en;q=0.9")
      }
      val code = c.responseCode
      if (code in 300..399) {
        val loc = c.getHeaderField("Location")
        c.disconnect()
        if (loc.isNullOrBlank()) return null
        currentUrl = URL(URL(currentUrl), loc).toString()
        continue
      }
      conn = c
      break
    }
    val activeConn = conn ?: return null
    val status = activeConn.responseCode
    if (status !in 200..299) {
      activeConn.disconnect()
      return null
    }
    val contentType = activeConn.contentType.orEmpty().lowercase()
    val bytes = activeConn.inputStream.use { it.readBytes() }
    activeConn.disconnect()
    if (bytes.isEmpty()) return null

    if (contentType.contains("text/html") || contentType.contains("application/xhtml")) {
      val html = bytes.toString(Charsets.UTF_8).take(500_000)
      val resolved = extractImageOrRedirectFromHtml(html, currentUrl)
      if (!resolved.isNullOrBlank() && resolved != currentUrl) {
        return fetchBitmapWithUserAgent(resolved, userAgent, depth + 1)
      }
      return null
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
      var sampleSize = 1
      while (bounds.outWidth / sampleSize > 512 || bounds.outHeight / sampleSize > 512) {
        sampleSize *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
      ImageDecoder.decodeBitmap(source).asImageBitmap()
    } else {
      null
    }
  }.getOrNull()
}

internal fun fetchBitmapFromUrl(rawUrl: String): ImageBitmap? {
  val candidates = normalizeGoogleImageUrl(rawUrl)
  val userAgents = listOf(
    "WhatsApp/2.24.6.77 A",
    "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)",
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
  )
  for (candidate in candidates) {
    for (ua in userAgents) {
      val bmp = fetchBitmapWithUserAgent(candidate, ua)
      if (bmp != null) return bmp
    }
  }
  return null
}
