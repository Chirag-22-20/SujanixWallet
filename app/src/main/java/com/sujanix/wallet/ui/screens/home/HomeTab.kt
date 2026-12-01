package com.sujanix.wallet.ui.screens.home

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.CollectionStatus
import com.sujanix.wallet.data.model.WalletSnapshot
import com.sujanix.wallet.ui.components.AgentWalletCard
import com.sujanix.wallet.ui.components.Avatar
import com.sujanix.wallet.ui.components.CollectBillCta
import com.sujanix.wallet.ui.components.CollectionList
import com.sujanix.wallet.ui.components.EmptyState
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SectionHeader
import com.sujanix.wallet.ui.components.StatusDot
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.TextAction
import com.sujanix.wallet.ui.components.formatInrShort
import com.sujanix.wallet.ui.components.greeting
import com.sujanix.wallet.ui.components.isToday
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTab(actions: MainActions, onSeeAll: () -> Unit, onProfile: () -> Unit) {
    val container = appContainer()
    val agent by container.authRepository.agent.collectAsState()
    val wallet by container.walletRepository.wallet.collectAsState()
    val collections by container.billRepository.collections.collectAsState()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    // Re-render "Updated …" labels every 30s.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        container.walletRepository.refresh()
        while (true) {
            delay(30_000)
            tick++
        }
    }

    val profile = agent ?: return
    val today = remember(collections, tick) { collections.filter { isToday(it.createdAt) } }
    val todayOk = today.filter { it.status != CollectionStatus.FAILED }
    val todayTotal = todayOk.sumOf { it.amountPaise }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            scope.launch {
                refreshing = true
                container.walletRepository.refresh()
                refreshing = false
            }
        },
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding),
        ) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greeting(), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp), color = SxColors.TextSecondary)
                    Text(profile.fullName, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = SxColors.Ink)
                }
                Avatar(profile.initials, onClick = onProfile)
            }
            Spacer(Modifier.height(20.dp))
            key(tick) {
                AgentWalletCard(
                    virtualId = profile.virtualId,
                    balancePaise = wallet.agentBalancePaise,
                    updatedAt = wallet.updatedAt,
                    onAddFunds = actions.addFunds,
                    onStatement = actions.statement,
                )
            }
            Spacer(Modifier.height(18.dp))
            WalletStatusCard(wallet, onAddFunds = actions.addFunds)
            Spacer(Modifier.height(18.dp))
            CollectBillCta(
                enabled = wallet.bbpsWalletHealthy,
                onClick = {
                    if (!wallet.bbpsWalletHealthy) {
                        scope.launch { snackbar.showSnackbar("Collections are paused while the Sujanix BBPS wallet is low") }
                    } else {
                        actions.collectBill()
                    }
                },
            )
            Spacer(Modifier.height(26.dp))
            SectionHeader("Today", action = if (collections.isNotEmpty()) "See all" else null, onAction = onSeeAll)
            if (today.isNotEmpty()) {
                Text(
                    "${todayOk.size} collection${if (todayOk.size == 1) "" else "s"} · ${formatInrShort(todayTotal)}" +
                        (today.size - todayOk.size).let { if (it > 0) " · $it failed" else "" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SxColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (today.isEmpty()) {
                SxCard {
                    EmptyState(
                        icon = Icons.Outlined.Bolt,
                        title = "No collections yet today",
                        message = if (wallet.agentBalancePaise <= 0) {
                            "Add funds to your wallet, then collect your first electricity bill."
                        } else {
                            "Bills you collect today will show up here with their BBPS status."
                        },
                    )
                }
            } else {
                CollectionList(today.take(5), onClick = { actions.openReceipt(it.id) })
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
fun WalletStatusCard(wallet: WalletSnapshot, onAddFunds: () -> Unit) {
    data class S(val dot: Color, val title: String, val subtitle: String, val action: Boolean)
    val s = when {
        !wallet.bbpsWalletHealthy -> S(SxColors.Error, "Sujanix BBPS wallet: low", "Collections paused · operations has been notified", false)
        wallet.agentBalancePaise <= 0 -> S(SxColors.Orange, "Agent wallet is empty", "Add funds to start collecting payments", true)
        wallet.agentBalancePaise < wallet.lowBalanceThresholdPaise -> S(SxColors.Orange, "Agent wallet balance low", "Top up soon so payments aren't blocked", true)
        else -> S(SxColors.Success, "Sujanix BBPS wallet: active", "Both wallets ready · you can collect payments", false)
    }
    SxCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(s.dot, 12.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp), color = SxColors.Ink)
                Text(s.subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = SxColors.TextSecondary)
            }
            if (s.action) TextAction("Add", onAddFunds)
        }
    }
}
