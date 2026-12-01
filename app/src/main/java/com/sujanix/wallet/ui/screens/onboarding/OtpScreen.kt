package com.sujanix.wallet.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.ui.components.HelperText
import com.sujanix.wallet.ui.components.NumericKeypad
import com.sujanix.wallet.ui.components.PinBoxes
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.TextAction
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.theme.SxColors

/**
 * "Verify your mobile" screen. [header] lets registration show its step indicator
 * while sign-in / forgot-MPIN show a plain back bar.
 */
@Composable
fun OtpScreen(
    otp: OtpController,
    header: @Composable () -> Unit,
    title: String,
    buttonText: String,
    onVerify: () -> Unit,
    onChangeNumber: (() -> Unit)?,
) {
    // Auto-submit once all six digits are in.
    LaunchedEffect(otp.code) {
        if (otp.complete && !otp.verifying) onVerify()
    }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        header()
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding),
        ) {
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 27.sp), color = SxColors.Ink)
            Spacer(Modifier.height(8.dp))
            Text(
                buildAnnotatedString {
                    append("Enter the 6-digit code sent to ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = SxColors.Ink)) {
                        append(formatPhone(otp.mobile))
                    }
                },
                style = MaterialTheme.typography.bodyLarge,
                color = SxColors.TextSecondary,
            )
            Spacer(Modifier.height(24.dp))
            PinBoxes(
                length = OtpController.LENGTH,
                value = otp.code,
                error = otp.error != null,
                boxHeight = 60.dp,
                spacing = 10.dp,
            )
            otp.error?.let { HelperText(it, SxColors.Error) }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (otp.resendIn > 0) {
                    Text(
                        "Didn't get it? Resend in 00:%02d".format(otp.resendIn),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = SxColors.TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text("Didn't get it? ", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = SxColors.TextSecondary)
                        TextAction(if (otp.sending) "Sending…" else "Resend code", onClick = otp::resend)
                    }
                }
                if (onChangeNumber != null) TextAction("Change number", onChangeNumber)
            }
            AnimatedVisibility(otp.demoOtp != null, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SxColors.Background)
                        .clickable { otp.demoOtp?.let(otp::setFromPaste) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.Sms, contentDescription = null, tint = SxColors.TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Test mode · code ${otp.demoOtp} · tap to fill",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = SxColors.TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        PrimaryButton(
            buttonText,
            onClick = onVerify,
            enabled = otp.complete,
            loading = otp.verifying,
            modifier = Modifier.padding(horizontal = ScreenPadding).padding(bottom = 16.dp),
        )
        NumericKeypad(onDigit = otp::input, onBackspace = otp::backspace, enabled = !otp.verifying)
    }
}

@Composable
fun PlainBackHeader(onBack: () -> Unit) {
    TopBar(title = "", onBack = onBack, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
}

fun formatPhone(mobile: String): String =
    // Non-breaking spaces keep the number on one line.
    if (mobile.length == 10) "+91 ${mobile.take(5)} ${mobile.drop(5)}" else "+91 $mobile"
