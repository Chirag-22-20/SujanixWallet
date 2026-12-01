package com.sujanix.wallet.ui.screens.wallet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sujanix.wallet.data.model.FundingSource
import com.sujanix.wallet.data.model.LedgerEntry
import com.sujanix.wallet.data.repository.WalletRepository
import com.sujanix.wallet.ui.components.Banner
import com.sujanix.wallet.ui.components.BannerTone
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.HelperText
import com.sujanix.wallet.ui.components.IconBadge
import com.sujanix.wallet.ui.components.KeyValueRow
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.components.formatDateTime
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.components.formatInrShort
import com.sujanix.wallet.ui.components.parseRupeesToPaise
import com.sujanix.wallet.ui.navigation.sxViewModel
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.launch

class AddFundsViewModel(private val wallet: WalletRepository, suggestPaise: Long) : ViewModel() {
    var amountText by mutableStateOf(if (suggestPaise > 0) (suggestPaise / 100).toString() else "")
        private set
    var source by mutableStateOf(FundingSource.MASTER_WALLET)
    var error by mutableStateOf<String?>(null)
        private set
    var submitting by mutableStateOf(false)
        private set
    var result by mutableStateOf<LedgerEntry?>(null)
        private set

    val walletState = wallet.wallet
    val amountPaise: Long? get() = parseRupeesToPaise(amountText)

    fun onAmount(v: String) {
        val clean = v.filter { it.isDigit() || it == '.' }
        if (clean.count { it == '.' } > 1) return
        val parts = clean.split('.')
        if (parts[0].length > 6 || (parts.size > 1 && parts[1].length > 2)) return
        amountText = clean.replaceFirst(Regex("^0+(?=\\d)"), "")
        error = null
    }

    fun setQuick(rupees: Int) {
        amountText = rupees.toString()
        error = null
    }

    fun submit() {
        val paise = amountPaise
        when {
            paise == null || paise <= 0 -> { error = "Enter an amount"; return }
            paise < 100_00 -> { error = "Minimum top-up is ₹100"; return }
            paise > 2_00_000_00 -> { error = "Maximum top-up is ₹2,00,000 per transaction"; return }
        }
        submitting = true
        viewModelScope.launch {
            wallet.addFunds(paise!!, source)
                .onSuccess { result = it }
                .onFailure { error = it.message }
            submitting = false
        }
    }
}

@Composable
fun AddFundsScreen(suggestPaise: Long, onBack: () -> Unit) {
    val vm = sxViewModel { AddFundsViewModel(it.walletRepository, suggestPaise) }
    val wallet by vm.walletState.collectAsState()

    AnimatedContent(
        targetState = vm.result,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
        label = "addFunds",
    ) { result ->
        if (result != null) {
            TopUpSuccess(result, onDone = onBack)
            return@AnimatedContent
        }
        FormScaffold(
            header = { TopBar("Add funds", onBack = onBack, modifier = Modifier.padding(top = 8.dp)) },
            bottom = {
                val p = vm.amountPaise
                PrimaryButton(
                    if (p != null && p > 0) "Add ${formatInrShort(p)}" else "Add funds",
                    onClick = vm::submit,
                    loading = vm.submitting,
                )
            },
        ) {
            Text(
                "Current balance ${formatInr(wallet.agentBalancePaise)}",
                style = MaterialTheme.typography.bodyLarge,
                color = SxColors.TextSecondary,
            )
            Spacer(Modifier.height(18.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SxColors.Background)
                    .border(1.5.dp, if (vm.error != null) SxColors.Error else Color.Transparent, RoundedCornerShape(20.dp))
                    .padding(vertical = 26.dp, horizontal = 16.dp),
            ) {
                Text("Amount to add", style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("₹", style = MaterialTheme.typography.displayMedium.copy(fontSize = 40.sp), color = SxColors.Ink)
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(
                        value = vm.amountText,
                        onValueChange = vm::onAmount,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.displayMedium.copy(fontSize = 40.sp, color = SxColors.Ink, textAlign = TextAlign.Start),
                        cursorBrush = SolidColor(SxColors.Magenta),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(amountFieldWidth(vm.amountText)),
                        decorationBox = { inner ->
                            Box {
                                if (vm.amountText.isEmpty()) Text("0", style = MaterialTheme.typography.displayMedium.copy(fontSize = 40.sp), color = SxColors.TextTertiary)
                                inner()
                            }
                        },
                    )
                }
            }
            vm.error?.let { HelperText(it, SxColors.Error) }
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(500, 1000, 2000, 5000, 10000).forEach { r ->
                    val selected = vm.amountPaise == r * 100L
                    Text(
                        formatInrShort(r * 100L),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) SxColors.Magenta else SxColors.Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) SxColors.MagentaTint else Color.White)
                            .border(1.dp, if (selected) SxColors.Magenta else SxColors.Border, RoundedCornerShape(10.dp))
                            .clickable { vm.setQuick(r) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Fund from", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink)
            Spacer(Modifier.height(10.dp))
            FundingSource.entries.forEach { s ->
                val selected = vm.source == s
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) SxColors.MagentaTint else Color.White)
                        .border(1.5.dp, if (selected) SxColors.Magenta else SxColors.BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { vm.source = s }
                        .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    IconBadge(
                        if (s == FundingSource.MASTER_WALLET) Icons.Outlined.AccountBalance else Icons.Outlined.QrCode2,
                        SxColors.Magenta,
                        if (selected) Color.White else SxColors.MagentaTint,
                        size = 40.dp,
                        iconSize = 20.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp), color = SxColors.Ink)
                        Text(s.subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = SxColors.TextSecondary)
                    }
                    RadioButton(selected = selected, onClick = { vm.source = s }, colors = RadioButtonDefaults.colors(selectedColor = SxColors.Magenta))
                }
            }
            Spacer(Modifier.height(6.dp))
            Banner(
                "Top-ups move through PaySprint into your agent wallet. Every top-up gets a unique reference for reconciliation.",
                BannerTone.Info,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun amountFieldWidth(text: String) = (maxOf(text.length, 1) * 25 + 8).dp

@Composable
private fun TopUpSuccess(entry: LedgerEntry, onDone: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp).clip(CircleShape).background(SxColors.SuccessTint)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp).clip(CircleShape).background(SxColors.Success)) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("${formatInr(entry.amountPaise)} added", style = MaterialTheme.typography.headlineMedium, color = SxColors.Ink)
        Text("Your agent wallet is topped up", style = MaterialTheme.typography.bodyLarge, color = SxColors.TextSecondary)
        Spacer(Modifier.height(24.dp))
        SxCard {
            KeyValueRow("New balance", formatInr(entry.balanceAfterPaise), emphasize = true)
            KeyValueRow("Source", entry.subtitle)
            KeyValueRow("Reference", entry.ref)
            KeyValueRow("Date", formatDateTime(entry.createdAt))
        }
        Spacer(Modifier.weight(1.2f))
        PrimaryButton("Done", onClick = onDone)
        Spacer(Modifier.height(16.dp))
    }
}
