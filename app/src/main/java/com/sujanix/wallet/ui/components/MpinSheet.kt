package com.sujanix.wallet.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.MpinResult
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.delay

/** Bottom sheet that asks for the agent's MPIN and calls [onVerified] when it is correct. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MpinConfirmSheet(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onVerified: () -> Unit,
) {
    val auth = appContainer().authRepository
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var verifying by remember { mutableStateOf(false) }

    LaunchedEffect(pin) {
        if (pin.length == 4 && !verifying) {
            verifying = true
            when (val r = auth.verifyMpin(pin)) {
                MpinResult.Success -> onVerified()
                is MpinResult.Invalid -> {
                    error = "Incorrect MPIN · ${r.attemptsLeft} attempt${if (r.attemptsLeft == 1) "" else "s"} left"
                    tick++
                    delay(450)
                    pin = ""
                }
                is MpinResult.Locked -> {
                    error = "Too many attempts. Try again in a minute."
                    tick++
                    pin = ""
                }
            }
            verifying = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = ScreenPadding).padding(top = 26.dp, bottom = 18.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = SxColors.Ink)
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = SxColors.TextSecondary)
                Spacer(Modifier.height(20.dp))
                PinBoxes(length = 4, value = pin, masked = true, error = error != null && tick > 0)
                error?.let { HelperText(it, SxColors.Error) }
            }
            NumericKeypad(
                onDigit = { if (pin.length < 4 && !verifying) { pin += it; error = null } },
                onBackspace = { if (!verifying) pin = pin.dropLast(1) },
                enabled = !verifying,
            )
        }
    }
}
