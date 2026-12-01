package com.sujanix.wallet.ui.screens.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.CollectionStatus
import com.sujanix.wallet.data.model.LedgerType
import com.sujanix.wallet.ui.components.AgentWalletCard
import com.sujanix.wallet.ui.components.EmptyState
import com.sujanix.wallet.ui.components.IconBadge
import com.sujanix.wallet.ui.components.LedgerRow
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SectionHeader
import com.sujanix.wallet.ui.components.StatusDot
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.components.formatInrShort
import com.sujanix.wallet.ui.components.isToday
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.screens.home.MainActions
import com.sujanix.wallet.ui.theme.SxColors

@Composable
fun WalletTab(actions: MainActions) {
    val container = appContainer()
    val agent by container.authRepository.agent.collectAsState()
    val wallet by container.walletRepository.wallet.collectAsState()
    val ledger by container.walletRepository.ledger.collectAsState()
    val collections by container.billRepository.collections.collectAsState()
    val profile = agent ?: return

    val collectedToday = remember(collections) {
        collections.filter { isToday(it.createdAt) && it.status != CollectionStatus.FAILED }
    }
    val toppedUpToday = remember(ledger) {
        ledger.filter { isToday(it.createdAt) && it.type == LedgerType.CREDIT }.sumOf { it.amountPaise }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding),
    ) {
        Spacer(Modifier.height(20.dp))
        Text("Wallet", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = SxColors.Ink)
        Spacer(Modifier.height(16.dp))
        AgentWalletCard(
            virtualId = profile.virtualId,
            balancePaise = wallet.agentBalancePaise,
            updatedAt = wallet.updatedAt,
            onAddFunds = actions.addFunds,
            onStatement = actions.statement,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Collected today", formatInrShort(collectedToday.sumOf { it.amountPaise }), "${collectedToday.size} bill${if (collectedToday.size == 1) "" else "s"}", Modifier.weight(1f))
            StatTile("Topped up today", formatInrShort(toppedUpToday), "Agent wallet", Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        SectionHeader("Your wallets")
        Spacer(Modifier.height(10.dp))
        SxCard(padding = PaddingValues(0.dp)) {
            WalletRow(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "Agent virtual wallet",
                subtitle = profile.virtualId,
                value = formatInr(wallet.agentBalancePaise),
                status = if (wallet.agentBalancePaise >= wallet.lowBalanceThresholdPaise) "Sufficient" else "Low balance",
                statusColor = if (wallet.agentBalancePaise >= wallet.lowBalanceThresholdPaise) SxColors.SuccessText else SxColors.Warning,
            )
            HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)
            WalletRow(
                icon = Icons.Outlined.Bolt,
                title = "Sujanix BBPS wallet",
                subtitle = "Managed by Sujanix",
                value = if (wallet.bbpsWalletHealthy) "Active" else "Low",
                status = if (wallet.bbpsWalletHealthy) "Ready" else "Paused",
                statusColor = if (wallet.bbpsWalletHealthy) SxColors.SuccessText else SxColors.Error,
            )
            HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)
            WalletRow(
                icon = Icons.Outlined.AccountBalance,
                title = "Sujanix master wallet",
                subtitle = "Funds your agent wallet",
                value = "Linked",
                status = "Parent",
                statusColor = SxColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(horizontal = 4.dp)) {
            StatusDot(SxColors.Magenta, 6.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                "Every bill payment needs enough balance in both your agent wallet and the Sujanix BBPS wallet.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SxColors.TextSecondary,
                modifier = Modifier.padding(top = 0.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        SectionHeader("Recent activity", action = if (ledger.isNotEmpty()) "Statement" else null, onAction = actions.statement)
        Spacer(Modifier.height(10.dp))
        SxCard(padding = PaddingValues(0.dp)) {
            if (ledger.isEmpty()) {
                EmptyState(Icons.Outlined.SwapVert, "No wallet activity yet", "Top-ups, bill debits and reversals will appear here.")
            } else {
                ledger.take(5).forEachIndexed { i, entry ->
                    LedgerRow(entry)
                    if (i != minOf(ledger.size, 5) - 1) HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun StatTile(label: String, value: String, caption: String, modifier: Modifier = Modifier) {
    SxCard(modifier = modifier, padding = PaddingValues(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), color = SxColors.Ink)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = SxColors.TextTertiary)
    }
}

@Composable
private fun WalletRow(icon: ImageVector, title: String, subtitle: String, value: String, status: String, statusColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
        IconBadge(icon, SxColors.Magenta, SxColors.MagentaTint, size = 42.dp, iconSize = 21.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = SxColors.TextSecondary, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink)
            Text(status, style = MaterialTheme.typography.labelMedium, color = statusColor)
        }
    }
}
