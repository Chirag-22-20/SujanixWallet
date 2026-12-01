package com.sujanix.wallet.ui.screens.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.data.model.AgentType
import com.sujanix.wallet.ui.components.FieldLabel
import com.sujanix.wallet.ui.components.FieldSpacer
import com.sujanix.wallet.ui.components.FormScaffold
import com.sujanix.wallet.ui.components.HelperText
import com.sujanix.wallet.ui.components.PrimaryButton
import com.sujanix.wallet.ui.components.ScreenTitle
import com.sujanix.wallet.ui.components.StepHeader
import com.sujanix.wallet.ui.components.SxTextField
import com.sujanix.wallet.ui.components.sxFieldColors
import com.sujanix.wallet.ui.theme.SxColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun RegisterDetailsScreen(vm: RegistrationViewModel, onBack: () -> Unit, onContinue: () -> Unit) {
    val d = vm.draft
    val e = vm.errors
    var showDob by rememberSaveable { mutableStateOf(false) }

    FormScaffold(
        header = { StepHeader(1, 3, onBack) },
        bottom = { PrimaryButton("Continue", onClick = { if (vm.validateDetails()) onContinue() }) },
    ) {
        Spacer(Modifier.height(10.dp))
        ScreenTitle("Tell us about yourself", "Use your name exactly as it appears on your Aadhaar.")
        Spacer(Modifier.height(26.dp))

        SxTextField(
            value = d.fullName,
            onValueChange = { v -> vm.update { copy(fullName = v.take(60)) } },
            label = "Full name",
            placeholder = "As on Aadhaar",
            error = e[RegistrationViewModel.F_NAME],
            capitalization = KeyboardCapitalization.Words,
        )
        FieldSpacer()

        FieldLabel("Mobile number")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 58.dp, height = 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SxColors.Background)
                    .border(1.dp, SxColors.Border, RoundedCornerShape(12.dp)),
            ) {
                Text("+91", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp), color = SxColors.TextSecondary)
            }
            OutlinedTextField(
                value = d.mobile,
                visualTransformation = MobileTransformation,
                onValueChange = { v -> vm.update { copy(mobile = v.filter(Char::isDigit).take(10)) } },
                placeholder = { Text("98450 12345", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = SxColors.Ink),
                isError = e[RegistrationViewModel.F_MOBILE] != null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = sxFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f),
            )
        }
        val mobileError = e[RegistrationViewModel.F_MOBILE]
        if (mobileError != null) {
            HelperText(mobileError, SxColors.Error)
        } else {
            HelperText("We'll send a one-time password to verify this number.", SxColors.TextSecondary)
        }
        FieldSpacer()

        SxTextField(
            value = d.email,
            onValueChange = { v -> vm.update { copy(email = v.trim().take(80)) } },
            label = "Email",
            optional = true,
            placeholder = "name@example.com",
            error = e[RegistrationViewModel.F_EMAIL],
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Done,
        )
        FieldSpacer()

        FieldLabel("Date of birth")
        DobField(
            value = d.dob,
            error = e[RegistrationViewModel.F_DOB] != null,
            onClick = { showDob = true },
        )
        e[RegistrationViewModel.F_DOB]?.let { HelperText(it, SxColors.Error) }
        FieldSpacer()

        FieldLabel("Agent type")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AgentType.entries.forEach { type ->
                ChoiceCard(
                    text = type.label,
                    selected = d.agentType == type,
                    onClick = { vm.update { copy(agentType = type) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDob) {
        DobPickerDialog(
            initial = d.dob,
            onDismiss = { showDob = false },
            onPicked = { picked ->
                vm.update { copy(dob = picked) }
                showDob = false
            },
        )
    }
}

/** Shows "98450 12345" while keeping the stored value as plain digits (cursor-safe). */
val MobileTransformation = VisualTransformation { text ->
    val raw = text.text
    val out = if (raw.length > 5) raw.take(5) + " " + raw.drop(5) else raw
    TransformedText(
        AnnotatedString(out),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = if (offset > 5) offset + 1 else offset
            override fun transformedToOriginal(offset: Int) = (if (offset > 5) offset - 1 else offset).coerceAtMost(raw.length)
        },
    )
}

@Composable
private fun DobField(value: String, error: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = value.replace("/", " / "),
        onValueChange = {},
        readOnly = true,
        placeholder = { Text("DD / MM / YYYY", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = SxColors.Ink),
        isError = error,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = sxFieldColors(),
        interactionSource = interaction,
        trailingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = "Pick date", tint = SxColors.TextSecondary) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DobPickerDialog(initial: String, onDismiss: () -> Unit, onPicked: (String) -> Unit) {
    val latest = LocalDate.now().minusYears(18)
    val initialDate = Validators.parseDob(initial) ?: latest.minusYears(12)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        yearRange = (latest.year - 62)..latest.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(latest)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onPicked(date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    } ?: onDismiss()
                },
            ) { Text("Done", color = SxColors.Magenta, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = SxColors.TextSecondary) } },
        colors = DatePickerDefaults.colors(containerColor = Color.White),
    ) {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                containerColor = Color.White,
                selectedDayContainerColor = SxColors.Magenta,
                todayDateBorderColor = SxColors.Magenta,
                todayContentColor = SxColors.Magenta,
                selectedYearContainerColor = SxColors.Magenta,
            ),
        )
    }
}

@Composable
fun ChoiceCard(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val border by animateColorAsState(if (selected) SxColors.Magenta else SxColors.Border, label = "choiceBorder")
    val bg by animateColorAsState(if (selected) SxColors.MagentaTint else Color.White, label = "choiceBg")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
            color = if (selected) SxColors.Magenta else SxColors.Ink,
        )
    }
}
