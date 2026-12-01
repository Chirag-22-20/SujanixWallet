package com.sujanix.wallet.ui.screens.collect

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.ui.components.Banner
import com.sujanix.wallet.ui.components.BannerTone
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SecondaryButton
import com.sujanix.wallet.ui.components.formatInr
import com.sujanix.wallet.ui.theme.SxColors

@Composable
fun ProcessingScreen(vm: CollectViewModel, onDone: (collectionId: String) -> Unit, onBackToBill: () -> Unit) {
    val bill = vm.bill ?: run {
        LaunchedEffect(Unit) { onBackToBill() }
        return
    }
    val failed = vm.payError != null

    BackHandler(enabled = !failed) { /* Payment in progress: don't allow leaving mid-transaction. */ }
    LaunchedEffect(Unit) { vm.pay() }
    LaunchedEffect(vm.payResult) { vm.payResult?.let { onDone(it.id) } }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(1f, 1.12f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "scale")

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.6f))
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(112.dp)
                    .scale(if (failed) 1f else scale)
                    .clip(CircleShape)
                    .background(if (failed) SxColors.ErrorTint else SxColors.MagentaTint),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(76.dp).clip(CircleShape).background(if (failed) SxColors.Error else SxColors.Magenta),
            ) {
                Icon(if (failed) Icons.Rounded.Close else Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(
            if (failed) "Payment not completed" else "Processing payment",
            style = MaterialTheme.typography.headlineSmall,
            color = SxColors.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "${formatInr(bill.amountPaise)} · ${bill.consumerName}",
            style = MaterialTheme.typography.bodyLarge,
            color = SxColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Column(Modifier.fillMaxWidth()) {
            val steps = listOf(
                "Validating agent & BBPS wallets",
                "Debiting wallets via PaySprint",
                "Awaiting BBPS confirmation",
            )
            steps.forEachIndexed { i, label ->
                StepRow(label, state = when {
                    failed && vm.payStage == i -> StepState.Failed
                    vm.payStage > i -> StepState.Done
                    vm.payStage == i -> StepState.Active
                    else -> StepState.Waiting
                })
            }
        }
        Spacer(Modifier.weight(1f))
        if (failed) {
            Banner(vm.payError ?: "", BannerTone.Error)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Try again", onClick = vm::pay)
            Spacer(Modifier.height(10.dp))
            SecondaryButton("Back to bill", onClick = onBackToBill)
        } else {
            Text(
                "Keep the app open. The receipt is issued only after BBPS confirms.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = SxColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

private enum class StepState { Waiting, Active, Done, Failed }

@Composable
private fun StepRow(label: String, state: StepState) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 9.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) {
            when (state) {
                StepState.Done -> Box(Modifier.size(26.dp).clip(CircleShape).background(SxColors.Success), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                StepState.Active -> CircularProgressIndicator(color = SxColors.Magenta, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                StepState.Failed -> Box(Modifier.size(26.dp).clip(CircleShape).background(SxColors.Error), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                StepState.Waiting -> Box(Modifier.size(22.dp).border(2.dp, SxColors.Border, CircleShape))
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = if (state == StepState.Waiting) SxColors.TextTertiary else SxColors.Ink,
        )
    }
}
