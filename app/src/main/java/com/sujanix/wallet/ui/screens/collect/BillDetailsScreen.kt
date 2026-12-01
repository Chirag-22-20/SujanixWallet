package com.sujanix.wallet.ui.screens.collect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.Bill
import com.sujanix.wallet.ui.components.Banner
import com.sujanix.wallet.ui.components.BannerTone
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.KeyValueRow
import com.sujanix.wallet.ui.components.MpinConfirmSheet
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.SecondaryButton
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.TextAction
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.components.formatDate
import com.sujanix.wallet.ui.components.formatDateTime
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.components.formatInrShort
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun BillDetailsScreen(
    vm: CollectViewModel,
    onBack: () -> Unit,
    onAddFunds: (suggestPaise: Long) -> Unit,
    onViewReceipt: (String) -> Unit,
    onConfirmed: () -> Unit,
) {
    val bill = vm.bill ?: run {
        // Bill isn't kept across process death; go back and fetch again.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val wallet by appContainer().walletRepository.wallet.collectAsState()
    var askMpin by remember { mutableStateOf(false) }

    // Re-check whenever the agent balance changes (e.g. after adding funds).
    LaunchedEffect(wallet.agentBalancePaise) { vm.runWalletCheck() }

    FormScaffold(
        header = { TopBar("Bill details", onBack = onBack, modifier = Modifier.padding(top = 8.dp)) },
        background = SxColors.Background,
        bottom = {
            PrimaryButton(
                "Collect ${formatInrShort(bill.amountPaise)} & pay",
                enabled = vm.canPay,
                onClick = { askMpin = true },
            )
        },
    ) {
        Spacer(Modifier.height(6.dp))
        BillSummaryCard(bill)

        bill.existingPayment?.let { paid ->
            Spacer(Modifier.height(14.dp))
            Banner(
                "This bill was already paid on ${formatDateTime(paid.createdAt)} (Ref ${paid.txnRef}). Don't collect cash again.",
                BannerTone.Success,
            ) { TextAction("View receipt", onClick = { onViewReceipt(paid.id) }, color = SxColors.SuccessText) }
        }

        if (bill.existingPayment != null) return@FormScaffold

        Spacer(Modifier.height(18.dp))
        Text("Wallet check", style = MaterialTheme.typography.titleMedium, color = SxColors.Ink, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(10.dp))
        SxCard(padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
            val check = vm.walletCheck
            CheckRow(
                title = "Agent wallet",
                detail = check?.let { "Balance ${formatInr(it.agentBalancePaise)}" } ?: "Checking balance…",
                ok = check?.agentOk,
                okText = "Sufficient",
                failText = check?.let { "Short by ${formatInrShort(it.agentShortfallPaise)}" } ?: "",
                loading = vm.checking && check == null,
            )
            HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)
            CheckRow(
                title = "Sujanix BBPS wallet",
                detail = "Processes the BBPS payment",
                ok = check?.bbpsOk,
                okText = "Active",
                failText = "Low · blocked",
                loading = vm.checking && check == null,
            )
            AnimatedVisibility(check != null && !check.agentOk) {
                Column {
                    Spacer(Modifier.height(4.dp))
                    SecondaryButton(
                        "Add funds to wallet",
                        onClick = {
                            val shortfall = check?.agentShortfallPaise ?: 0
                            // Round up to the next ₹500 so the agent has headroom.
                            onAddFunds(((shortfall + 499_99) / 500_00) * 500_00)
                        },
                        contentColor = SxColors.Magenta,
                        borderColor = SxColors.MagentaBorder,
                        height = 48.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (vm.cashConfirmed) SxColors.MagentaTint else Color.White)
                .border(1.5.dp, if (vm.cashConfirmed) SxColors.Magenta else SxColors.BorderSubtle, RoundedCornerShape(16.dp))
                .clickable(enabled = bill.existingPayment == null) { vm.cashConfirmed = !vm.cashConfirmed }
                .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
        ) {
            Checkbox(
                checked = vm.cashConfirmed,
                onCheckedChange = { vm.cashConfirmed = it },
                enabled = bill.existingPayment == null,
                colors = CheckboxDefaults.colors(checkedColor = SxColors.Magenta, uncheckedColor = SxColors.Border),
            )
            Column(Modifier.padding(top = 10.dp)) {
                Text(
                    "I have collected ${formatInr(bill.amountPaise)} in cash",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp),
                    color = SxColors.Ink,
                )
                Text(
                    "From ${bill.consumerName}. You'll confirm the payment with your MPIN.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = SxColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (askMpin) {
        MpinConfirmSheet(
            title = "Confirm payment",
            subtitle = "Enter your MPIN to pay ${formatInr(bill.amountPaise)} for ${bill.consumerName} through BBPS.",
            onDismiss = { askMpin = false },
            onVerified = {
                askMpin = false
                onConfirmed()
            },
        )
    }
}

@Composable
private fun BillSummaryCard(bill: Bill) {
    val zone = ZoneId.systemDefault()
    val due = Instant.ofEpochMilli(bill.dueDate).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(LocalDate.now(zone), due)
    val (dueText, dueColor, dueBg) = when {
        days < 0 -> Triple("Overdue by ${-days} day${if (days == -1L) "" else "s"}", SxColors.Error, SxColors.ErrorTint)
        days == 0L -> Triple("Due today", SxColors.Warning, SxColors.WarningTint)
        else -> Triple("Due in $days day${if (days == 1L) "" else "s"}", SxColors.SuccessText, SxColors.SuccessTint)
    }
    SxCard(padding = PaddingValues(0.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text(bill.billerName, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = SxColors.TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(bill.consumerName, style = MaterialTheme.typography.headlineSmall, color = SxColors.Ink)
            Text("CAN ${bill.consumerId}", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = SxColors.TextSecondary)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(SxColors.Background.copy(alpha = 0.6f))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text("Amount due", style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatInr(bill.amountPaise),
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp),
                    color = SxColors.Ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    dueText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = dueColor,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(dueBg).padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            if (bill.billNumber.isNotEmpty()) KeyValueRow("Bill number", bill.billNumber)
            bill.billPeriod?.let { KeyValueRow("Bill period", it) }
            bill.unitsConsumed?.let { KeyValueRow("Units consumed", "$it kWh") }
            bill.billDate?.let { KeyValueRow("Bill date", formatDate(it)) }
            KeyValueRow("Due date", formatDate(bill.dueDate))
            bill.fetchRef?.let { KeyValueRow("BBPS fetch ref", it) }
        }
    }
}

@Composable
private fun CheckRow(title: String, detail: String, ok: Boolean?, okText: String, failText: String, loading: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp), color = SxColors.Ink)
            Text(detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = SxColors.TextSecondary)
        }
        when {
            loading || ok == null -> CircularProgressIndicator(color = SxColors.Magenta, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = null,
                    tint = if (ok) SxColors.Success else SxColors.Error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (ok) okText else failText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                    color = if (ok) SxColors.SuccessText else SxColors.Error,
                )
            }
        }
    }
}
