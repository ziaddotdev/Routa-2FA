package com.example.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.otp.OtpAccount
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.ClipboardSecurityHelper
import com.example.data.preferences.AppLanguage
import com.example.ui.components.DeleteAccountDialog
import com.example.ui.components.EditAccountDialog
import com.example.ui.components.ExportBackupPasswordDialog
import com.example.ui.components.ImportBackupPasswordDialog
import com.example.ui.components.ImportPreviewDialog
import com.example.ui.screens.AccountDetailScreen
import com.example.ui.screens.AddAccountScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManualEntryScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RoutaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object RoutaRoutes {
    const val HOME = "home"
    const val ADD = "add"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val MANUAL_ENTRY = "manual_entry"
    const val QR_SCANNER = "qr_scanner"
    const val DETAIL = "detail/{accountId}"
    fun detail(accountId: String): String = "detail/$accountId"
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = RoutaRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Key,
        unselectedIcon = Icons.Outlined.Key,
        testTag = "nav_home"
    ),
    TopLevelDestination(
        route = RoutaRoutes.ADD,
        labelRes = R.string.nav_add,
        selectedIcon = Icons.Filled.AddCircle,
        unselectedIcon = Icons.Outlined.AddCircleOutline,
        testTag = "nav_add"
    ),
    TopLevelDestination(
        route = RoutaRoutes.FAVORITES,
        labelRes = R.string.nav_favorites,
        selectedIcon = Icons.Filled.Star,
        unselectedIcon = Icons.Outlined.StarOutline,
        testTag = "nav_favorites"
    ),
    TopLevelDestination(
        route = RoutaRoutes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun RoutaApp(
    viewModel: RoutaViewModel,
    clipboardHelper: ClipboardSecurityHelper,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val backupDialogState by viewModel.backupDialogState.collectAsStateWithLifecycle()
    val settings = state.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopLevel = TopLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    var accountPendingEdit by remember { mutableStateOf<OtpAccount?>(null) }
    var accountPendingDelete by remember { mutableStateOf<OtpAccount?>(null) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }

    val deviceCanAuth = remember(context) { BiometricAuthHelper.canAuthenticate(context, true) }

    // SAF export launcher (zero storage permissions)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val password = pendingExportPassword
        pendingExportPassword = null
        if (uri == null || password.isNullOrEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val encryptedJson = viewModel.generateEncryptedBackup(password)
                val count = state.allAccounts.size
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(encryptedJson.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }
                snackbarHostState.showSnackbar(
                    context.getString(R.string.backup_export_success, count)
                )
            } catch (_: Exception) {
                snackbarHostState.showSnackbar(context.getString(R.string.backup_export_error))
            }
        }
    }

    // SAF import launcher (zero storage permissions)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (content.isNullOrBlank()) {
                snackbarHostState.showSnackbar(context.getString(R.string.backup_import_error))
            } else {
                viewModel.inspectImportPayload(content) {
                    scope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.backup_import_error))
                    }
                }
            }
        }
    }

    fun triggerHaptic() {
        if (settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun copyCode(item: AccountDisplayItem) {
        triggerHaptic()
        viewModel.markUsed(item.account.id)
        val clearSec = settings.clipboardClearSeconds
        clipboardHelper.copySensitiveCode(
            label = item.account.issuer,
            code = item.code,
            clearAfterSeconds = clearSec,
            scope = scope,
            onCleared = null
        )
        scope.launch {
            val message = if (clearSec > 0) {
                context.getString(R.string.code_copied_clear_snackbar, clearSec)
            } else {
                context.getString(R.string.code_copied_snackbar)
            }
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    fun startExportFlow() {
        if (state.allAccounts.isEmpty()) {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.backup_export_empty))
            }
        } else {
            viewModel.openExportBackupDialog()
        }
    }

    fun startImportFlow() {
        importLauncher.launch(arrayOf("*/*"))
    }

    fun navigateTopLevel(route: String) {
        triggerHaptic()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Apply live RTL / LTR direction cleanly when user chooses Arabic or English
    val layoutDirection = when (settings.language) {
        AppLanguage.ARABIC -> LayoutDirection.Rtl
        AppLanguage.ENGLISH -> LayoutDirection.Ltr
        AppLanguage.SYSTEM -> LocalLayoutDirection.current
    }

    RoutaTheme(
        themeMode = settings.themeMode,
        dynamicColor = settings.dynamicColor,
        accentPreset = settings.accentPreset
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (isTopLevel && !useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                TopLevelDestinations.forEach { dest ->
                                    val selected = currentDestination?.hierarchy?.any {
                                        it.route == dest.route
                                    } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isTopLevel && useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                TopLevelDestinations.forEach { dest ->
                                    val selected = currentDestination?.hierarchy?.any {
                                        it.route == dest.route
                                    } == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }

                        val animDuration = if (settings.animationsEnabled) 240 else 0

                        Box(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = RoutaRoutes.HOME,
                                enterTransition = {
                                    fadeIn(tween(animDuration)) + slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Start,
                                        tween(animDuration)
                                    ) { it / 16 }
                                },
                                exitTransition = {
                                    fadeOut(tween(animDuration))
                                },
                                popEnterTransition = {
                                    fadeIn(tween(animDuration))
                                },
                                popExitTransition = {
                                    fadeOut(tween(animDuration)) + slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.End,
                                        tween(animDuration)
                                    ) { it / 16 }
                                }
                            ) {
                                composable(RoutaRoutes.HOME) {
                                    HomeScreen(
                                        state = state,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onSelectGroup = viewModel::selectGroup,
                                        onChangeSort = viewModel::setSortOverride,
                                        onCopyCode = ::copyCode,
                                        onOpenDetails = { id ->
                                            navController.navigate(RoutaRoutes.detail(id))
                                        },
                                        onTogglePin = { acc ->
                                            triggerHaptic()
                                            viewModel.togglePin(acc.id, acc.isPinned)
                                        },
                                        onToggleFavorite = { acc ->
                                            triggerHaptic()
                                            viewModel.toggleFavorite(acc.id, acc.isFavorite)
                                        },
                                        onEditAccount = { accountPendingEdit = it },
                                        onDeleteAccount = { accountPendingDelete = it },
                                        onNextHotp = { acc ->
                                            triggerHaptic()
                                            viewModel.incrementCounter(acc.id)
                                        },
                                        onOpenAdd = { navigateTopLevel(RoutaRoutes.ADD) },
                                        onOpenQrScanner = { navController.navigate(RoutaRoutes.QR_SCANNER) },
                                        onOpenManualEntry = { navController.navigate(RoutaRoutes.MANUAL_ENTRY) },
                                        onOpenSettings = { navigateTopLevel(RoutaRoutes.SETTINGS) },
                                        onImportBackup = ::startImportFlow,
                                        onExportBackup = ::startExportFlow
                                    )
                                }

                                composable(RoutaRoutes.ADD) {
                                    AddAccountScreen(
                                        onOpenQrScanner = { navController.navigate(RoutaRoutes.QR_SCANNER) },
                                        onOpenManualEntry = { navController.navigate(RoutaRoutes.MANUAL_ENTRY) },
                                        onOpenImport = ::startImportFlow
                                    )
                                }

                                composable(RoutaRoutes.FAVORITES) {
                                    FavoritesScreen(
                                        state = state,
                                        onCopyCode = ::copyCode,
                                        onOpenDetails = { id ->
                                            navController.navigate(RoutaRoutes.detail(id))
                                        },
                                        onTogglePin = { acc ->
                                            triggerHaptic()
                                            viewModel.togglePin(acc.id, acc.isPinned)
                                        },
                                        onToggleFavorite = { acc ->
                                            triggerHaptic()
                                            viewModel.toggleFavorite(acc.id, acc.isFavorite)
                                        },
                                        onEditAccount = { accountPendingEdit = it },
                                        onDeleteAccount = { accountPendingDelete = it },
                                        onNextHotp = { acc ->
                                            triggerHaptic()
                                            viewModel.incrementCounter(acc.id)
                                        }
                                    )
                                }

                                composable(RoutaRoutes.SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        groups = state.groups,
                                        deviceCanAuthenticate = deviceCanAuth,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetDynamicColor = viewModel::setDynamicColor,
                                        onSetAccentPreset = viewModel::setAccentPreset,
                                        onSetAppLock = viewModel::setAppLockEnabled,
                                        onSetBiometric = viewModel::setBiometricEnabled,
                                        onSetLockTimeout = viewModel::setLockTimeoutSeconds,
                                        onSetHideSwitcher = viewModel::setHideCodesInBackground,
                                        onSetScreenshotProtection = viewModel::setScreenshotProtection,
                                        onSetClipboardTimeout = viewModel::setClipboardClearSeconds,
                                        onSetDuplicateDetection = viewModel::setDuplicateDetection,
                                        onSetLanguage = { lang ->
                                            viewModel.setLanguage(lang) {
                                                onLanguageSelected(lang)
                                            }
                                        },
                                        onSetHaptics = viewModel::setHapticFeedback,
                                        onSetAnimations = viewModel::setAnimationsEnabled,
                                        onSetDefaultSort = viewModel::setDefaultSort,
                                        onImportAccounts = ::startImportFlow,
                                        onExportBackup = ::startExportFlow,
                                        onRenameGroup = viewModel::renameGroup,
                                        onDeleteGroup = viewModel::deleteGroup
                                    )
                                }

                                composable(RoutaRoutes.MANUAL_ENTRY) {
                                    ManualEntryScreen(
                                        existingGroups = state.groups,
                                        onCheckDuplicate = viewModel::findDuplicate,
                                        onSave = { issuer, accountName, secret, group, type, algo, digits, period, counter, fav, pin ->
                                            viewModel.addAccount(
                                                issuer = issuer,
                                                accountName = accountName,
                                                secret = secret,
                                                groupName = group,
                                                type = type,
                                                algorithm = algo,
                                                digits = digits,
                                                period = period,
                                                counter = counter,
                                                isFavorite = fav,
                                                isPinned = pin
                                            ) {
                                                triggerHaptic()
                                                navController.popBackStack(RoutaRoutes.HOME, false)
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.account_saved),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(RoutaRoutes.QR_SCANNER) {
                                    QrScannerScreen(
                                        onCheckDuplicate = viewModel::findDuplicate,
                                        onConfirmSave = { parsed ->
                                            viewModel.addAccount(
                                                issuer = parsed.issuer,
                                                accountName = parsed.accountName,
                                                secret = parsed.secret,
                                                groupName = "",
                                                type = parsed.type,
                                                algorithm = parsed.algorithm,
                                                digits = parsed.digits,
                                                period = parsed.period,
                                                counter = parsed.counter,
                                                isFavorite = false,
                                                isPinned = false
                                            ) {
                                                triggerHaptic()
                                                navController.popBackStack(RoutaRoutes.HOME, false)
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.account_saved),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onSwitchManual = {
                                            navController.popBackStack()
                                            navController.navigate(RoutaRoutes.MANUAL_ENTRY)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = RoutaRoutes.DETAIL,
                                    arguments = listOf(navArgument("accountId") { type = NavType.StringType })
                                ) { entry ->
                                    val accountId = entry.arguments?.getString("accountId").orEmpty()
                                    val detailItem = state.allAccounts
                                        .firstOrNull { it.id == accountId }
                                        ?.let { viewModel.toDisplayItem(it, state.epochMillis) }

                                    AccountDetailScreen(
                                        item = detailItem,
                                        animationsEnabled = settings.animationsEnabled,
                                        onBack = { navController.popBackStack() },
                                        onCopyCode = ::copyCode,
                                        onTogglePin = { acc ->
                                            triggerHaptic()
                                            viewModel.togglePin(acc.id, acc.isPinned)
                                        },
                                        onToggleFavorite = { acc ->
                                            triggerHaptic()
                                            viewModel.toggleFavorite(acc.id, acc.isFavorite)
                                        },
                                        onEdit = { accountPendingEdit = it },
                                        onDelete = { accountPendingDelete = it },
                                        onNextHotp = { acc ->
                                            triggerHaptic()
                                            viewModel.incrementCounter(acc.id)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.detail_next_counter_done)
                                                )
                                            }
                                        },
                                        onResetHotpCounter = { acc ->
                                            viewModel.resetCounter(acc.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Shared Edit & Delete dialogs
                accountPendingEdit?.let { account ->
                    EditAccountDialog(
                        account = account,
                        onDismiss = { accountPendingEdit = null },
                        onSave = { issuer, name, group, fav, pin ->
                            viewModel.updateAccount(account.id, issuer, name, group, fav, pin)
                            accountPendingEdit = null
                            scope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.account_updated))
                            }
                        }
                    )
                }

                accountPendingDelete?.let { account ->
                    DeleteAccountDialog(
                        account = account,
                        onDismiss = { accountPendingDelete = null },
                        onConfirm = {
                            val wasOnDetail = currentDestination?.route == RoutaRoutes.DETAIL
                            viewModel.deleteAccount(account.id) {
                                accountPendingDelete = null
                                if (wasOnDetail) {
                                    navController.popBackStack()
                                }
                                scope.launch {
                                    snackbarHostState.showSnackbar(context.getString(R.string.account_deleted))
                                }
                            }
                        }
                    )
                }

                // Backup & Restore dialogs
                when (val dlg = backupDialogState) {
                    BackupDialogState.Idle -> Unit
                    BackupDialogState.ExportPassword -> {
                        ExportBackupPasswordDialog(
                            onDismiss = viewModel::dismissBackupDialog,
                            onConfirmPassword = { password ->
                                viewModel.dismissBackupDialog()
                                pendingExportPassword = password
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                exportLauncher.launch("routa-backup-$stamp.routa")
                            }
                        )
                    }
                    is BackupDialogState.ImportPassword -> {
                        ImportBackupPasswordDialog(
                            wrongPassword = dlg.wrongPassword,
                            onDismiss = viewModel::dismissBackupDialog,
                            onDecrypt = { password ->
                                viewModel.decryptImportPayload(dlg.rawContent, password) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(context.getString(R.string.backup_import_error))
                                    }
                                }
                            }
                        )
                    }
                    is BackupDialogState.ImportPreview -> {
                        ImportPreviewDialog(
                            accounts = dlg.accounts,
                            duplicateCount = dlg.duplicateCount,
                            isPlaintextSource = dlg.isPlaintextSource,
                            onDismiss = viewModel::dismissBackupDialog,
                            onConfirmImport = { skipDuplicates ->
                                viewModel.confirmImport(dlg.accounts, skipDuplicates) { summary ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(
                                                R.string.backup_import_success,
                                                summary.importedCount,
                                                summary.skippedCount
                                            )
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
