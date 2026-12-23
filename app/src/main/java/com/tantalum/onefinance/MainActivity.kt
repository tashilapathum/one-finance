package com.tantalum.onefinance

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.tantalum.onefinance.app.AppRoot
import com.tantalum.onefinance.app.RootViewModel
import com.tantalum.onefinance.app.StartupState
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : AppCompatActivity() {
    private val root: RootViewModel by viewModel()

    /** Re-lock when the whole app goes to the background (not on rotation or a dialog). */
    private val lockObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) { root.lock() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { root.settings.value == null || root.startup.value == StartupState.Loading }
        ProcessLifecycleOwner.get().lifecycle.addObserver(lockObserver)
        handleEntryIntent(intent)
        val accounts: com.tantalum.onefinance.data.repository.AccountRepository by inject()
        val walletName = getString(R.string.wallet)
        lifecycleScope.launch { accounts.syncWalletName(walletName) }
        setContent { AppRoot(root, onExit = ::finish) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleEntryIntent(intent)
    }

    /** Widget buttons open the entry sheet straight away. */
    private fun handleEntryIntent(intent: android.content.Intent?) {
        when (intent?.getStringExtra(com.tantalum.onefinance.widget.EXTRA_ENTRY)) {
            "expense" -> root.requestEntry(com.tantalum.onefinance.feature.entry.EntryKind.EXPENSE)
            "income" -> root.requestEntry(com.tantalum.onefinance.feature.entry.EntryKind.INCOME)
        }
        intent?.removeExtra(com.tantalum.onefinance.widget.EXTRA_ENTRY)
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(lockObserver)
        super.onDestroy()
    }
}
