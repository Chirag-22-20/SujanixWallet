package com.sujanix.wallet.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.ui.components.Eyebrow
import com.sujanix.wallet.ui.components.FillScrollColumn
import com.sujanix.wallet.ui.components.IconBadge
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SecondaryButton
import com.sujanix.wallet.ui.components.SujanixLogo
import com.sujanix.wallet.ui.theme.SxColors

@Composable
fun WelcomeScreen(onRegister: () -> Unit, onHaveAccount: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    FillScrollColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .systemBarsPadding()
            .padding(horizontal = ScreenPadding + 4.dp),
    ) {
        Spacer(Modifier.height(40.dp))
        AnimatedVisibility(visible, enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { -it / 6 }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SujanixLogo(height = 128.dp)
            }
        }
        Spacer(Modifier.weight(1f).heightIn(min = 48.dp))
        AnimatedVisibility(visible, enter = fadeIn(tween(700, delayMillis = 150)) + slideInVertically(tween(700, delayMillis = 150)) { it / 8 }) {
            Column {
                Eyebrow("Field agent app")
                Spacer(Modifier.height(14.dp))
                Text(
                    "Collect electricity bills, anywhere.",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 31.sp, lineHeight = 38.sp),
                    color = SxColors.Ink,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    "Register once to get your Agent Virtual ID and wallet. Then fetch bills, collect payments and issue BBPS receipts on the spot.",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    color = SxColors.TextSecondary,
                )
                Spacer(Modifier.height(22.dp))
                Feature(Icons.Outlined.VerifiedUser, SxColors.Magenta, SxColors.MagentaTint, "Secured by BBPS and PaySprint")
                Spacer(Modifier.height(14.dp))
                Feature(Icons.Outlined.CreditCard, SxColors.OrangeText, SxColors.OrangeTint, "Your own wallet, created automatically")
            }
        }
        Spacer(Modifier.weight(1f).heightIn(min = 40.dp))
        PrimaryButton("Register as an agent", onRegister)
        Spacer(Modifier.height(12.dp))
        SecondaryButton("I already have an account", onHaveAccount)
        Spacer(Modifier.height(18.dp))
        Text(
            "By continuing you agree to the Sujanix agent terms and privacy policy.",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = SxColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Feature(icon: ImageVector, tint: Color, bg: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
        IconBadge(icon, tint, bg, size = 42.dp, iconSize = 21.dp, radius = 11.dp)
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp), color = SxColors.Ink)
    }
}
