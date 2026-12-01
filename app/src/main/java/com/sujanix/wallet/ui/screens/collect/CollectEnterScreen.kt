package com.sujanix.wallet.ui.screens.collect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.sujanix.wallet.ui.components.Banner
import com.sujanix.wallet.ui.components.BannerTone
import com.sujanix.wallet.ui.components.FieldLabel
import com.sujanix.wallet.ui.components.FieldSpacer
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenTitle
import com.sujanix.wallet.ui.components.SxTextField
import com.sujanix.wallet.ui.components.TopBar
import com.sujanix.wallet.ui.components.sxFieldColors
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectEnterScreen(vm: CollectViewModel, onBack: () -> Unit, onBillFetched: () -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val demoMode = appContainer().demoMode
    var billerOpen by rememberSaveable { mutableStateOf(false) }
    val recent = remember { vm.recentConsumers }

    val scan = {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { barcode ->
                val ok = vm.onScanned(barcode.rawValue.orEmpty())
                if (!ok) scope.launch { snackbar.showSnackbar("Couldn't find a ${vm.biller.consumerIdLabel} in that code") }
            }
            .addOnFailureListener {
                scope.launch { snackbar.showSnackbar("Scanner unavailable right now. Enter the ID manually.") }
            }
        Unit
    }

    FormScaffold(
        header = { TopBar("Collect bill", onBack = onBack, modifier = Modifier.padding(top = 8.dp)) },
        bottom = { PrimaryButton("Fetch bill", onClick = { vm.fetch(onBillFetched) }, loading = vm.fetching) },
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenTitle("Find the consumer's bill", "Enter the Consumer ID (CAN) from the electricity bill, or scan the barcode on it.")
        Spacer(Modifier.height(24.dp))

        FieldLabel("Electricity board")
        ExposedDropdownMenuBox(expanded = billerOpen, onExpandedChange = { billerOpen = it }) {
            OutlinedTextField(
                value = "${vm.biller.shortName} · ${vm.biller.region}",
                onValueChange = {},
                readOnly = true,
                supportingText = { Text(vm.biller.name, style = MaterialTheme.typography.bodySmall, color = SxColors.TextSecondary) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = SxColors.Ink),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = billerOpen) },
                shape = RoundedCornerShape(12.dp),
                colors = sxFieldColors(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = billerOpen, onDismissRequest = { billerOpen = false }, containerColor = Color.White) {
                vm.billers.forEach { b ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(b.shortName, style = MaterialTheme.typography.titleSmall)
                                Text(b.name, style = MaterialTheme.typography.bodySmall, color = SxColors.TextSecondary)
                            }
                        },
                        onClick = {
                            vm.selectBiller(b.id)
                            billerOpen = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        SxTextField(
            value = vm.consumerId,
            onValueChange = vm::onConsumerId,
            label = "Consumer ID / CAN",
            placeholder = vm.biller.consumerIdHint,
            helper = "${vm.biller.consumerIdLabel} · ${vm.biller.minLength}–${vm.biller.maxLength} digits",
            error = vm.fetchError,
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Search,
            keyboardActions = KeyboardActions(onSearch = { vm.fetch(onBillFetched) }),
            trailing = {
                IconButton(onClick = scan) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Scan bill", tint = SxColors.Magenta)
                }
            },
        )
        vm.fetchInfo?.let {
            Spacer(Modifier.height(14.dp))
            Banner(it, BannerTone.Success)
        }

        if (recent.isNotEmpty()) {
            FieldSpacer()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = SxColors.TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Recent consumers", style = MaterialTheme.typography.titleSmall, color = SxColors.TextSecondary)
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { r ->
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, SxColors.Border, RoundedCornerShape(12.dp))
                            .clickable(enabled = !vm.fetching) { vm.fetchRecent(r, onBillFetched) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(r.name, style = MaterialTheme.typography.titleSmall, color = SxColors.Ink)
                        Text(r.consumerId, style = MaterialTheme.typography.bodySmall, color = SxColors.TextSecondary)
                    }
                }
            }
        }

        if (demoMode) {
            FieldSpacer()
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SxColors.Background)
                    .padding(14.dp),
            ) {
                Icon(Icons.Outlined.Science, contentDescription = null, tint = SxColors.TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Demo mode: any 7–12 digit ID returns a bill. IDs ending 000 have no dues, ending 7 stay pending at BBPS, ending 13 fail and reverse, starting 9999 simulate a biller outage.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                    color = SxColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
