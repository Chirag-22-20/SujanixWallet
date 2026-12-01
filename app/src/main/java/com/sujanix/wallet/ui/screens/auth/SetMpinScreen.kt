package com.sujanix.wallet.ui.screens.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sujanix.wallet.data.repository.AuthRepository
import com.sujanix.wallet.di.SessionManager
import com.sujanix.wallet.ui.components.Biometrics
import com.sujanix.wallet.ui.components.FieldLabel
import com.sujanix.wallet.ui.components.NumericKeypad
import com.sujanix.wallet.ui.components.PinBoxes
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.ScreenTitle
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.components.findActivity
import com.sujanix.wallet.ui.navigation.sxViewModel
import com.sujanix.wallet.ui.screens.onboarding.Validators
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SetMpinViewModel(private val auth: AuthRepository, private val session: SessionManager) : ViewModel() {
    var create by mutableStateOf("")
        private set
    var confirm by mutableStateOf("")
        private set
    var confirmStage by mutableStateOf(false)
        private set
    var createError by mutableStateOf<String?>(null)
        private set
    var confirmError by mutableStateOf<String?>(null)
        private set
    var errorTick by mutableIntStateOf(0)
        private set
    var fingerprint by mutableStateOf(true)
    var saving by mutableStateOf(false)
        private set

    val matches: Boolean get() = create.length == 4 && confirm == create

    fun focusCreate() {
        confirmStage = false
        create = ""
        confirm = ""
        confirmError = null
    }

    fun focusConfirm() {
        if (create.length == 4 && createError == null) confirmStage = true
    }

    fun input(d: Char) {
        if (saving) return
        if (!confirmStage) {
            if (create.length >= 4) return
            create += d
            createError = null
            if (create.length == 4) {
                val weak = Validators.weakMpin(create, auth.agent.value?.dob)
                if (weak != null) {
                    createError = weak
                    errorTick++
                    viewModelScope.launch {
                        delay(650)
                        create = ""
                    }
                } else {
                    confirmStage = true
                }
            }
        } else {
            if (confirm.length >= 4) return
            confirm += d
            confirmError = null
            if (confirm.length == 4 && confirm != create) {
                confirmError = "MPINs don't match. Try again."
                errorTick++
                viewModelScope.launch {
                    delay(650)
                    confirm = ""
                }
            }
        }
    }

    fun backspace() {
        if (saving) return
        if (confirmStage) {
            if (confirm.isEmpty()) {
                confirmStage = false
                create = create.dropLast(1)
            } else {
                confirm = confirm.dropLast(1)
            }
            confirmError = null
        } else {
            create = create.dropLast(1)
            createError = null
        }
    }

    fun save(biometricEnabled: Boolean, onSaved: () -> Unit) {
        if (!matches || saving) return
        saving = true
        viewModelScope.launch {
            auth.setMpin(create)
            auth.setBiometricEnabled(biometricEnabled)
            session.unlock()
            saving = false
            onSaved()
        }
    }
}

@Composable
fun SetMpinScreen(reset: Boolean, onBack: (() -> Unit)?, onSaved: () -> Unit) {
    val vm = sxViewModel { SetMpinViewModel(it.authRepository, it.session) }
    val context = LocalContext.current
    val biometricAvailable = remember { Biometrics.isAvailable(context) }

    if (onBack == null) BackHandler { }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        if (onBack != null) TopBar("", onBack = onBack, modifier = Modifier.padding(top = 8.dp)) else Spacer(Modifier.height(36.dp))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding),
        ) {
            Spacer(Modifier.height(12.dp))
            ScreenTitle(
                if (reset) "Set a new MPIN" else "Set a 4-digit MPIN",
                "You'll use it to log in and to confirm every bill payment. Avoid 1234 or your birth year.",
            )
            Spacer(Modifier.height(22.dp))
            FieldLabel("Create MPIN")
            PinBoxes(
                length = 4,
                value = vm.create,
                masked = true,
                active = !vm.confirmStage,
                error = vm.createError != null && vm.errorTick > 0,
                onClick = vm::focusCreate,
            )
            vm.createError?.let { InlineStatus(it, ok = false) }
            Spacer(Modifier.height(22.dp))
            FieldLabel("Confirm MPIN")
            PinBoxes(
                length = 4,
                value = vm.confirm,
                masked = true,
                active = vm.confirmStage,
                error = vm.confirmError != null,
                onClick = vm::focusConfirm,
            )
            AnimatedContent(
                targetState = when {
                    vm.matches -> "ok"
                    vm.confirmError != null -> "err"
                    else -> ""
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "match",
            ) { state ->
                when (state) {
                    "ok" -> InlineStatus("MPINs match", ok = true)
                    "err" -> InlineStatus(vm.confirmError ?: "", ok = false)
                    else -> Spacer(Modifier.height(1.dp))
                }
            }
            if (biometricAvailable) {
                Spacer(Modifier.height(18.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SxColors.Background)
                        .clickable { vm.fingerprint = !vm.fingerprint }
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Fingerprint login", style = MaterialTheme.typography.titleMedium, color = SxColors.Ink)
                        Text("MPIN still needed for payments", style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
                    }
                    Checkbox(
                        checked = vm.fingerprint,
                        onCheckedChange = { vm.fingerprint = it },
                        colors = CheckboxDefaults.colors(checkedColor = SxColors.Magenta, uncheckedColor = SxColors.Border),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        PrimaryButton(
            if (reset) "Save new MPIN" else "Save MPIN",
            enabled = vm.matches,
            loading = vm.saving,
            onClick = {
                val activity = context.findActivity()
                if (biometricAvailable && vm.fingerprint && activity != null) {
                    Biometrics.authenticate(
                        activity,
                        title = "Enable fingerprint login",
                        subtitle = "Confirm your fingerprint to finish setup",
                        onSuccess = { vm.save(true, onSaved) },
                        onError = { vm.save(false, onSaved) },
                    )
                } else {
                    vm.save(false, onSaved)
                }
            },
            modifier = Modifier.padding(horizontal = ScreenPadding).padding(bottom = 16.dp),
        )
        NumericKeypad(onDigit = vm::input, onBackspace = vm::backspace, enabled = !vm.saving)
    }
}

@Composable
fun InlineStatus(text: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
        Icon(
            if (ok) Icons.Rounded.Check else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) SxColors.SuccessText else SxColors.Error,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = if (ok) SxColors.SuccessText else SxColors.Error,
        )
    }
}
