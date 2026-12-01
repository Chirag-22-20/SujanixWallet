package com.sujanix.wallet.ui.screens.collect

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.BillCollection
import com.sujanix.wallet.data.model.CollectionStatus
import com.sujanix.wallet.ui.components.Banner
import com.sujanix.wallet.ui.components.BannerTone
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.KeyValueRow
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.SecondaryButton
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.components.formatDateTime
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.components.shareText
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.launch

@Composable
fun ReceiptScreen(
    collectionId: String,
    fresh: Boolean,
    onClose: () -> Unit,
    onCollectNext: () -> Unit,
) {
    val container = appContainer()
    val collections by container.billRepository.collections.collectAsState()
    val item = collections.firstOrNull { it.id == collectionId }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)
    if (item == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val share = {
        shareText(context, "BBPS receipt ${item.txnRef}", receiptText(item))
        scope.launch { container.billRepository.markReceiptSent(item.id) }
        Unit
    }

    FormScaffold(
        header = {
            TopBar(
                title = if (fresh) "" else "Transaction",
                onBack = if (fresh) null else onClose,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                if (item.status == CollectionStatus.SUCCESS) {
                    IconButton(onClick = share) { Icon(Icons.Outlined.Share, contentDescription = "Share receipt", tint = SxColors.Ink) }
                }
            }
        },
        background = SxColors.Background,
        bottom = {
            when (item.status) {
                CollectionStatus.SUCCESS -> {
                    PrimaryButton(if (item.receiptSent) "Share receipt again" else "Share receipt with consumer", onClick = share, leadingIcon = Icons.Outlined.Share)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(if (fresh) "Collect next bill" else "Done", onClick = if (fresh) onCollectNext else onClose)
                }
                CollectionStatus.PENDING -> {
                    PrimaryButton(
                        "Check BBPS status",
                        loading = checking,
                        onClick = {
                            scope.launch {
                                checking = true
                                container.billRepository.refreshStatus(item.id)
                                    .onSuccess { if (it.status == CollectionStatus.SUCCESS) snackbar.showSnackbar("BBPS confirmed the payment") }
                                    .onFailure { snackbar.showSnackbar(it.message ?: "Couldn't reach BBPS") }
                                checking = false
                            }
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Back to home", onClick = onClose)
                }
                CollectionStatus.FAILED -> {
                    PrimaryButton("Try again", onClick = onCollectNext)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Back to home", onClick = onClose)
                }
            }
        },
    ) {
        Spacer(Modifier.height(4.dp))
        StatusHero(item)
        Spacer(Modifier.height(20.dp))
        when (item.status) {
            CollectionStatus.PENDING -> {
                Banner("BBPS hasn't confirmed this payment yet. The receipt is issued after confirmation. Don't collect cash again.", BannerTone.Warning)
                Spacer(Modifier.height(16.dp))
            }
            CollectionStatus.FAILED -> {
                Banner(item.failureReason ?: "The payment failed and the amount was reversed.", BannerTone.Error)
                Spacer(Modifier.height(16.dp))
            }
            CollectionStatus.SUCCESS -> Unit
        }
        ReceiptCard(item)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun StatusHero(item: BillCollection) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.4f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "hero")
    val (color, tint, icon, title) = when (item.status) {
        CollectionStatus.SUCCESS -> Quad(SxColors.Success, SxColors.SuccessTint, Icons.Rounded.Check, "Payment successful")
        CollectionStatus.PENDING -> Quad(SxColors.Orange, SxColors.OrangeTint, Icons.Rounded.HourglassTop, "Awaiting BBPS confirmation")
        CollectionStatus.FAILED -> Quad(SxColors.Error, SxColors.ErrorTint, Icons.Rounded.Close, "Payment failed")
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp).scale(scale).clip(CircleShape).background(tint)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp).clip(CircleShape).background(color)) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = SxColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(formatInr(item.amountPaise), style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp), color = SxColors.Ink)
        Text(formatDateTime(item.updatedAt), style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
    }
}

@Composable
private fun ReceiptCard(item: BillCollection) {
    SxCard(padding = PaddingValues(0.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().background(SxColors.MagentaTint).padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Text(
                if (item.status == CollectionStatus.SUCCESS) "BBPS payment receipt" else "Payment acknowledgement",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = SxColors.Magenta,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Bharat BillPay",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = SxColors.Magenta,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            KeyValueRow("Consumer", item.consumerName)
            KeyValueRow("Consumer ID (CAN)", item.consumerId)
            KeyValueRow("Biller", item.billerName)
            KeyValueRow("Bill number", item.billNumber)
            KeyValueRow("Payment mode", item.paymentMode)
        }
        HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            KeyValueRow("BBPS txn ID", item.bbpsRef ?: if (item.status == CollectionStatus.FAILED) "Not issued" else "Pending")
            item.utr?.let { KeyValueRow("UTR", it) }
            item.bankRefNo?.let { KeyValueRow("Bank ref", it) }
            KeyValueRow("Sujanix ref", item.txnRef)
            KeyValueRow("Agent ID", item.agentVirtualId)
            KeyValueRow("Initiated", formatDateTime(item.createdAt))
            KeyValueRow(
                "Status",
                when (item.status) {
                    CollectionStatus.SUCCESS -> "Successful"
                    CollectionStatus.PENDING -> "Pending at BBPS"
                    CollectionStatus.FAILED -> "Failed · reversed"
                },
                valueColor = when (item.status) {
                    CollectionStatus.SUCCESS -> SxColors.SuccessText
                    CollectionStatus.PENDING -> SxColors.Warning
                    CollectionStatus.FAILED -> SxColors.Error
                },
            )
            Spacer(Modifier.height(4.dp))
            KeyValueRow("Amount paid", formatInr(item.amountPaise), emphasize = true)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        Spacer(Modifier.width(1.dp))
        Text(
            "Collected by a Sujanix agent on behalf of the biller via PaySprint.",
            style = MaterialTheme.typography.bodySmall,
            color = SxColors.TextTertiary,
            textAlign = TextAlign.Center,
        )
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

fun receiptText(c: BillCollection): String = buildString {
    appendLine("Bharat BillPay — Payment receipt")
    appendLine("Electricity bill · ${c.billerName}")
    appendLine()
    appendLine("Consumer: ${c.consumerName}")
    appendLine("Consumer ID (CAN): ${c.consumerId}")
    appendLine("Bill number: ${c.billNumber}")
    appendLine("Amount paid: ${formatInr(c.amountPaise)} (${c.paymentMode})")
    appendLine("BBPS txn ID: ${c.bbpsRef ?: "Not issued"}")
    c.utr?.let { appendLine("UTR: $it") }
    c.bankRefNo?.let { appendLine("Bank ref: $it") }
    appendLine("Sujanix ref: ${c.txnRef}")
    appendLine("Date: ${formatDateTime(c.updatedAt)}")
    appendLine("Agent: ${c.agentVirtualId}")
    appendLine()
    append("Thank you for paying through a Sujanix agent.")
}
