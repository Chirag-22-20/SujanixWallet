package com.sujanix.wallet.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.BillCollection
import com.sujanix.wallet.data.model.CollectionStatus
import com.sujanix.wallet.data.model.LedgerEntry
import com.sujanix.wallet.data.model.LedgerType
import com.sujanix.wallet.ui.theme.SxColors

/** The dark agent wallet card from the Home design. */
@Composable
fun AgentWalletCard(
    virtualId: String,
    balancePaise: Long,
    updatedAt: Long,
    onAddFunds: () -> Unit,
    onStatement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SxColors.InkCard)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Agent wallet · $virtualId",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = SxColors.OnDarkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(updatedLabel(updatedAt), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = SxColors.OnDarkMuted, maxLines = 1)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = hidden to balancePaise,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "balance",
                modifier = Modifier.weight(1f, fill = false),
            ) { (isHidden, paise) ->
                Text(
                    if (isHidden) "₹ ••••••" else formatInr(paise),
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, letterSpacing = (-0.5).sp),
                    color = Color.White,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (hidden) "Show balance" else "Hide balance",
                tint = SxColors.OnDarkMuted,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { hidden = !hidden }
                    .padding(6.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton(
                text = "Add funds",
                onClick = onAddFunds,
                container = SxColors.Orange,
                content = SxColors.Ink,
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = "Statement",
                onClick = onStatement,
                contentColor = Color.White,
                borderColor = SxColors.InkCardBorder,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** "Collect electricity bill" call-to-action from the Home design. */
@Composable
fun CollectBillCta(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val alpha by animateFloatAsState(if (enabled) 1f else 0.55f, label = "ctaAlpha")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SxColors.Magenta.copy(alpha = alpha))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(SxColors.MagentaDeep),
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("Collect electricity bill", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1)
            Text(
                "Enter Consumer ID or scan the bill",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

data class StatusStyle(val label: String, val color: Color)

fun collectionStatusStyle(c: BillCollection): StatusStyle = when (c.status) {
    CollectionStatus.SUCCESS -> StatusStyle(if (c.receiptSent) "Paid · receipt sent" else "Paid", SxColors.SuccessText)
    CollectionStatus.PENDING -> StatusStyle("Awaiting BBPS", SxColors.Warning)
    CollectionStatus.FAILED -> StatusStyle("Failed · reversed", SxColors.Error)
}

@Composable
fun CollectionRow(item: BillCollection, onClick: () -> Unit, showDate: Boolean = false) {
    val status = collectionStatusStyle(item)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.consumerName, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = SxColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(
                "CAN ${item.consumerId} · " + if (showDate) formatDateTime(item.createdAt) else formatTime(item.createdAt),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                color = SxColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(formatInrShort(item.amountPaise), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = SxColors.Ink)
            Spacer(Modifier.height(3.dp))
            Text(status.label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = status.color)
        }
    }
}

@Composable
fun CollectionList(items: List<BillCollection>, onClick: (BillCollection) -> Unit, showDate: Boolean = false) {
    SxCard(padding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        items.forEachIndexed { i, item ->
            CollectionRow(item, onClick = { onClick(item) }, showDate = showDate)
            if (i != items.lastIndex) HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)
        }
    }
}

@Composable
fun LedgerRow(entry: LedgerEntry, modifier: Modifier = Modifier) {
    val (icon, tint, bg, sign) = when (entry.type) {
        LedgerType.CREDIT -> Quad(Icons.Rounded.ArrowDownward, SxColors.SuccessText, SxColors.SuccessTint, "+")
        LedgerType.DEBIT -> Quad(Icons.Rounded.ArrowUpward, SxColors.Magenta, SxColors.MagentaTint, "−")
        LedgerType.REVERSAL -> Quad(Icons.Rounded.Replay, SxColors.OrangeText, SxColors.OrangeTint, "+")
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        IconBadge(icon, tint, bg, size = 40.dp, iconSize = 20.dp, radius = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${entry.subtitle} · ${formatTime(entry.createdAt)}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SxColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(entry.ref, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = SxColors.TextTertiary)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                sign + formatInrShort(entry.amountPaise),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = if (entry.type == LedgerType.DEBIT) SxColors.Ink else SxColors.SuccessText,
            )
            Text("Bal ${formatInrShort(entry.balanceAfterPaise)}", style = MaterialTheme.typography.bodySmall, color = SxColors.TextTertiary)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = SxColors.Ink, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextAction(action, onAction)
    }
}
