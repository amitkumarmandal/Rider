package com.rider.app.ui.screens.auth

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.data.RiderRepository
import com.rider.app.ui.theme.ChampagneGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object LoginTokens {
  val BgTop = ChampagneGlassTokens.BgTop
  val BgBottom = ChampagneGlassTokens.BgBottom
  val HeadingDark = Color(0xFF0F172A)
  val BronzeGold = ChampagneGlassTokens.BronzeGold
  val GoldAccent = ChampagneGlassTokens.GoldAccent
  val GoldBright = Color(0xFFFCE3A4)
  val MutedSlate = ChampagneGlassTokens.MutedSlate

  val CardBorder = Color(0xFFD4AF6E).copy(alpha = 0.42f)
  val FieldFill = Color.White.copy(alpha = 0.84f)
  val FieldBorderIdle = Color(0xFFD4AF6E).copy(alpha = 0.34f)
  val FieldBorderFocus = Color(0xFFD97706)

  val CtaStops = listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706))
  val CtaText = Color(0xFF0F172A)

  val ErrorBg = ChampagneGlassTokens.DangerBg
  val ErrorBorder = ChampagneGlassTokens.DangerBorder
  val ErrorText = ChampagneGlassTokens.DangerText

  val CardRadius = 26.dp
  val FieldRadius = 14.dp
  val FieldHeight = 54.dp
  val ButtonHeight = 54.dp
  val EmblemSize = 84.dp

  val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
  const val FocusAnimMs = 180
}

@Composable
fun AuthScreen(
  repository: RiderRepository,
  onSignedIn: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reduceMotion = remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }

  var loginPhone by rememberSaveable { mutableStateOf("") }
  var loginPassword by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val emblemAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val emblemOffsetY = remember { Animatable(if (reduceMotion) 0f else 12f) }
  val titleAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val titleOffsetY = remember { Animatable(if (reduceMotion) 0f else 12f) }
  val cardAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val cardOffsetY = remember { Animatable(if (reduceMotion) 0f else 12f) }

  LaunchedEffect(reduceMotion) {
    if (!reduceMotion) {
      launch { emblemAlpha.animateTo(1f, tween(440, easing = LoginTokens.EaseOutExpo)) }
      launch { emblemOffsetY.animateTo(0f, tween(440, easing = LoginTokens.EaseOutExpo)) }
      launch {
        delay(80L)
        launch { titleAlpha.animateTo(1f, tween(460, easing = LoginTokens.EaseOutExpo)) }
        launch { titleOffsetY.animateTo(0f, tween(460, easing = LoginTokens.EaseOutExpo)) }
      }
      launch {
        delay(160L)
        launch { cardAlpha.animateTo(1f, tween(500, easing = LoginTokens.EaseOutExpo)) }
        launch { cardOffsetY.animateTo(0f, tween(500, easing = LoginTokens.EaseOutExpo)) }
      }
    }
  }

  fun attemptLogin() {
    if (isSubmitting) return
    if (loginPhone.isBlank() || loginPassword.isBlank()) {
      errorMessage = "Please enter both phone number or username and password."
      return
    }
    isSubmitting = true
    errorMessage = null
    scope.launch {
      repository.loginWithPhone(loginPhone, loginPassword)
        .onSuccess {
          isSubmitting = false
          onSignedIn()
        }
        .onFailure { err ->
          isSubmitting = false
          errorMessage = err.message ?: "Unable to sign in. Check your credentials."
        }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(LoginTokens.BgTop, LoginTokens.BgBottom))),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            ChampagneGlassTokens.GoldBright.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.45f),
            Color.Transparent,
          ),
          center = Offset(w * 0.5f, h * 0.20f),
          radius = w * 0.62f,
        ),
        center = Offset(w * 0.5f, h * 0.20f),
        radius = w * 0.62f,
      )

      val upperRibbon = Path().apply {
        moveTo(-w * 0.12f, h * 0.24f)
        cubicTo(w * 0.25f, h * 0.10f, w * 0.68f, h * 0.34f, w * 1.14f, h * 0.12f)
      }
      drawPath(
        path = upperRibbon,
        brush = Brush.horizontalGradient(
          colors = listOf(
            Color.White.copy(alpha = 0.68f),
            ChampagneGlassTokens.GoldBright.copy(alpha = 0.28f),
            Color.Transparent,
          ),
        ),
        style = Stroke(width = 30.dp.toPx(), cap = StrokeCap.Round),
      )
      drawPath(
        path = upperRibbon,
        brush = Brush.horizontalGradient(
          colors = listOf(Color.White.copy(alpha = 0.85f), LoginTokens.GoldAccent.copy(alpha = 0.30f), Color.Transparent),
        ),
        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
      )

      val lowerRibbon = Path().apply {
        moveTo(-w * 0.08f, h * 0.82f)
        cubicTo(w * 0.30f, h * 0.64f, w * 0.72f, h * 0.90f, w * 1.12f, h * 0.54f)
      }
      drawPath(
        path = lowerRibbon,
        brush = Brush.horizontalGradient(
          colors = listOf(
            ChampagneGlassTokens.GoldBright.copy(alpha = 0.26f),
            Color.White.copy(alpha = 0.62f),
            Color.Transparent,
          ),
        ),
        style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round),
      )

      listOf(
        Triple(0.84f, 0.15f, 18.dp.toPx()),
        Triple(0.11f, 0.46f, 24.dp.toPx()),
        Triple(0.91f, 0.68f, 14.dp.toPx()),
      ).forEach { (ox, oy, rad) ->
        val center = Offset(w * ox, h * oy)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.78f), ChampagneGlassTokens.GoldBright.copy(alpha = 0.20f), Color.Transparent),
            center = Offset(center.x - rad * 0.28f, center.y - rad * 0.28f),
            radius = rad,
          ),
          radius = rad,
          center = center,
        )
        drawCircle(
          color = ChampagneGlassTokens.GoldBorder,
          radius = rad,
          center = center,
          style = Stroke(width = 1.dp.toPx()),
        )
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .systemBarsPadding()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      MetallicWingEmblem(
        modifier = Modifier.graphicsLayer {
          alpha = emblemAlpha.value
          translationY = emblemOffsetY.value.dp.toPx()
        },
      )

      Spacer(Modifier.height(14.dp))

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.graphicsLayer {
          alpha = titleAlpha.value
          translationY = titleOffsetY.value.dp.toPx()
        },
      ) {
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = LoginTokens.HeadingDark)) {
              append("Rider ")
            }
            withStyle(
              SpanStyle(
                brush = Brush.verticalGradient(listOf(LoginTokens.GoldAccent, LoginTokens.BronzeGold)),
              ),
            ) {
              append("Club")
            }
          },
          fontSize = 34.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = (-0.5).sp,
        )

        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color.White.copy(alpha = 0.76f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
        ) {
          Text(
            text = "Group Tours • Smart Calendar • Live Rides",
            color = LoginTokens.MutedSlate,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
          )
        }
      }

      Spacer(Modifier.height(24.dp))

      Box(
        modifier = Modifier
          .widthIn(max = 440.dp)
          .fillMaxWidth()
          .graphicsLayer {
            alpha = cardAlpha.value
            translationY = cardOffsetY.value.dp.toPx()
          }
          .shadow(
            elevation = 18.dp,
            shape = RoundedCornerShape(LoginTokens.CardRadius),
            ambientColor = Color(0xFF0F172A).copy(alpha = 0.12f),
            spotColor = LoginTokens.GoldAccent.copy(alpha = 0.22f),
          )
          .clip(RoundedCornerShape(LoginTokens.CardRadius))
          .background(
            Brush.verticalGradient(
              listOf(Color.White.copy(alpha = 0.92f), Color(0xFFFAF6EE).copy(alpha = 0.88f)),
            ),
          )
          .border(
            width = 1.dp,
            color = LoginTokens.CardBorder,
            shape = RoundedCornerShape(LoginTokens.CardRadius),
          )
          .padding(22.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.VerifiedUser,
              contentDescription = null,
              tint = LoginTokens.BronzeGold,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Member & Admin Login",
              color = LoginTokens.HeadingDark,
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
            )
          }

          Text(
            text = "Sign in with your registered phone number or username",
            style = TextStyle(color = LoginTokens.MutedSlate, fontSize = 12.5.sp),
            textAlign = TextAlign.Center,
          )

          AnimatedVisibility(
            visible = errorMessage != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
          ) {
            errorMessage?.let { msg ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(LoginTokens.ErrorBg)
                  .border(1.dp, LoginTokens.ErrorBorder, RoundedCornerShape(12.dp))
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = LoginTokens.ErrorText, modifier = Modifier.size(18.dp))
                Text(text = msg, color = LoginTokens.ErrorText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
              }
            }
          }

          GlassInputField(
            value = loginPhone,
            onValueChange = { loginPhone = it; errorMessage = null },
            placeholder = "Phone Number or Username",
            leadingIcon = {
              Icon(Icons.Default.Person, contentDescription = null, tint = LoginTokens.BronzeGold, modifier = Modifier.size(20.dp))
            },
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Text,
              autoCorrectEnabled = false,
              imeAction = ImeAction.Next,
            ),
            contentDescriptionText = "Phone Number or Username",
          )

          GlassInputField(
            value = loginPassword,
            onValueChange = { loginPassword = it; errorMessage = null },
            placeholder = "Password",
            leadingIcon = {
              Icon(Icons.Default.Lock, contentDescription = null, tint = LoginTokens.BronzeGold, modifier = Modifier.size(20.dp))
            },
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (passwordVisible) "Hide password" else "Show password",
                  tint = LoginTokens.MutedSlate,
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { attemptLogin() }),
            contentDescriptionText = "Password",
          )

          Spacer(Modifier.height(2.dp))

          GlossyGoldSignInButton(
            enabled = loginPhone.isNotBlank() && loginPassword.isNotBlank() && !isSubmitting,
            isLoading = isSubmitting,
            onClick = { attemptLogin() },
          )

          Text(
            text = "New members are registered by a Group Admin or Super Admin.",
            color = LoginTokens.MutedSlate,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun MetallicWingEmblem(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .size(LoginTokens.EmblemSize)
      .shadow(
        elevation = 14.dp,
        shape = CircleShape,
        ambientColor = LoginTokens.GoldAccent.copy(alpha = 0.35f),
        spotColor = LoginTokens.GoldAccent.copy(alpha = 0.45f),
      )
      .clip(CircleShape)
      .background(
        Brush.radialGradient(
          colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
          center = Offset(28f, 28f),
        ),
      )
      .border(
        width = 2.5.dp,
        brush = Brush.linearGradient(
          colors = listOf(LoginTokens.GoldBright, LoginTokens.GoldAccent, LoginTokens.BronzeGold),
        ),
        shape = CircleShape,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(46.dp)) {
      val w = size.width
      val h = size.height
      val topWing = Path().apply {
        moveTo(w * 0.14f, h * 0.44f)
        lineTo(w * 0.88f, h * 0.22f)
        lineTo(w * 0.68f, h * 0.44f)
        close()
      }
      val midWing = Path().apply {
        moveTo(w * 0.22f, h * 0.54f)
        lineTo(w * 0.80f, h * 0.46f)
        lineTo(w * 0.58f, h * 0.62f)
        close()
      }
      val lowerWing = Path().apply {
        moveTo(w * 0.32f, h * 0.68f)
        lineTo(w * 0.68f, h * 0.66f)
        lineTo(w * 0.48f, h * 0.80f)
        close()
      }
      val wingBrush = Brush.linearGradient(listOf(Color.White, LoginTokens.GoldBright, LoginTokens.GoldAccent))
      drawPath(topWing, brush = wingBrush)
      drawPath(midWing, brush = wingBrush, alpha = 0.88f)
      drawPath(lowerWing, brush = wingBrush, alpha = 0.72f)
      drawPath(
        topWing,
        color = Color.White.copy(alpha = 0.65f),
        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round),
      )
    }
  }
}

@Composable
private fun GlassInputField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  leadingIcon: @Composable () -> Unit,
  trailingIcon: (@Composable () -> Unit)? = null,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  contentDescriptionText: String,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val borderColor by animateColorAsState(
    targetValue = if (isFocused) LoginTokens.FieldBorderFocus else LoginTokens.FieldBorderIdle,
    animationSpec = tween(LoginTokens.FocusAnimMs),
    label = "fieldBorder",
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = LoginTokens.FieldHeight)
      .clip(RoundedCornerShape(LoginTokens.FieldRadius))
      .background(LoginTokens.FieldFill)
      .border(
        width = if (isFocused) 1.5.dp else 1.dp,
        color = borderColor,
        shape = RoundedCornerShape(LoginTokens.FieldRadius),
      )
      .padding(start = 14.dp, end = if (trailingIcon != null) 4.dp else 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    leadingIcon()
    Spacer(Modifier.width(12.dp))
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (value.isEmpty()) {
        Text(
          text = placeholder,
          color = LoginTokens.MutedSlate,
          fontSize = 14.5.sp,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
          color = LoginTokens.HeadingDark,
          fontSize = 15.sp,
          fontWeight = FontWeight.Medium,
        ),
        cursorBrush = SolidColor(LoginTokens.GoldAccent),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interactionSource,
        modifier = Modifier
          .fillMaxWidth()
          .semantics { contentDescription = contentDescriptionText },
      )
    }
    if (trailingIcon != null) {
      trailingIcon()
    }
  }
}

@Composable
private fun GlossyGoldSignInButton(
  enabled: Boolean,
  isLoading: Boolean,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled) 0.98f else 1f,
    animationSpec = tween(120),
    label = "btnScale",
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(LoginTokens.ButtonHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (enabled || isLoading) 1f else 0.55f
      }
      .shadow(
        elevation = if (enabled) 10.dp else 0.dp,
        shape = CircleShape,
        ambientColor = LoginTokens.GoldAccent.copy(alpha = 0.40f),
        spotColor = LoginTokens.GoldAccent.copy(alpha = 0.45f),
      )
      .clip(CircleShape)
      .background(Brush.verticalGradient(LoginTokens.CtaStops))
      .border(
        width = 1.dp,
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), Color(0xFFB45309).copy(alpha = 0.35f))),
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
        .background(
          Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)),
        ),
    )

    if (isLoading) {
      CircularProgressIndicator(
        color = LoginTokens.CtaText,
        strokeWidth = 2.5.dp,
        modifier = Modifier.size(22.dp),
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = LoginTokens.CtaText,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Sign In",
          color = LoginTokens.CtaText,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
