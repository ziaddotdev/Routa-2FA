package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.otp.Base32
import com.example.core.otp.OtpAccount
import com.example.core.otp.OtpAlgorithm
import com.example.core.otp.OtpType
import com.example.core.otp.SecretValidationError
import com.example.core.otp.SecretValidationResult
import com.example.ui.theme.RoutaMonoFontFamily
import com.example.ui.theme.RoutaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntryScreen(
    existingGroups: List<String>,
    onCheckDuplicate: (issuer: String, accountName: String, secret: String) -> OtpAccount?,
    onSave: (
        issuer: String,
        accountName: String,
        secret: String,
        groupName: String,
        type: OtpType,
        algorithm: OtpAlgorithm,
        digits: Int,
        period: Int,
        counter: Long,
        isFavorite: Boolean,
        isPinned: Boolean
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var issuer by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var secretVisible by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    var otpType by remember { mutableStateOf(OtpType.TOTP) }
    var algorithm by remember { mutableStateOf(OtpAlgorithm.SHA1) }
    var digits by remember { mutableIntStateOf(6) }
    var period by remember { mutableIntStateOf(30) }
    var counterText by remember { mutableStateOf("0") }
    var isFavorite by remember { mutableStateOf(false) }
    var isPinned by remember { mutableStateOf(false) }

    var issuerError by remember { mutableStateOf<Int?>(null) }
    var secretError by remember { mutableStateOf<Int?>(null) }
    var counterError by remember { mutableStateOf<Int?>(null) }
    var duplicateMatch by remember { mutableStateOf<OtpAccount?>(null) }

    fun performSave() {
        val parsedCounter = if (otpType == OtpType.HOTP) counterText.trim().toLongOrNull() ?: 0L else 0L
        onSave(
            issuer,
            accountName,
            Base32.normalize(secret),
            groupName,
            otpType,
            algorithm,
            digits,
            period,
            parsedCounter,
            isFavorite,
            isPinned
        )
    }

    fun validateAndSubmit() {
        var valid = true
        if (issuer.isBlank()) {
            issuerError = R.string.error_issuer_required
            valid = false
        }
        when (val secretResult = Base32.validateAndDecode(secret)) {
            is SecretValidationResult.Valid -> secretError = null
            is SecretValidationResult.Invalid -> {
                secretError = when (secretResult.error) {
                    SecretValidationError.EMPTY -> R.string.error_secret_required
                    SecretValidationError.INVALID_CHARACTERS -> R.string.error_secret_invalid_chars
                    SecretValidationError.TOO_SHORT -> R.string.error_secret_too_short
                    SecretValidationError.INVALID_ENCODING -> R.string.error_secret_invalid_padding
                }
                valid = false
            }
        }
        if (otpType == OtpType.HOTP) {
            val parsed = counterText.trim().toLongOrNull()
            if (parsed == null || parsed < 0L) {
                counterError = R.string.error_counter_invalid
                valid = false
            }
        }
        if (!valid) return

        val dup = onCheckDuplicate(issuer, accountName, secret)
        if (dup != null) {
            duplicateMatch = dup
        } else {
            performSave()
        }
    }

    duplicateMatch?.let { dup ->
        AlertDialog(
            onDismissRequest = { duplicateMatch = null },
            title = { Text(stringResource(R.string.duplicate_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.duplicate_message,
                        "${dup.issuer}${if (dup.accountName.isNotBlank()) " • ${dup.accountName}" else ""}"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        duplicateMatch = null
                        performSave()
                    }
                ) {
                    Text(stringResource(R.string.duplicate_add_anyway))
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicateMatch = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.manual_entry_title)) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("manual_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = issuer,
                            onValueChange = {
                                issuer = it
                                issuerError = null
                            },
                            label = { Text(stringResource(R.string.field_issuer)) },
                            placeholder = { Text(stringResource(R.string.field_issuer_hint)) },
                            isError = issuerError != null,
                            supportingText = issuerError?.let { { Text(stringResource(it)) } },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_issuer_input")
                        )

                        OutlinedTextField(
                            value = accountName,
                            onValueChange = { accountName = it },
                            label = { Text(stringResource(R.string.field_account)) },
                            placeholder = { Text(stringResource(R.string.field_account_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_account_input")
                        )

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = secret,
                                onValueChange = {
                                    secret = it
                                    secretError = null
                                },
                                label = { Text(stringResource(R.string.field_secret)) },
                                placeholder = { Text(stringResource(R.string.field_secret_hint)) },
                                isError = secretError != null,
                                supportingText = secretError?.let { { Text(stringResource(it)) } },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = RoutaMonoFontFamily
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                visualTransformation = if (secretVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    keyboardType = KeyboardType.Ascii,
                                    autoCorrectEnabled = false
                                ),
                                trailingIcon = {
                                    IconButton(onClick = { secretVisible = !secretVisible }) {
                                        Icon(
                                            imageVector = if (secretVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = stringResource(
                                                if (secretVisible) R.string.hide_secret else R.string.show_secret
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_secret_input")
                            )
                        }

                        OutlinedTextField(
                            value = groupName,
                            onValueChange = { groupName = it },
                            label = { Text(stringResource(R.string.field_group)) },
                            placeholder = { Text(stringResource(R.string.field_group_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_group_input")
                        )

                        if (existingGroups.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(existingGroups, key = { it }) { g ->
                                    FilterChip(
                                        selected = groupName.equals(g, ignoreCase = true),
                                        onClick = { groupName = g },
                                        label = { Text(g) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Token Configuration Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.advanced_options),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.field_type),
                                style = MaterialTheme.typography.labelLarge
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                OtpType.entries.forEachIndexed { index, type ->
                                    SegmentedButton(
                                        selected = otpType == type,
                                        onClick = { otpType = type },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = OtpType.entries.size
                                        )
                                    ) {
                                        Text(type.name)
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.field_algorithm),
                                style = MaterialTheme.typography.labelLarge
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                OtpAlgorithm.entries.forEachIndexed { index, algo ->
                                    SegmentedButton(
                                        selected = algorithm == algo,
                                        onClick = { algorithm = algo },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = OtpAlgorithm.entries.size
                                        )
                                    ) {
                                        Text(algo.label)
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.field_digits),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(6, 8).forEach { count ->
                                    FilterChip(
                                        selected = digits == count,
                                        onClick = { digits = count },
                                        label = { Text(stringResource(R.string.digits_value, count)) },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = otpType == OtpType.TOTP) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.field_period),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(30, 60).forEach { sec ->
                                        FilterChip(
                                            selected = period == sec,
                                            onClick = { period = sec },
                                            label = { Text(stringResource(R.string.period_value, sec)) },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = otpType == OtpType.HOTP) {
                            OutlinedTextField(
                                value = counterText,
                                onValueChange = {
                                    counterText = it
                                    counterError = null
                                },
                                label = { Text(stringResource(R.string.field_counter)) },
                                isError = counterError != null,
                                supportingText = counterError?.let { { Text(stringResource(it)) } },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_counter_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.field_pin_toggle),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.field_favorite_toggle),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(checked = isFavorite, onCheckedChange = { isFavorite = it })
                        }
                    }
                }

                Button(
                    onClick = ::validateAndSubmit,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_save_account_button")
                ) {
                    Text(
                        text = stringResource(R.string.save_account),
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ManualEntryScreenPreview() {
    RoutaTheme {
        ManualEntryScreen(
            existingGroups = listOf("Work", "Personal"),
            onCheckDuplicate = { _, _, _ -> null },
            onSave = { _, _, _, _, _, _, _, _, _, _, _ -> },
            onBack = {}
        )
    }
}
