package com.sujanix.wallet.ui.screens.onboarding

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.ui.components.FieldLabel
import com.sujanix.wallet.ui.components.FieldSpacer
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.HelperText
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenTitle
import com.sujanix.wallet.ui.components.StepHeader
import com.sujanix.wallet.ui.components.SxTextField
import com.sujanix.wallet.ui.components.dashedBorder
import com.sujanix.wallet.ui.components.sxFieldColors
import com.sujanix.wallet.ui.theme.SxColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterKycScreen(vm: RegistrationViewModel, onBack: () -> Unit, onOtpSent: () -> Unit) {
    val d = vm.draft
    val e = vm.errors
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var aadhaarFocused by remember { mutableStateOf(false) }
    var divisionOpen by rememberSaveable { mutableStateOf(false) }

    val pickAadhaar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.update { copy(aadhaarDocUri = uri.toString()) }
    }
    val takeSelfie = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) vm.update { copy(hasSelfie = true) }
    }

    FormScaffold(
        header = { StepHeader(2, 3, onBack) },
        bottom = {
            vm.sendError?.let {
                HelperText(it, SxColors.Error)
                Spacer(Modifier.height(8.dp))
            }
            PrimaryButton(
                "Continue",
                loading = vm.otp.sending,
                onClick = { if (vm.validateKyc()) vm.sendOtp(onOtpSent) },
            )
        },
    ) {
        Spacer(Modifier.height(10.dp))
        ScreenTitle("Verify identity & area", "Needed for BBPS agent onboarding. Your details are encrypted.")
        Spacer(Modifier.height(26.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SxTextField(
                value = d.aadhaar,
                onValueChange = { v -> vm.update { copy(aadhaar = v.filter(Char::isDigit).take(12)) } },
                label = "Aadhaar number",
                placeholder = "0000 0000 0000",
                error = e[RegistrationViewModel.F_AADHAAR],
                keyboardType = KeyboardType.NumberPassword,
                visualTransformation = AadhaarTransformation(masked = !aadhaarFocused),
                modifier = Modifier.weight(1.15f).onFocusChanged { aadhaarFocused = it.hasFocus },
            )
            SxTextField(
                value = d.pan,
                onValueChange = { v -> vm.update { copy(pan = v.uppercase().filter(Char::isLetterOrDigit).take(10)) } },
                label = "PAN",
                placeholder = "ABCDE1234F",
                error = e[RegistrationViewModel.F_PAN],
                capitalization = KeyboardCapitalization.Characters,
                modifier = Modifier.weight(1f),
            )
        }
        FieldSpacer()

        FieldLabel("Service division")
        ExposedDropdownMenuBox(expanded = divisionOpen, onExpandedChange = { divisionOpen = it }) {
            OutlinedTextField(
                value = d.division,
                onValueChange = {},
                readOnly = true,
                placeholder = { Text("Select division", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = SxColors.Ink),
                isError = e[RegistrationViewModel.F_DIVISION] != null,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = divisionOpen) },
                shape = RoundedCornerShape(12.dp),
                colors = sxFieldColors(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = divisionOpen,
                onDismissRequest = { divisionOpen = false },
                containerColor = Color.White,
            ) {
                vm.divisions.forEach { division ->
                    DropdownMenuItem(
                        text = { Text(division, style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            vm.update { copy(division = division) }
                            divisionOpen = false
                        },
                    )
                }
            }
        }
        e[RegistrationViewModel.F_DIVISION]?.let { HelperText(it, SxColors.Error) }
        FieldSpacer()

        SxTextField(
            value = d.address,
            onValueChange = { v -> vm.update { copy(address = v.take(160)) } },
            label = "Residential address",
            placeholder = "House no., street, area, city, PIN",
            error = e[RegistrationViewModel.F_ADDRESS],
            singleLine = false,
            minLines = 1,
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        )
        FieldSpacer()

        FieldLabel("Documents")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DocumentTile(
                done = d.aadhaarDocUri != null,
                doneText = "Aadhaar uploaded",
                todoText = "Upload Aadhaar",
                todoIcon = Icons.Outlined.FileUpload,
                onClick = { pickAadhaar.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f),
            )
            DocumentTile(
                done = d.hasSelfie,
                doneText = "Selfie added",
                todoText = "Take a selfie",
                todoIcon = Icons.Outlined.CameraAlt,
                onClick = {
                    try {
                        takeSelfie.launch(null)
                    } catch (_: ActivityNotFoundException) {
                        scope.launch { snackbar.showSnackbar("No camera app found on this device") }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
        e[RegistrationViewModel.F_DOCS]?.let { HelperText(it, SxColors.Error) }
        Spacer(Modifier.height(18.dp))

        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { vm.update { copy(consent = !consent) } }
                .padding(vertical = 2.dp),
        ) {
            Checkbox(
                checked = d.consent,
                onCheckedChange = { c -> vm.update { copy(consent = c) } },
                colors = CheckboxDefaults.colors(
                    checkedColor = SxColors.Magenta,
                    uncheckedColor = if (e[RegistrationViewModel.F_CONSENT] != null) SxColors.Error else SxColors.Border,
                ),
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "I consent to Aadhaar-based eKYC for agent onboarding.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
                color = SxColors.TextSecondary,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        e[RegistrationViewModel.F_CONSENT]?.let { HelperText(it, SxColors.Error) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DocumentTile(
    done: Boolean,
    doneText: String,
    todoText: String,
    todoIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    AnimatedContent(targetState = done, label = "doc", modifier = modifier) { isDone ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .clip(shape)
                .then(
                    if (isDone) {
                        Modifier.background(SxColors.MagentaTint).border(1.5.dp, SxColors.Magenta, shape)
                    } else {
                        Modifier.background(Color.White).dashedBorder(SxColors.TextTertiary, 14.dp)
                    },
                )
                .clickable(onClick = onClick)
                .padding(10.dp),
        ) {
            Icon(
                if (isDone) Icons.Outlined.CheckCircle else todoIcon,
                contentDescription = null,
                tint = if (isDone) SxColors.Magenta else SxColors.Ink,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (isDone) doneText else todoText,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = if (isDone) SxColors.Magenta else SxColors.Ink,
            )
        }
    }
}

/** Groups Aadhaar digits as "1234 5678 9012" and masks the first 8 when the field isn't focused. */
private class AadhaarTransformation(private val masked: Boolean) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val out = StringBuilder()
        raw.forEachIndexed { i, c ->
            if (i > 0 && i % 4 == 0) out.append(' ')
            out.append(if (masked && raw.length == 12 && i < 8) 'X' else c)
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset + (if (offset > 0) (offset - 1) / 4 else 0)
            override fun transformedToOriginal(offset: Int): Int = (offset - offset / 5).coerceIn(0, raw.length)
        }
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}
