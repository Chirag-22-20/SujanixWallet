package com.sujanix.wallet.ui.screens.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.CollectionStatus
import com.sujanix.wallet.ui.components.CollectionList
import com.sujanix.wallet.ui.components.EmptyState
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.dayLabel
import com.sujanix.wallet.ui.components.formatInrShort
import com.sujanix.wallet.ui.components.sxFieldColors
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.screens.home.MainActions
import com.sujanix.wallet.ui.theme.SxColors

private enum class HistoryFilter(val label: String, val status: CollectionStatus?) {
    All("All", null), Paid("Paid", CollectionStatus.SUCCESS), Pending("Pending", CollectionStatus.PENDING), Failed("Failed", CollectionStatus.FAILED)
}

@Composable
fun HistoryTab(actions: MainActions) {
    val container = appContainer()
    val collections by container.billRepository.collections.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.All) }

    val filtered = remember(collections, query, filter) {
        val q = query.trim().lowercase()
        collections.filter { c ->
            (filter.status == null || c.status == filter.status) &&
                (q.isEmpty() || c.consumerName.lowercase().contains(q) || c.consumerId.contains(q) || c.txnRef.lowercase().contains(q))
        }
    }
    val groups = remember(filtered) { filtered.groupBy { dayLabel(it.createdAt) }.toList() }
    val total = filtered.filter { it.status != CollectionStatus.FAILED }.sumOf { it.amountPaise }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(horizontal = ScreenPadding)) {
            Spacer(Modifier.height(20.dp))
            Text("History", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = SxColors.Ink)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(40) },
                placeholder = { Text("Search name, CAN or reference", style = MaterialTheme.typography.bodyLarge) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SxColors.TextSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = SxColors.TextSecondary) }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = sxFieldColors(),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = SxColors.Ink),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        ) {
            HistoryFilter.entries.forEach { f ->
                val count = if (f.status == null) collections.size else collections.count { it.status == f.status }
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text("${f.label} · $count", style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp)) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White,
                        labelColor = SxColors.Ink,
                        selectedContainerColor = SxColors.Magenta,
                        selectedLabelColor = Color.White,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = filter == f,
                        borderColor = SxColors.Border,
                        selectedBorderColor = SxColors.Magenta,
                    ),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    SxCard {
                        EmptyState(
                            Icons.AutoMirrored.Outlined.ReceiptLong,
                            if (collections.isEmpty()) "No collections yet" else "Nothing matches",
                            if (collections.isEmpty()) "Every bill you collect is recorded here with its BBPS reference." else "Try a different search or filter.",
                        )
                    }
                }
            } else {
                item {
                    Text(
                        "${filtered.size} transaction${if (filtered.size == 1) "" else "s"} · ${formatInrShort(total)} collected",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SxColors.TextSecondary,
                    )
                }
                items(groups, key = { it.first }) { (day, list) ->
                    Column {
                        Text(day, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                        CollectionList(list, onClick = { actions.openReceipt(it.id) })
                    }
                }
            }
        }
    }
}
