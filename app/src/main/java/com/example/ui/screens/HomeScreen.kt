package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.otp.OtpAccount
import com.example.data.preferences.SortOrder
import com.example.ui.AccountDisplayItem
import com.example.ui.DashboardUiState
import com.example.ui.components.AccountCard
import com.example.ui.components.RoutaWordmark
import com.example.ui.theme.RoutaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: DashboardUiState,
    onSearchChange: (String) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onChangeSort: (SortOrder) -> Unit,
    onCopyCode: (AccountDisplayItem) -> Unit,
    onOpenDetails: (String) -> Unit,
    onTogglePin: (OtpAccount) -> Unit,
    onToggleFavorite: (OtpAccount) -> Unit,
    onEditAccount: (OtpAccount) -> Unit,
    onDeleteAccount: (OtpAccount) -> Unit,
    onNextHotp: (OtpAccount) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchVisible by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var menuExpanded by remember { mutableStateOf(false) }

    val pinnedItems = remember(state.filteredItems) { state.filteredItems.filter { it.account.isPinned } }
    val regularItems = remember(state.filteredItems) { state.filteredItems.filter { !it.account.isPinned } }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                // Pure text-only Routa wordmark logo
                RoutaWordmark()
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            ),
            actions = {
                IconButton(
                    onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) onSearchChange("")
                    },
                    modifier = Modifier.testTag("home_search_button")
                ) {
                    Icon(
                        imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.action_search)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.settings_title)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("home_overflow_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.action_more_options)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_scan_qr)) },
                            leadingIcon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenQrScanner()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_manual_entry)) },
                            leadingIcon = { Icon(Icons.Outlined.Keyboard, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenManualEntry()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.sort_custom),
                                    color = if (state.activeSort == SortOrder.CUSTOM) {
                                        MaterialTheme.colorScheme.primary
                                    } else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onChangeSort(SortOrder.CUSTOM)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.sort_alphabetical),
                                    color = if (state.activeSort == SortOrder.ALPHABETICAL) {
                                        MaterialTheme.colorScheme.primary
                                    } else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onChangeSort(SortOrder.ALPHABETICAL)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.sort_recently_used),
                                    color = if (state.activeSort == SortOrder.RECENTLY_USED) {
                                        MaterialTheme.colorScheme.primary
                                    } else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onChangeSort(SortOrder.RECENTLY_USED)
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_import_backup)) },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onImportBackup()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_export_backup)) },
                            leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onExportBackup()
                            }
                        )
                    }
                }
            }
        )

        AnimatedVisibility(
            visible = searchVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("home_search_input")
            )
        }

        if (state.groups.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = state.selectedGroup == null,
                        onClick = { onSelectGroup(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
                items(state.groups, key = { it }) { group ->
                    FilterChip(
                        selected = state.selectedGroup == group,
                        onClick = { onSelectGroup(if (state.selectedGroup == group) null else group) },
                        label = { Text(group) },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.allAccounts.isEmpty() -> {
                    EmptyVaultState(
                        onAddAccount = onOpenAdd,
                        onScanQr = onOpenQrScanner,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 420.dp)
                    )
                }
                state.filteredItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 360.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.empty_search_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.empty_search_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "vault_summary_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (state.filteredItems.size == 1) {
                                        stringResource(R.string.account_count_single)
                                    } else {
                                        stringResource(R.string.accounts_count, state.filteredItems.size)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.offline_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (pinnedItems.isNotEmpty()) {
                            item(key = "pinned_header") {
                                Text(
                                    text = stringResource(R.string.section_pinned),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                )
                            }
                            items(pinnedItems, key = { it.account.id }) { item ->
                                AccountCard(
                                    item = item,
                                    animationsEnabled = state.settings.animationsEnabled,
                                    onCopy = { onCopyCode(item) },
                                    onOpenDetails = { onOpenDetails(item.account.id) },
                                    onTogglePin = { onTogglePin(item.account) },
                                    onToggleFavorite = { onToggleFavorite(item.account) },
                                    onEdit = { onEditAccount(item.account) },
                                    onDelete = { onDeleteAccount(item.account) },
                                    onNextHotp = { onNextHotp(item.account) }
                                )
                            }
                        }

                        if (regularItems.isNotEmpty() && pinnedItems.isNotEmpty()) {
                            item(key = "all_header") {
                                Text(
                                    text = stringResource(R.string.section_all_accounts),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                                )
                            }
                        }

                        items(regularItems, key = { it.account.id }) { item ->
                            AccountCard(
                                item = item,
                                animationsEnabled = state.settings.animationsEnabled,
                                onCopy = { onCopyCode(item) },
                                onOpenDetails = { onOpenDetails(item.account.id) },
                                onTogglePin = { onTogglePin(item.account) },
                                onToggleFavorite = { onToggleFavorite(item.account) },
                                onEdit = { onEditAccount(item.account) },
                                onDelete = { onDeleteAccount(item.account) },
                                onNextHotp = { onNextHotp(item.account) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultState(
    onAddAccount: () -> Unit,
    onScanQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(80.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.EnhancedEncryption,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
        Text(
            text = stringResource(R.string.empty_home_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.empty_home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onAddAccount,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_add_account_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text(stringResource(R.string.empty_home_cta))
        }
        OutlinedButton(
            onClick = onScanQr,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_scan_qr_button")
        ) {
            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text(stringResource(R.string.empty_home_scan_cta))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    RoutaTheme {
        HomeScreen(
            state = DashboardUiState(),
            onSearchChange = {},
            onSelectGroup = {},
            onChangeSort = {},
            onCopyCode = {},
            onOpenDetails = {},
            onTogglePin = {},
            onToggleFavorite = {},
            onEditAccount = {},
            onDeleteAccount = {},
            onNextHotp = {},
            onOpenAdd = {},
            onOpenQrScanner = {},
            onOpenManualEntry = {},
            onOpenSettings = {},
            onImportBackup = {},
            onExportBackup = {}
        )
    }
}
