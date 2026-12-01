package com.sujanix.wallet.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sujanix.wallet.data.model.MpinResult
import com.sujanix.wallet.data.model.SessionCheck
import com.sujanix.wallet.data.repository.AuthRepository
import com.sujanix.wallet.di.SessionManager
import com.sujanix.wallet.ui.components.Biometrics
import com.sujanix.wallet.ui.components.FieldLabel
import com.sujanix.wallet.ui.components.HelperText
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.components.NumericKeypad
import com.sujanix.wallet.ui.components.PinBoxes
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SujanixLogo
import com.sujanix.wallet.ui.components.TextAction
import com.sujanix.wallet.ui.components.findActivity
import com.sujanix.wallet.ui.navigation.sxViewModel
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LoginViewModel(private val auth: AuthRepository, private val session: SessionManager) : ViewModel() {
    var pin by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var errorTick by mutableIntStateOf(0)
        private set
    var verifying by mutableStateOf(false)
        private set
    var lockedUntil by mutableLongStateOf(0L)
        private set

    val agent = auth.agent
    val biometricEnabled = auth.biometricEnabled

    fun input(d: Char) {
        if (verifying || pin.length >= 4 || isLocked()) return
        pin += d
        error = null
    }

    fun backspace() {
        if (verifying) return
        pin = pin.dropLast(1)
        error = null
    }

    fun isLocked() = lockedUntil > System.currentTimeMillis()

    /** MPIN/fingerprint is local; the Payzark token may still need an OTP refresh. */
    private suspend fun continueSession(onSuccess: () -> Unit, onReauth: () -> Unit) {
        when (val check = auth.ensureSession()) {
            SessionCheck.Valid -> {
                session.unlock()
                onSuccess()
            }
            is SessionCheck.NeedsOtp -> {
                session.pendingOtp = check.session
                pin = ""
                onReauth()
            }
            is SessionCheck.Failed -> {
                error = check.message
                errorTick++
                pin = ""
            }
        }
    }

    fun submit(onSuccess: () -> Unit, onReauth: () -> Unit) {
        if (pin.length != 4 || verifying) return
        verifying = true
        viewModelScope.launch {
            when (val r = auth.verifyMpin(pin)) {
                MpinResult.Success -> continueSession(onSuccess, onReauth)
                is MpinResult.Invalid -> {
                    error = "Incorrect MPIN. ${r.attemptsLeft} attempt${if (r.attemptsLeft == 1) "" else "s"} left."
                    errorTick++
                    delay(500)
                    pin = ""
                }
                is MpinResult.Locked -> {
                    lockedUntil = r.untilMillis
                    error = null
                    pin = ""
                }
            }
            verifying = false
        }
    }

    fun biometricSuccess(onSuccess: () -> Unit, onReauth: () -> Unit) {
        verifying = true
        viewModelScope.launch {
            continueSession(onSuccess, onReauth)
            verifying = false
        }
    }

    fun signOutDevice(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.signOutDevice()
            session.lock()
            onDone()
        }
    }
}

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onReauth: () -> Unit, onForgotMpin: () -> Unit, onSignedOut: () -> Unit) {
    val vm = sxViewModel { LoginViewModel(it.authRepository, it.session) }
    val agent by vm.agent.collectAsState()
    val biometricEnabled by vm.biometricEnabled.collectAsState()
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val biometricAvailable = remember { Biometrics.isAvailable(context) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var autoPrompted by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val promptBiometric = {
        val activity = context.findActivity()
        if (activity != null) {
            Biometrics.authenticate(
                activity,
                title = "Log in to Sujanix",
                subtitle = agent?.virtualId ?: "",
                onSuccess = { vm.biometricSuccess(onLoggedIn, onReauth) },
                onError = { msg -> if (msg != null) scope.launch { snackbar.showSnackbar(msg) } },
            )
        }
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && biometricAvailable && !autoPrompted) {
            autoPrompted = true
            delay(350)
            promptBiometric()
        }
    }
    LaunchedEffect(vm.pin) { if (vm.pin.length == 4) vm.submit(onLoggedIn, onReauth) }
    LaunchedEffect(vm.lockedUntil) {
        while (vm.lockedUntil > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(1000)
        }
        now = System.currentTimeMillis()
    }

    val profile = agent ?: return
    val lockedSeconds = ((vm.lockedUntil - now) / 1000).coerceAtLeast(0)

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding),
        ) {
            Spacer(Modifier.height(36.dp))
            SujanixLogo(height = 72.dp)
            Spacer(Modifier.height(24.dp))
            Text("Welcome back, ${profile.firstName}", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp), color = SxColors.Ink)
            Spacer(Modifier.height(6.dp))
            FlowRow(verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${profile.maskedMobile} · ${profile.virtualId}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                    color = SxColors.TextSecondary,
                    modifier = Modifier.padding(end = 6.dp),
                )
                TextAction("Not you?", onClick = { confirmSignOut = true })
            }
            Spacer(Modifier.height(26.dp))
            FieldLabel("Enter MPIN")
            PinBoxes(length = 4, value = vm.pin, masked = true, error = vm.error != null && vm.errorTick > 0, active = !vm.isLocked())
            when {
                lockedSeconds > 0 -> HelperText("Too many attempts. Try again in ${lockedSeconds}s or reset your MPIN.", SxColors.Error)
                vm.error != null -> HelperText(vm.error!!, SxColors.Error)
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                TextAction("Forgot MPIN?", onForgotMpin)
            }
            Spacer(Modifier.height(20.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = ScreenPadding).padding(bottom = 16.dp),
        ) {
            PrimaryButton(
                "Log in",
                onClick = { vm.submit(onLoggedIn, onReauth) },
                enabled = vm.pin.length == 4 && lockedSeconds == 0L,
                loading = vm.verifying,
                modifier = Modifier.weight(1f),
            )
            OutlinedIconButton(
                onClick = {
                    when {
                        !biometricAvailable -> scope.launch { snackbar.showSnackbar("Fingerprint isn't set up on this phone") }
                        !biometricEnabled -> scope.launch { snackbar.showSnackbar("Turn on fingerprint login in Profile → Security") }
                        else -> promptBiometric()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, SxColors.Border),
                modifier = Modifier.size(56.dp),
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = "Log in with fingerprint", tint = SxColors.Magenta, modifier = Modifier.size(28.dp))
            }
        }
        NumericKeypad(onDigit = vm::input, onBackspace = vm::backspace, enabled = !vm.verifying && lockedSeconds == 0L)
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = Color.White,
            title = { Text("Not ${profile.firstName}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "This removes ${profile.fullName}'s account from this phone. The agent wallet stays safe with Payzark and is restored by signing in again. Collection history saved on this phone is cleared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SxColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; vm.signOutDevice(onSignedOut) }) {
                    Text("Remove account", color = SxColors.Error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel", color = SxColors.Ink) }
            },
        )
    }
}
