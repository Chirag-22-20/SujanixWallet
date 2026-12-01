package com.sujanix.wallet.ui.screens.profile

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PhonelinkErase
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.BuildConfig
import com.sujanix.wallet.ui.components.Avatar
import com.sujanix.wallet.ui.components.Biometrics
import com.sujanix.wallet.ui.components.IconBadge
import com.sujanix.wallet.ui.components.KeyValueRow
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.components.MpinConfirmSheet
import com.sujanix.wallet.ui.components.ScreenPadding
import com.sujanix.wallet.ui.components.SxCard
import com.sujanix.wallet.ui.components.findActivity
import com.sujanix.wallet.ui.components.formatDate
import com.sujanix.wallet.ui.navigation.appContainer
import com.sujanix.wallet.ui.screens.home.MainActions
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.launch

@Composable
fun ProfileTab(actions: MainActions) {
    val container = appContainer()
    val agent by container.authRepository.agent.collectAsState()
    val biometricEnabled by container.authRepository.biometricEnabled.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val biometricAvailable = remember { Biometrics.isAvailable(context) }
    var verifyForChange by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

    val profile = agent ?: return

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding),
    ) {
        Spacer(Modifier.height(20.dp))
        Text("Profile", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = SxColors.Ink)
        Spacer(Modifier.height(16.dp))

        SxCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(profile.initials, size = 60.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile.fullName, style = MaterialTheme.typography.titleLarge, color = SxColors.Ink)
                    Text(profile.agentType.label + " · " + profile.division, style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SxColors.Background)
                    .clickable {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Agent Virtual ID", profile.virtualId)))
                            snackbar.showSnackbar("Virtual ID copied")
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Agent Virtual ID", style = MaterialTheme.typography.bodySmall, color = SxColors.TextSecondary)
                    Text(profile.virtualId, style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp), color = SxColors.Ink)
                }
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Virtual ID", tint = SxColors.Magenta, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = SxColors.SuccessText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "${profile.kycStatus.label} · Agent since ${formatDate(profile.registeredAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SxColors.SuccessText,
                )
            }
        }

        SectionLabel("Personal details")
        SxCard(padding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
            KeyValueRow("Mobile", profile.formattedMobile)
            KeyValueRow("Email", profile.email ?: "—")
            KeyValueRow("Date of birth", profile.dob.ifBlank { "—" })
            KeyValueRow("Aadhaar", if (profile.aadhaarLast4.isBlank()) "—" else "XXXX XXXX ${profile.aadhaarLast4}")
            KeyValueRow("PAN", if (profile.pan.length < 10) "—" else profile.pan.take(2) + "•••••" + profile.pan.takeLast(3))
            KeyValueRow("Address", profile.address)
            profile.walletId?.let { KeyValueRow("Wallet ID", it) }
            profile.upiId?.let { KeyValueRow("UPI ID", it) }
            profile.virtualAccountNo?.let { KeyValueRow("Virtual account", it) }
        }

        SectionLabel("Security")
        SxCard(padding = PaddingValues(0.dp)) {
            if (biometricAvailable) {
                SettingRow(
                    icon = Icons.Outlined.Fingerprint,
                    title = "Fingerprint login",
                    subtitle = "MPIN is still required for payments",
                    trailing = {
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = { enable ->
                                val activity = context.findActivity()
                                if (enable && activity != null) {
                                    Biometrics.authenticate(
                                        activity, "Enable fingerprint login", "Confirm your fingerprint",
                                        onSuccess = { scope.launch { container.authRepository.setBiometricEnabled(true) } },
                                    )
                                } else {
                                    scope.launch { container.authRepository.setBiometricEnabled(false) }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = SxColors.Magenta, uncheckedThumbColor = SxColors.TextTertiary, uncheckedTrackColor = SxColors.Background),
                        )
                    },
                )
                Divider()
            }
            SettingRow(Icons.Outlined.Password, "Change MPIN", "Verify your current MPIN first", onClick = { verifyForChange = true })
            Divider()
            SettingRow(Icons.Outlined.Lock, "Lock app", "Require MPIN to continue", onClick = actions.lock)
        }

        SectionLabel("Support")
        SxCard(padding = PaddingValues(0.dp)) {
            SettingRow(Icons.AutoMirrored.Outlined.HelpOutline, "Help & support", "Disputes, failed payments, wallet issues", onClick = { showHelp = true })
            Divider()
            SettingRow(Icons.Outlined.Description, "Terms & privacy", "Sujanix agent terms", onClick = { showTerms = true })
        }

        SectionLabel("Device")
        SxCard(padding = PaddingValues(0.dp)) {
            SettingRow(
                Icons.Outlined.PhonelinkErase,
                "Remove account from this phone",
                "Your wallet stays safe; sign in again with OTP",
                tint = SxColors.Error,
                onClick = { confirmRemove = true },
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Sujanix Agent v${BuildConfig.VERSION_NAME} · Powered by PaySprint & BBPS",
            style = MaterialTheme.typography.bodySmall,
            color = SxColors.TextTertiary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
    }

    if (verifyForChange) {
        MpinConfirmSheet(
            title = "Enter current MPIN",
            subtitle = "Confirm it's you before setting a new MPIN.",
            onDismiss = { verifyForChange = false },
            onVerified = {
                verifyForChange = false
                actions.changeMpin()
            },
        )
    }
    if (showHelp) {
        InfoDialog(
            title = "Help & support",
            body = "Sujanix agent helpdesk\nPhone: 1800-000-0000 (9 AM – 9 PM)\nEmail: support@sujanix.example\n\nFor a failed or pending payment, keep the Sujanix transaction reference from the receipt handy.",
            onDismiss = { showHelp = false },
        )
    }
    if (showTerms) {
        InfoDialog(
            title = "Terms & privacy",
            body = "Collections are processed through the Bharat Bill Payment System via PaySprint. Receipts are issued only after BBPS confirms a payment. Your KYC data is encrypted and used only for agent onboarding and regulatory reporting.",
            onDismiss = { showTerms = false },
        )
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            containerColor = Color.White,
            title = { Text("Remove account?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "You'll need your mobile number and an OTP to sign in again. Your wallet balance stays safe with Payzark; collection history saved on this phone is cleared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SxColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch {
                        container.authRepository.signOutDevice()
                        container.session.lock()
                        actions.signedOut()
                    }
                }) { Text("Remove", color = SxColors.Error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel", color = SxColors.Ink) } },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
        color = SxColors.TextSecondary,
        modifier = Modifier.padding(top = 24.dp, bottom = 10.dp, start = 4.dp),
    )
}

@Composable
private fun Divider() = HorizontalDivider(color = SxColors.BorderSubtle, thickness = 1.5.dp)

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = SxColors.Magenta,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        IconBadge(icon, tint, if (tint == SxColors.Error) SxColors.ErrorTint else SxColors.MagentaTint, size = 40.dp, iconSize = 20.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp), color = if (tint == SxColors.Error) SxColors.Error else SxColors.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = SxColors.TextSecondary)
        }
        when {
            trailing != null -> trailing()
            onClick != null -> Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = SxColors.TextTertiary)
        }
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = SxColors.Magenta, fontWeight = FontWeight.SemiBold) } },
    )
}
