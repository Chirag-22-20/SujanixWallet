package com.sujanix.wallet.ui.screens.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sujanix.wallet.data.model.OtpPurpose
import com.sujanix.wallet.data.repository.AuthRepository
import com.sujanix.wallet.di.SessionManager
import com.sujanix.wallet.ui.components.FieldLabel
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.HelperText
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenTitle
import com.sujanix.wallet.ui.components.sxFieldColors
import com.sujanix.wallet.ui.navigation.sxViewModel
import com.sujanix.wallet.ui.screens.onboarding.MobileTransformation
import com.sujanix.wallet.ui.screens.onboarding.OtpController
import com.sujanix.wallet.ui.screens.onboarding.OtpScreen
import com.sujanix.wallet.ui.screens.onboarding.PlainBackHeader
import com.sujanix.wallet.ui.screens.onboarding.Validators
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.launch

// ------------------------------------------------------------- Existing account sign-in

class ExistingAccountViewModel(private val auth: AuthRepository) : ViewModel() {
    var mobile by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var otpStage by mutableStateOf(false)
        private set
    val otp = OtpController(viewModelScope, auth, OtpPurpose.LOGIN)

    fun onMobile(v: String) {
        mobile = v.filter(Char::isDigit).take(10)
        error = null
    }

    fun submitMobile() {
        Validators.mobile(mobile)?.let { error = it; return }
        // /agent/agentlogin sends the OTP, or 404s when the number isn't registered.
        otp.send(mobile, onSent = { otpStage = true }, onError = { error = it })
    }

    fun backToMobile() {
        otpStage = false
    }

    fun verify(onSignedIn: () -> Unit) {
        // A LOGIN verify signs the device in (token + /agent/me).
        otp.verify { Result.success(Unit).onSuccess { onSignedIn() } }
    }
}

@Composable
fun ExistingAccountScreen(onBack: () -> Unit, onSignedIn: () -> Unit) {
    val vm = sxViewModel { ExistingAccountViewModel(it.authRepository) }
    if (vm.otpStage) {
        BackHandler(onBack = vm::backToMobile)
        OtpScreen(
            otp = vm.otp,
            header = { PlainBackHeader(vm::backToMobile) },
            title = "Verify your mobile",
            buttonText = "Verify & sign in",
            onVerify = { vm.verify(onSignedIn) },
            onChangeNumber = vm::backToMobile,
        )
        return
    }
    FormScaffold(
        header = { PlainBackHeader(onBack) },
        bottom = { PrimaryButton("Send OTP", onClick = vm::submitMobile, loading = vm.checking || vm.otp.sending) },
    ) {
        Spacer(Modifier.height(10.dp))
        ScreenTitle("Sign in to your account", "Enter the mobile number you registered with. We'll verify it with a one-time password.")
        Spacer(Modifier.height(28.dp))
        FieldLabel("Mobile number")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 58.dp, height = 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SxColors.Background)
                    .border(1.dp, SxColors.Border, RoundedCornerShape(12.dp)),
            ) {
                Text("+91", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp), color = SxColors.TextSecondary)
            }
            OutlinedTextField(
                value = vm.mobile,
                visualTransformation = MobileTransformation,
                onValueChange = vm::onMobile,
                placeholder = { Text("98450 12345", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = SxColors.Ink),
                isError = vm.error != null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = sxFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.submitMobile() }),
                modifier = Modifier.weight(1f),
            )
        }
        vm.error?.let { HelperText(it, SxColors.Error) }
    }
}

// ------------------------------------------------------------- Forgot MPIN

class ForgotMpinViewModel(private val auth: AuthRepository) : ViewModel() {
    val otp = OtpController(viewModelScope, auth, OtpPurpose.LOGIN)
    private var started = false

    fun start() {
        if (started) return
        val mobile = auth.agent.value?.mobile ?: return
        started = true
        otp.send(mobile)
    }

    fun verify(onVerified: () -> Unit) {
        otp.verify { Result.success(Unit).onSuccess { onVerified() } }
    }
}

@Composable
fun ForgotMpinScreen(onBack: () -> Unit, onVerified: () -> Unit) {
    val vm = sxViewModel { ForgotMpinViewModel(it.authRepository) }
    LaunchedEffect(Unit) { vm.start() }
    OtpScreen(
        otp = vm.otp,
        header = { PlainBackHeader(onBack) },
        title = "Reset your MPIN",
        buttonText = "Verify",
        onVerify = { vm.verify(onVerified) },
        onChangeNumber = null,
    )
}

// ------------------------------------------------------------- Session re-auth (token expired)

class ReAuthViewModel(private val auth: AuthRepository, private val session: SessionManager) : ViewModel() {
    val otp = OtpController(viewModelScope, auth, OtpPurpose.LOGIN)
    private var started = false

    fun start() {
        if (started) return
        started = true
        val pending = session.pendingOtp
        session.pendingOtp = null
        if (pending != null) otp.startWith(pending) else auth.agent.value?.mobile?.let { otp.send(it) }
    }

    fun verify(onVerified: () -> Unit) {
        otp.verify {
            session.unlock()
            Result.success(Unit).onSuccess { onVerified() }
        }
    }
}

/** Shown after the MPIN when the 12-hour Payzark token has expired. */
@Composable
fun ReAuthScreen(onBack: () -> Unit, onVerified: () -> Unit) {
    val vm = sxViewModel { ReAuthViewModel(it.authRepository, it.session) }
    LaunchedEffect(Unit) { vm.start() }
    OtpScreen(
        otp = vm.otp,
        header = { PlainBackHeader(onBack) },
        title = "Verify it\u2019s you",
        buttonText = "Verify & continue",
        onVerify = { vm.verify(onVerified) },
        onChangeNumber = null,
    )
}
