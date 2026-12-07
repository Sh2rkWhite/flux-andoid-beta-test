package com.flux.app.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import com.flux.app.FluxApplication
import com.flux.app.ui.LocalToast
import com.flux.app.ui.components.FluxField
import com.flux.app.ui.components.pressable
import com.flux.app.ui.theme.Brand
import com.flux.app.ui.theme.hex
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch

/** Star-shaped Flux logo from auth.html (viewBox 0 0 64 64). */
@Composable
fun FluxLogo(size: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(size)) {
        val pts = listOf(32f to 6f, 40.2f to 22.6f, 58.5f to 25.3f, 45.2f to 38.3f, 48.3f to 56.5f,
            32f to 48.4f, 15.7f to 56.5f, 18.8f to 38.3f, 5.5f to 25.3f, 23.8f to 22.6f)
        val sx = this.size.width / 64f
        val sy = this.size.height / 64f
        val path = Path()
        pts.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x * sx, y * sy) else path.lineTo(x * sx, y * sy) }
        path.close()
        drawPath(path, Brush.linearGradient(Brand.logo, start = Offset.Zero, end = Offset(this.size.width, this.size.height)))
    }
}

private enum class AuthStep { SignIn, Password, SignUp, Verify }

/**
 * Local auth on the blue gradient (auth.css), step by step as on iOS: email -> password for sign in;
 * sign-up form -> 5-digit test code shown on screen (auth.js generateVerificationCode). Everything
 * stays on the phone.
 */
@Composable
fun AuthScreen() {
    val session = FluxApplication.container.session
    val toast = LocalToast.current
    var step by rememberSaveable { mutableStateOf(AuthStep.SignIn) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var signUpEmail by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var issuedCode by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var errorKey by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val codeResent = tr("code_resent")
    val welcomeBack = tr("welcome_back")
    val registered = tr("registration_success")

    val ink = hex(0x0F172A)
    val hint = hex(0x94A3B8)
    val fill = hex(0xF8FAFC)
    val stroke = hex(0xE2E8F0)
    val blue = Brand.authTop

    fun go(s: AuthStep) { step = s; errorKey = null }
    fun issueCode() { issuedCode = "%05d".format(java.security.SecureRandom().nextInt(100_000)); code = "" }
    fun run(block: suspend () -> String?, onOk: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val err = block()
            busy = false
            if (err == null) onOk() else errorKey = err
        }
    }
    val verify = {
        if (code != issuedCode) errorKey = "invalid_verification_code"
        else run({ session.signUp(name, signUpEmail, username, signUpPassword) }) { toast.show(registered) }
    }
    val primary: () -> Unit = when (step) {
        AuthStep.SignIn -> { { run({ session.checkEmail(email) }) { go(AuthStep.Password) } } }
        AuthStep.Password -> { { run({ session.signIn(email, password) }) { toast.show(welcomeBack) } } }
        AuthStep.SignUp -> { { run({ session.validateSignUp(name, signUpEmail, username, signUpPassword) }) { issueCode(); go(AuthStep.Verify) } } }
        AuthStep.Verify -> verify
    }
    BackHandler(step != AuthStep.SignIn) { go(if (step == AuthStep.Verify) AuthStep.SignUp else AuthStep.SignIn) }

    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Brand.authTop, Brand.authBottom))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.25f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FluxLogo(64.dp)
                Spacer(Modifier.height(14.dp))
                AnimatedContent(step, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "auth") { s ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val (titleKey, hintText) = when (s) {
                            AuthStep.SignIn -> "sign_in_title" to tr("sign_in_hint")
                            AuthStep.Password -> "enter_password_title" to email.trim()
                            AuthStep.SignUp -> "create_account_title" to tr("create_account_hint")
                            AuthStep.Verify -> "verification_title" to tr("verification_hint")
                        }
                        Text(tr(titleKey), style = rob(24f, FontWeight.Bold), color = ink, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        Text(hintText, style = rob(14f), color = hint, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(20.dp))
                        fun edit(v: String): String { errorKey = null; return v }
                        when (s) {
                            AuthStep.SignIn -> FluxField(email, { email = edit(it) }, tr("email_placeholder"), ink, hint, fill, stroke, blue,
                                keyboard = KeyboardType.Email)
                            AuthStep.Password -> FluxField(password, { password = edit(it) }, tr("password_label"), ink, hint, fill, stroke, blue,
                                password = true)
                            AuthStep.SignUp -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                FluxField(name, { name = edit(it) }, tr("full_name_label"), ink, hint, fill, stroke, blue)
                                FluxField(signUpEmail, { signUpEmail = edit(it) }, tr("email_placeholder"), ink, hint, fill, stroke, blue,
                                    keyboard = KeyboardType.Email)
                                FluxField(username, { username = edit(it) }, tr("username_label"), ink, hint, fill, stroke, blue)
                                FluxField(signUpPassword, { signUpPassword = edit(it) }, tr("create_password_placeholder"), ink, hint, fill,
                                    stroke, blue, password = true)
                            }
                            AuthStep.Verify -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("test_code") + " " + issuedCode, style = rob(14f, FontWeight.Medium), color = blue,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().background(blue.copy(alpha = 0.08f), RoundedCornerShape(8.dp)).padding(10.dp))
                                Spacer(Modifier.height(24.dp))
                                CodeCells(code, blue, ink) { v ->
                                    code = edit(v.filter { it.isDigit() }.take(5))
                                    if (code.length == 5) verify()
                                }
                                Spacer(Modifier.height(20.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr("didnt_receive_code"), style = rob(14f), color = hint)
                                    Spacer(Modifier.size(6.dp))
                                    Text(tr("resend_code"), style = rob(14f, FontWeight.Medium), color = blue,
                                        modifier = Modifier.pressable { issueCode(); toast.show(codeResent) })
                                }
                            }
                        }
                    }
                }
                errorKey?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(tr(it), style = rob(13f, FontWeight.Medium), color = hex(0xEF4444), textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().height(52.dp)
                        .pressable(enabled = !busy, onClick = primary)
                        .clip(RoundedCornerShape(14.dp))
                        .background(blue),
                    contentAlignment = Alignment.Center,
                ) {
                    val label = when (step) {
                        AuthStep.SignIn -> "next"; AuthStep.Password -> "sign_in"; AuthStep.SignUp -> "sign_up"; AuthStep.Verify -> "verify"
                    }
                    if (busy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    else Text(tr(label), style = rob(16f, FontWeight.Medium), color = Color.White)
                }
                if (step != AuthStep.Verify) {
                    Spacer(Modifier.height(16.dp))
                    val (lineKey, linkKey, target) = when (step) {
                        AuthStep.SignIn -> Triple("dont_have_account", "sign_up", AuthStep.SignUp)
                        AuthStep.Password -> Triple("not_you", "change_email", AuthStep.SignIn)
                        else -> Triple("already_have_account", "sign_in", AuthStep.SignIn)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(lineKey), style = rob(14f), color = hint)
                        Spacer(Modifier.size(6.dp))
                        Text(tr(linkKey), style = rob(14f, FontWeight.Medium), color = blue, modifier = Modifier.pressable { go(target) })
                    }
                }
            }
        }
    }
}

/** .verification-code: five cells driven by one invisible number field. */
@Composable
private fun CodeCells(code: String, accent: Color, ink: Color, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(contentAlignment = Alignment.Center) {
        BasicTextField(code, onChange, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            textStyle = rob(1f).copy(color = Color.Transparent), cursorBrush = SolidColor(Color.Transparent),
            modifier = Modifier.matchParentSize().focusRequester(focus).alpha(0.01f))
        Row(Modifier.pressable(scaleTo = 1f) { focus.requestFocus() }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 5) {
                val active = i == minOf(code.length, 4)
                Box(Modifier.size(width = 48.dp, height = 56.dp)
                    .border(2.dp, if (active) accent else hex(0xDDDDDD), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center) {
                    Text(code.getOrNull(i)?.toString() ?: "", style = rob(22f), color = ink)
                }
            }
        }
    }
}
