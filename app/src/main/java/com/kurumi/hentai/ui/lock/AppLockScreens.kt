package com.kurumi.hentai.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kurumi.hentai.core.preferences.AppLockCredential
import com.kurumi.hentai.core.preferences.AppLockHasher
import com.kurumi.hentai.core.preferences.LockType
import com.kurumi.hentai.ui.components.FilterPill
import com.kurumi.hentai.ui.icons.HentaiIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Full-screen gate shown instead of the app while the lock is armed. */
@Composable
fun AppLockGate(credential: AppLockCredential, onUnlocked: () -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var clearSignal by remember { mutableStateOf(0) }

    val submit: (String) -> Unit = { secret ->
        if (!busy) {
            busy = true
            error = null
            scope.launch {
                val verified = withContext(Dispatchers.Default) {
                    AppLockHasher.verify(secret, credential)
                }
                busy = false
                if (verified) {
                    onUnlocked()
                } else {
                    error = "Wrong code. Try again."
                    clearSignal += 1
                }
            }
        }
    }

    LockSurface(
        title = "Hentai is locked",
        subtitle = if (credential.type == LockType.PATTERN) {
            "Draw your pattern to continue"
        } else {
            "Enter your PIN to continue"
        },
        error = error,
    ) {
        SecretEntry(
            type = credential.type,
            enabled = !busy,
            error = error != null,
            clearSignal = clearSignal,
            onSecret = submit,
        )
    }
}

/**
 * Setup, change and disable flow, shown as a full-screen dialog from Settings.
 *
 * When a lock already exists the user must verify it first, so someone holding an unlocked
 * phone cannot silently replace the code.
 */
@Composable
fun AppLockSetupScreen(
    existing: AppLockCredential,
    disableAfterVerify: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (LockType, String) -> Unit,
    onDisable: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var step by remember {
        mutableStateOf(if (existing.isEnabled) Step.VERIFY else Step.CHOOSE)
    }
    var type by remember {
        mutableStateOf(if (existing.type == LockType.PATTERN) LockType.PATTERN else LockType.PIN)
    }
    var first by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var clearSignal by remember { mutableStateOf(0) }

    val submit: (String) -> Unit = submit@{ secret ->
        if (busy) return@submit
        when (step) {
            Step.VERIFY -> {
                busy = true
                error = null
                scope.launch {
                    val verified = withContext(Dispatchers.Default) {
                        AppLockHasher.verify(secret, existing)
                    }
                    busy = false
                    if (!verified) {
                        error = "Wrong code. Try again."
                        clearSignal += 1
                    } else if (disableAfterVerify) {
                        onDisable()
                    } else {
                        step = Step.CHOOSE
                    }
                }
            }

            Step.ENTER -> {
                first = secret
                error = null
                step = Step.CONFIRM
                clearSignal += 1
            }

            Step.CONFIRM -> {
                if (secret == first) {
                    onSave(type, first)
                } else {
                    first = ""
                    error = "Codes don't match. Start again."
                    step = Step.ENTER
                    clearSignal += 1
                }
            }

            Step.CHOOSE -> Unit
        }
    }

    val title = when (step) {
        Step.VERIFY -> "Enter current code"
        Step.CHOOSE -> "Choose a lock"
        Step.ENTER -> "Create your ${type.label}"
        Step.CONFIRM -> "Confirm your ${type.label}"
    }
    val subtitle = when (step) {
        Step.VERIFY -> "Verify it's you before changing the app lock."
        Step.CHOOSE -> "Use a 4-digit PIN or draw a pattern."
        Step.ENTER -> if (type == LockType.PATTERN) {
            "Connect at least 4 dots, then lift your finger."
        } else {
            "Enter 4 digits."
        }

        Step.CONFIRM -> if (type == LockType.PATTERN) {
            "Draw the same pattern again."
        } else {
            "Enter the same PIN again."
        }
    }

    LockSurface(
        title = title,
        subtitle = subtitle,
        error = error,
        onBack = onDismiss,
    ) {
        if (step == Step.CHOOSE) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterPill(
                        text = "PIN",
                        selected = type == LockType.PIN,
                        onClick = { type = LockType.PIN },
                    )
                    FilterPill(
                        text = "Pattern",
                        selected = type == LockType.PATTERN,
                        onClick = { type = LockType.PATTERN },
                    )
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        error = null
                        clearSignal += 1
                        step = Step.ENTER
                    },
                    modifier = Modifier.fillMaxWidth(0.7f).height(48.dp),
                ) {
                    Text("Continue")
                }
            }
        } else {
            val padType = if (step == Step.VERIFY) existing.type else type
            SecretEntry(
                type = padType,
                enabled = !busy,
                error = error != null,
                clearSignal = clearSignal,
                onSecret = submit,
            )
        }
    }
}

@Composable
private fun SecretEntry(
    type: LockType,
    enabled: Boolean,
    error: Boolean,
    clearSignal: Int,
    onSecret: (String) -> Unit,
) {
    if (type == LockType.PATTERN) {
        PatternPad(
            onComplete = { dots -> onSecret(dots.joinToString("-")) },
            enabled = enabled,
            error = error,
            clearSignal = clearSignal,
            modifier = Modifier.fillMaxWidth(0.82f),
        )
    } else {
        PinPad(
            onComplete = onSecret,
            enabled = enabled,
            error = error,
            clearSignal = clearSignal,
        )
    }
}

@Composable
private fun LockSurface(
    title: String,
    subtitle: String,
    error: String?,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Same 48dp button + 4dp inset as the other screen headers.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
                    Icon(
                        imageVector = HentaiIcons.Back,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HentaiIcons.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.height(20.dp),
            )
            Spacer(Modifier.height(10.dp))
            content()
        }

        Text(
            text = "Locking happens when the app goes to the background.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 18.dp),
        )
    }
}

private enum class Step { VERIFY, CHOOSE, ENTER, CONFIRM }

private val LockType.label: String
    get() = when (this) {
        LockType.PATTERN -> "pattern"
        else -> "PIN"
    }
