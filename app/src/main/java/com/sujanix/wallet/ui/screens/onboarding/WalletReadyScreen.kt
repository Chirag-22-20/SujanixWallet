package com.sujanix.wallet.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.AgentProfile
import com.sujanix.wallet.ui.components.Banner
import com.sujanix.wallet.ui.components.BannerTone
import com.sujanix.wallet.ui.components.Eyebrow
import com.sujanix.wallet.ui.components.FillScrollColumn
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.delay

@Composable
fun WalletReadyScreen(onSetMpin: () -> Unit) {
    val container = appContainer()
    val agent by container.authRepository.agent.collectAsState()
    val wallet by container.walletRepository.wallet.collectAsState()
    var revealed by rememberSaveable { mutableIntStateOf(0) }

    BackHandler { /* Registration is complete; MPIN must be set before continuing. */ }

    LaunchedEffect(Unit) {
        while (revealed < 4) {
            delay(420)
            revealed++
        }
    }

    val profile = agent ?: return
    FillScrollColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = ScreenPadding),
    ) {
        Spacer(Modifier.height(48.dp))
        Eyebrow("Registration complete")
        Spacer(Modifier.height(8.dp))
        Text("Your wallet is ready", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp), color = SxColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "PaySprint creates your Agent Virtual ID and a wallet under the Sujanix account.",
            style = MaterialTheme.typography.bodyLarge,
            color = SxColors.TextSecondary,
        )
        Spacer(Modifier.height(22.dp))
        VirtualIdCard(profile, wallet.agentBalancePaise)
        Spacer(Modifier.height(26.dp))

        val steps = listOf(
            "Agent registered with PaySprint" to "Profile and KYC submitted",
            "Virtual ID generated" to profile.virtualId,
            "Agent wallet created" to "Individual wallet under Sujanix",
            "Linked to Sujanix master wallet" to "Ready for fund transfers",
        )
        steps.forEachIndexed { i, (title, subtitle) ->
            ChecklistItem(title, subtitle, done = revealed > i, active = revealed == i)
            if (i != steps.lastIndex) Spacer(Modifier.height(18.dp))
        }
        Spacer(Modifier.weight(1f).heightIn(min = 28.dp))
        AnimatedVisibility(revealed >= 4, enter = fadeIn() + slideInVertically { it / 2 }) {
            Column {
                Banner("Add funds to your wallet before collecting bills. Payments are blocked when the balance is too low.")
                Spacer(Modifier.height(16.dp))
            }
        }
        PrimaryButton("Set your login MPIN", onClick = onSetMpin, enabled = revealed >= 4)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun VirtualIdCard(profile: AgentProfile, balancePaise: Long) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SxColors.InkCard)
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Agent Virtual ID", style = MaterialTheme.typography.bodyMedium, color = SxColors.OnDarkMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    profile.virtualId,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = if (profile.virtualId.length > 14) 17.sp else 22.sp,
                        letterSpacing = if (profile.virtualId.length > 14) 0.5.sp else 1.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    color = Color.White,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(SxColors.Orange),
            ) {
                Icon(Icons.Outlined.CreditCard, contentDescription = null, tint = SxColors.Ink, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("Wallet balance", style = MaterialTheme.typography.bodyMedium, color = SxColors.OnDarkMuted)
                Text(formatInr(balancePaise), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp), color = Color.White)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(profile.fullName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(profile.agentType.label, style = MaterialTheme.typography.bodyMedium, color = SxColors.OnDarkMuted)
            }
        }
    }
}

@Composable
private fun ChecklistItem(title: String, subtitle: String, done: Boolean, active: Boolean) {
    val scale by animateFloatAsState(if (done) 1f else 0.6f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "check")
    val alpha by animateFloatAsState(if (done || active) 1f else 0.45f, tween(300), label = "alpha")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp)) {
            when {
                done -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(32.dp).scale(scale).clip(CircleShape).background(SxColors.Magenta),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
                active -> CircularProgressIndicator(color = SxColors.Magenta, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                else -> Box(Modifier.size(28.dp).border(2.dp, SxColors.Border, CircleShape))
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.alpha(alpha)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = SxColors.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
        }
    }
}
