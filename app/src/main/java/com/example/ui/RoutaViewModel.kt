package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.otp.OtpAccount
import com.example.core.otp.OtpAlgorithm
import com.example.core.otp.OtpEngine
import com.example.core.otp.OtpType
import com.example.core.security.BackupCryptoManager
import com.example.core.security.ImportParseResult
import com.example.data.preferences.AccentPreset
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.data.repository.AccountRepository
import com.example.data.repository.ImportSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AccountDisplayItem(
    val account: OtpAccount,
    val code: String,
    val formattedCode: String,
    val remainingSeconds: Int,
    val progress: Float,
    val isExpiringSoon: Boolean
)

sealed interface BackupDialogState {
    data object Idle : BackupDialogState
    data object ExportPassword : BackupDialogState
    data class ImportPassword(val rawContent: String, val wrongPassword: Boolean = false) : BackupDialogState
    data class ImportPreview(
        val accounts: List<OtpAccount>,
        val duplicateCount: Int,
        val isPlaintextSource: Boolean
    ) : BackupDialogState
}

data class DashboardUiState(
    val allAccounts: List<OtpAccount> = emptyList(),
    val filteredItems: List<AccountDisplayItem> = emptyList(),
    val favoriteItems: List<AccountDisplayItem> = emptyList(),
    val groups: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedGroup: String? = null,
    val sortOverride: SortOrder? = null,
    val activeSort: SortOrder = SortOrder.CUSTOM,
    val settings: AppSettings = AppSettings(),
    val epochMillis: Long = System.currentTimeMillis()
)

class RoutaViewModel(
    private val accountRepository: AccountRepository,
    private val preferencesRepository: AppPreferencesRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedGroup = MutableStateFlow<String?>(null)
    private val _sortOverride = MutableStateFlow<SortOrder?>(null)
    private val _epochMillis = MutableStateFlow(System.currentTimeMillis())
    private val _backupDialogState = MutableStateFlow<BackupDialogState>(BackupDialogState.Idle)
    val backupDialogState: StateFlow<BackupDialogState> = _backupDialogState.asStateFlow()

    val settings: StateFlow<AppSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    private var tickerJob: Job? = null

    init {
        startClockTicker()
    }

    private fun startClockTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                _epochMillis.value = System.currentTimeMillis()
                // Smooth updates when animations enabled; power-friendly 1s tick otherwise
                delay(if (settings.value.animationsEnabled) 120L else 1000L)
            }
        }
    }

    val dashboardState: StateFlow<DashboardUiState> = combine(
        accountRepository.accounts,
        settings,
        _searchQuery,
        _selectedGroup,
        combine(_sortOverride, _epochMillis) { sort, now -> sort to now }
    ) { accounts, currentSettings, query, selectedGroup, (sortOverride, now) ->
        val activeSort = sortOverride ?: currentSettings.defaultSort
        val groups = accounts
            .map { it.groupName.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { it.lowercase() }

        val effectiveGroup = selectedGroup?.takeIf { groups.contains(it) }
        val normalizedQuery = query.trim().lowercase()

        val filteredRaw = accounts.filter { acc ->
            val matchesGroup = effectiveGroup == null || acc.groupName.equals(effectiveGroup, ignoreCase = true)
            val matchesQuery = normalizedQuery.isEmpty() ||
                acc.issuer.lowercase().contains(normalizedQuery) ||
                acc.accountName.lowercase().contains(normalizedQuery) ||
                acc.groupName.lowercase().contains(normalizedQuery)
            matchesGroup && matchesQuery
        }

        val sorted = sortAccounts(filteredRaw, activeSort)
        val displayItems = sorted.map { toDisplayItem(it, now) }
        val favorites = sortAccounts(
            accounts.filter { it.isFavorite || it.isPinned },
            activeSort
        ).map { toDisplayItem(it, now) }

        DashboardUiState(
            allAccounts = accounts,
            filteredItems = displayItems,
            favoriteItems = favorites,
            groups = groups,
            searchQuery = query,
            selectedGroup = effectiveGroup,
            sortOverride = sortOverride,
            activeSort = activeSort,
            settings = currentSettings,
            epochMillis = now
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    private fun sortAccounts(list: List<OtpAccount>, sortOrder: SortOrder): List<OtpAccount> {
        val comparator = when (sortOrder) {
            SortOrder.CUSTOM -> compareByDescending<OtpAccount> { it.isPinned }
                .thenBy { it.sortOrder }
                .thenBy { it.createdAt }
            SortOrder.ALPHABETICAL -> compareByDescending<OtpAccount> { it.isPinned }
                .thenBy { it.issuer.lowercase() }
                .thenBy { it.accountName.lowercase() }
            SortOrder.RECENTLY_USED -> compareByDescending<OtpAccount> { it.isPinned }
                .thenByDescending { it.lastUsedAt }
                .thenBy { it.issuer.lowercase() }
        }
        return list.sortedWith(comparator)
    }

    fun toDisplayItem(account: OtpAccount, nowMillis: Long): AccountDisplayItem {
        val code = OtpEngine.generateCodeSafely(account, nowMillis) ?: "------"
        val remaining = if (account.type == OtpType.TOTP) {
            OtpEngine.remainingSeconds(nowMillis, account.period)
        } else 0
        val progress = if (account.type == OtpType.TOTP) {
            OtpEngine.remainingProgress(nowMillis, account.period)
        } else 1f
        val expiring = account.type == OtpType.TOTP && remaining <= 5
        return AccountDisplayItem(
            account = account,
            code = code,
            formattedCode = if (code.all { it.isDigit() }) OtpEngine.formatCode(code) else code,
            remainingSeconds = remaining,
            progress = progress,
            isExpiringSoon = expiring
        )
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectGroup(group: String?) {
        _selectedGroup.value = group
    }

    fun setSortOverride(order: SortOrder) {
        _sortOverride.value = order
    }

    fun findDuplicate(issuer: String, accountName: String, secret: String): OtpAccount? {
        if (!settings.value.duplicateDetection) return null
        return accountRepository.findDuplicate(
            existingAccounts = dashboardState.value.allAccounts,
            issuer = issuer,
            accountName = accountName,
            secret = secret
        )
    }

    fun addAccount(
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
        isPinned: Boolean,
        onSaved: (OtpAccount) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = accountRepository.addAccount(
                issuer = issuer,
                accountName = accountName,
                secret = secret,
                groupName = groupName,
                type = type,
                algorithm = algorithm,
                digits = digits,
                period = period,
                counter = counter,
                isFavorite = isFavorite,
                isPinned = isPinned
            )
            onSaved(saved)
        }
    }

    fun updateAccount(
        id: String,
        issuer: String,
        accountName: String,
        groupName: String,
        isFavorite: Boolean,
        isPinned: Boolean
    ) {
        viewModelScope.launch {
            accountRepository.updateAccountMetadata(id, issuer, accountName, groupName, isFavorite, isPinned)
        }
    }

    fun deleteAccount(id: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            accountRepository.deleteAccount(id)
            onDone()
        }
    }

    fun toggleFavorite(id: String, current: Boolean) {
        viewModelScope.launch {
            accountRepository.toggleFavorite(id, !current)
        }
    }

    fun togglePin(id: String, current: Boolean) {
        viewModelScope.launch {
            accountRepository.togglePin(id, !current)
        }
    }

    fun markUsed(id: String) {
        viewModelScope.launch {
            accountRepository.markUsed(id)
        }
    }

    fun incrementCounter(id: String) {
        viewModelScope.launch {
            accountRepository.incrementCounter(id)
        }
    }

    fun resetCounter(id: String) {
        viewModelScope.launch {
            accountRepository.resetCounter(id, 0L)
        }
    }

    fun renameGroup(oldName: String, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            accountRepository.renameGroup(oldName, newName)
            if (_selectedGroup.value == oldName) {
                _selectedGroup.value = newName.trim()
            }
        }
    }

    fun deleteGroup(groupName: String) {
        viewModelScope.launch {
            accountRepository.deleteGroup(groupName)
            if (_selectedGroup.value == groupName) {
                _selectedGroup.value = null
            }
        }
    }

    // Settings mutations
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch { preferencesRepository.setAccentPreset(preset) }
    fun setLanguage(lang: AppLanguage, onSaved: () -> Unit = {}) = viewModelScope.launch {
        preferencesRepository.setLanguage(lang)
        onSaved()
    }
    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAppLockEnabled(enabled) }
    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setBiometricEnabled(enabled) }
    fun setLockTimeoutSeconds(seconds: Int) = viewModelScope.launch { preferencesRepository.setLockTimeoutSeconds(seconds) }
    fun setHideCodesInBackground(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHideCodesInBackground(enabled) }
    fun setScreenshotProtection(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setScreenshotProtection(enabled) }
    fun setClipboardClearSeconds(seconds: Int) = viewModelScope.launch { preferencesRepository.setClipboardClearSeconds(seconds) }
    fun setDuplicateDetection(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDuplicateDetection(enabled) }
    fun setHapticFeedback(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHapticFeedback(enabled) }
    fun setAnimationsEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAnimationsEnabled(enabled) }
    fun setDefaultSort(order: SortOrder) = viewModelScope.launch {
        preferencesRepository.setDefaultSort(order)
        _sortOverride.value = null
    }

    // Backup & Restore flows
    fun openExportBackupDialog() {
        _backupDialogState.value = BackupDialogState.ExportPassword
    }

    fun dismissBackupDialog() {
        _backupDialogState.value = BackupDialogState.Idle
    }

    suspend fun generateEncryptedBackup(password: String): String = withContext(Dispatchers.Default) {
        val snapshot = accountRepository.getAllSnapshot()
        val chars = password.toCharArray()
        try {
            BackupCryptoManager.exportEncrypted(snapshot, chars)
        } finally {
            chars.fill('\u0000')
        }
    }

    fun inspectImportPayload(rawContent: String, onError: () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            when (val result = BackupCryptoManager.inspectImportContent(rawContent)) {
                is ImportParseResult.RequiresPassword -> {
                    _backupDialogState.value = BackupDialogState.ImportPassword(result.rawContent)
                }
                is ImportParseResult.Ready -> {
                    val dupCount = countDuplicates(result.accounts)
                    _backupDialogState.value = BackupDialogState.ImportPreview(
                        accounts = result.accounts,
                        duplicateCount = dupCount,
                        isPlaintextSource = result.isPlaintextSource
                    )
                }
                else -> {
                    withContext(Dispatchers.Main) { onError() }
                }
            }
        }
    }

    fun decryptImportPayload(rawContent: String, password: String, onError: () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            val chars = password.toCharArray()
            val result = try {
                BackupCryptoManager.decryptBackup(rawContent, chars)
            } finally {
                chars.fill('\u0000')
            }
            when (result) {
                is ImportParseResult.Ready -> {
                    val dupCount = countDuplicates(result.accounts)
                    _backupDialogState.value = BackupDialogState.ImportPreview(
                        accounts = result.accounts,
                        duplicateCount = dupCount,
                        isPlaintextSource = false
                    )
                }
                ImportParseResult.WrongPassword -> {
                    _backupDialogState.value = BackupDialogState.ImportPassword(
                        rawContent = rawContent,
                        wrongPassword = true
                    )
                }
                else -> {
                    _backupDialogState.value = BackupDialogState.Idle
                    withContext(Dispatchers.Main) { onError() }
                }
            }
        }
    }

    fun confirmImport(
        accounts: List<OtpAccount>,
        skipDuplicates: Boolean,
        onComplete: (ImportSummary) -> Unit
    ) {
        viewModelScope.launch {
            val summary = accountRepository.importAccounts(accounts, skipDuplicates)
            _backupDialogState.value = BackupDialogState.Idle
            onComplete(summary)
        }
    }

    private fun countDuplicates(incoming: List<OtpAccount>): Int {
        val existing = dashboardState.value.allAccounts
        return incoming.count { candidate ->
            accountRepository.findDuplicate(
                existing,
                candidate.issuer,
                candidate.accountName,
                candidate.secret
            ) != null
        }
    }

    class Factory(
        private val accountRepository: AccountRepository,
        private val preferencesRepository: AppPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoutaViewModel(accountRepository, preferencesRepository) as T
        }
    }
}
