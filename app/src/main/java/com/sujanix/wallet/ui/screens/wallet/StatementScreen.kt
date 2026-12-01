package com.sujanix.wallet.ui.screens.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.LedgerType
import com.sujanix.wallet.ui.components.EmptyState
import com.sujanix.wallet.ui.components.LedgerRow
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.components.dayLabel
import com.sujanix.wallet.ui.components.formatDateTime
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.components.formatInrShort
import com.sujanix.wallet.ui.components.shareText
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors

private enum class LedgerFilter(val label: String, val type: LedgerType?) {
    All("All", null), Credits("Top-ups", LedgerType.CREDIT), Debits("Bill payments", LedgerType.DEBIT), Reversals("Reversals", LedgerType.REVERSAL)
}

@Composable
fun StatementScreen(onBack: () -> Unit) {
    val container = appContainer()
    val ledger by container.walletRepository.ledger.collectAsState()
    val wallet by container.walletRepository.wallet.collectAsState()
    val agent by container.authRepository.agent.collectAsState()
    val context = LocalContext.current
    var filter by rememberSaveable { mutableStateOf(LedgerFilter.All) }

    val filtered = remember(ledger, filter) { ledger.filter { filter.type == null || it.type == filter.type } }
    val groups = remember(filtered) { filtered.groupBy { dayLabel(it.createdAt) }.toList() }
    val credits = ledger.filter { it.type != LedgerType.DEBIT }.sumOf { it.amountPaise }
    val debits = ledger.filter { it.type == LedgerType.DEBIT }.sumOf { it.amountPaise }

    Column(Modifier.fillMaxSize().background(SxColors.Background).statusBarsPadding()) {
        TopBar("Statement", onBack = onBack, modifier = Modifier.padding(top = 8.dp)) {
            if (ledger.isNotEmpty()) {
                IconButton(onClick = {
                    val text = buildString {
                        appendLine("Sujanix agent wallet statement")
                        agent?.let { appendLine("${it.fullName} · ${it.virtualId}") }
                        appendLine("Closing balance: ${formatInr(wallet.agentBalancePaise)}")
                        appendLine()
                        ledger.forEach { e ->
                            val sign = if (e.type == LedgerType.DEBIT) "-" else "+"
                            appendLine("${formatDateTime(e.createdAt)} | ${e.title} | $sign${formatInr(e.amountPaise)} | Bal ${formatInr(e.balanceAfterPaise)} | ${e.ref}")
                        }
                    }
                    shareText(context, "Wallet statement", text)
                }) { Icon(Icons.Outlined.Share, contentDescription = "Share statement", tint = SxColors.Ink) }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryTile("Money in", "+" + formatInrShort(credits), SxColors.SuccessText, Modifier.weight(1f))
                    SummaryTile("Money out", "−" + formatInrShort(debits), SxColors.Ink, Modifier.weight(1f))
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                ) {
                    LedgerFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp)) },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White,
                                selectedContainerColor = SxColors.Magenta,
                                selectedLabelColor = Color.White,
                            ),
                            border = FilterChipDefaults.filterChipBorder(true, filter == f, borderColor = SxColors.Border, selectedBorderColor = SxColors.Magenta),
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    SxCard { EmptyState(Icons.Outlined.SwapVert, "No entries", "Wallet top-ups, bill debits and reversals appear here with their references.") }
                }
            }
            items(groups, key = { it.first }) { (day, entries) ->
                Column {
                    Text(day, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink, modifier = Modifier.padding(vertical = 8.dp))
                    SxCard(padding = PaddingValues(0.dp)) {
                        entries.forEachIndexed { i, e ->
                            LedgerRow(e)
                            if (i != entries.lastIndex) HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    SxCard(modifier = modifier, padding = PaddingValues(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), color = color)
    }
}
