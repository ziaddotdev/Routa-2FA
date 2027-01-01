package com.example

import android.app.Application
import com.example.core.security.AndroidKeystoreCryptoProvider
import com.example.core.security.ClipboardSecurityHelper
import com.example.data.local.RoutaDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.AccountRepository

class AppContainer(application: Application) {
    private val database = RoutaDatabase.getInstance(application)
    private val cryptoProvider = AndroidKeystoreCryptoProvider()

    val accountRepository = AccountRepository(
        dao = database.accountDao(),
        crypto = cryptoProvider
    )
    val preferencesRepository = AppPreferencesRepository(application)
    val clipboardHelper = ClipboardSecurityHelper(application)
}

class RoutaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
