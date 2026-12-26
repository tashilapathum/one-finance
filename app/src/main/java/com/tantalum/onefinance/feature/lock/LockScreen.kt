package com.tantalum.onefinance.feature.lock

import androidx.compose.ui.graphics.Color
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.security.PinHasher

fun biometricAvailable(context: android.content.Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

fun showBiometricPrompt(activity: FragmentActivity, title: String, negative: String, onSuccess: () -> Unit) {
    val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
    })
    prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setNegativeButtonText(negative)
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build())
}

@Composable
fun LockScreen(pinHash: String, pinSalt: String, biometric: Boolean, onUnlock: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var errors by remember { mutableIntStateOf(0) }
    val canBio = biometric && biometricAvailable(context)
    val title = stringResource(R.string.unlock_title)
    val usePin = stringResource(R.string.use_pin)
    fun bio() { (context as? FragmentActivity)?.let { showBiometricPrompt(it, title, usePin, onUnlock) } }
    LaunchedEffect(Unit) { if (canBio) bio() }

    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            IconBadge(Icons.Rounded.Lock, MaterialTheme.colorScheme.primary, size = 56.dp)
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.enter_pin), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(24.dp))
            PinDots(pin.length, errors)
            Spacer(Modifier.height(40.dp))
            PinPad(
                onDigit = { d ->
                    if (pin.length >= PIN_LENGTH) return@PinPad
                    pin += d
                    if (pin.length == PIN_LENGTH) {
                        if (PinHasher.verify(pin, pinHash, pinSalt)) onUnlock() else { errors++; pin = "" }
                    }
                },
                onDelete = { pin = pin.dropLast(1) },
                onBiometric = if (canBio) ({ bio() }) else null,
            )
        }
    }
}
