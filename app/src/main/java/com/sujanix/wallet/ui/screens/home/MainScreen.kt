package com.sujanix.wallet.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.ui.screens.history.HistoryTab
import com.sujanix.wallet.ui.screens.profile.ProfileTab
import com.sujanix.wallet.ui.screens.wallet.WalletTab
import com.sujanix.wallet.ui.theme.SxColors

enum class MainTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Home("Home", Icons.Outlined.Home, Icons.Rounded.Home),
    Wallet("Wallet", Icons.Outlined.CreditCard, Icons.Rounded.CreditCard),
    History("History", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Rounded.ReceiptLong),
    Profile("Profile", Icons.Outlined.Person, Icons.Rounded.Person),
}

data class MainActions(
    val collectBill: () -> Unit,
    val addFunds: () -> Unit,
    val statement: () -> Unit,
    val openReceipt: (String) -> Unit,
    val changeMpin: () -> Unit,
    val lock: () -> Unit,
    val signedOut: () -> Unit,
)

@Composable
fun MainScreen(actions: MainActions) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    BackHandler(enabled = tab != MainTab.Home) { tab = MainTab.Home }

    Column(Modifier.fillMaxSize().background(SxColors.Background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "tab",
            ) { current ->
                when (current) {
                    MainTab.Home -> HomeTab(actions, onSeeAll = { tab = MainTab.History }, onProfile = { tab = MainTab.Profile })
                    MainTab.Wallet -> WalletTab(actions)
                    MainTab.History -> HistoryTab(actions)
                    MainTab.Profile -> ProfileTab(actions)
                }
            }
        }
        HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.dp)
        NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
            MainTab.entries.forEach { item ->
                val selected = item == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = { tab = item },
                    icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                    label = {
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = SxColors.Magenta,
                        selectedTextColor = SxColors.Magenta,
                        unselectedIconColor = SxColors.TextSecondary,
                        unselectedTextColor = SxColors.TextSecondary,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}
