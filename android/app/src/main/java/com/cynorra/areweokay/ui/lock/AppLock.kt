package com.cynorra.areweokay.ui.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cynorra.areweokay.R
import com.cynorra.areweokay.data.LocalDataRepository
import com.cynorra.areweokay.data.LocalStore
import com.cynorra.areweokay.theme.OkBeige
import com.cynorra.areweokay.theme.OkBlack
import com.cynorra.areweokay.theme.OkMuted
import com.cynorra.areweokay.theme.OkOrange

/** Process-wide lock state, so rotation does not re-lock but a cold start or backgrounding does. */
object AppLock {
    private var unlocked by mutableStateOf(false)

    /** Bumped when the PIN is added or removed, because SharedPreferences is not observable by Compose. */
    private var revision by mutableIntStateOf(0)

    fun isLocked(store: LocalStore): Boolean {
        revision
        return !unlocked && store.hasPin
    }

    fun isEnabled(store: LocalStore): Boolean {
        revision
        return store.hasPin
    }

    fun unlock() { unlocked = true }
    fun lock() { unlocked = false }
    fun pinChanged() { revision++ }
}

/** Draws the lock screen over [content]; content stays composed so drafts survive a re-lock. */
@Composable
fun AppLockGate(onSecureChanged: (Boolean) -> Unit, content: @Composable () -> Unit) {
    val store = LocalDataRepository.current.local
    val locked = AppLock.isLocked(store)
    val enabled = AppLock.isEnabled(store)
    LaunchedEffect(enabled) { onSecureChanged(enabled) }

    Box(Modifier.fillMaxSize()) {
        Box(if (locked) Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) { content() }
        if (locked) LockScreen(store)
    }
}

private fun biometricAvailable(ctx: Context): Boolean =
    Build.VERSION.SDK_INT >= 29 &&
        ctx.getSystemService(BiometricManager::class.java)?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS

private fun askBiometric(ctx: Context, title: String, cancel: String) {
    if (Build.VERSION.SDK_INT < 29) return
    BiometricPrompt.Builder(ctx)
        .setTitle(title)
        .setNegativeButton(cancel, ctx.mainExecutor) { _, _ -> }
        .build()
        .authenticate(CancellationSignal(), ctx.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = AppLock.unlock()
        })
}

@Composable
private fun PinField(value: String, onValue: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 8 && v.all { it.isDigit() }) onValue(v) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun LockScreen(store: LocalStore) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var forgot by remember { mutableStateOf(false) }
    val useBiometric = remember { store.biometricUnlock && biometricAvailable(ctx) }
    val title = stringResource(R.string.lock_enter)
    val cancel = stringResource(R.string.cancel)

    // Back must not reach the screens underneath.
    BackHandler { (ctx as? android.app.Activity)?.moveTaskToBack(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OkBeige)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("🔐", fontSize = 48.sp)
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = OkBlack, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        PinField(pin, { pin = it; error = null }, title)
        error?.let { Text(stringResource(it), color = OkMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (store.checkPin(pin)) AppLock.unlock()
                else error = if (System.currentTimeMillis() < store.pinBlockedUntil) R.string.lock_wait else R.string.lock_wrong
                pin = ""
            },
            enabled = pin.length >= 4,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = OkOrange)
        ) { Text(stringResource(R.string.lock_unlock), fontWeight = FontWeight.Bold) }
        if (useBiometric) {
            TextButton(onClick = { askBiometric(ctx, title, cancel) }) {
                Text(stringResource(R.string.lock_use_biometric), color = OkBlack)
            }
        }
        TextButton(onClick = { forgot = true }) { Text(stringResource(R.string.lock_forgot), color = OkMuted) }
    }

    if (forgot) {
        AlertDialog(
            onDismissRequest = { forgot = false },
            title = { Text(stringResource(R.string.lock_forgot)) },
            text = { Text(stringResource(R.string.lock_forgot_body)) },
            confirmButton = {
                TextButton(onClick = { forgot = false; store.resetLockAndJournal(); AppLock.pinChanged() }) {
                    Text(stringResource(R.string.lock_forgot_confirm))
                }
            },
            dismissButton = { TextButton(onClick = { forgot = false }) { Text(cancel) } }
        )
    }
}

@Composable
fun SetPinDialog(onDismiss: () -> Unit, onSet: () -> Unit) {
    val store = LocalDataRepository.current.local
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_title)) },
        text = {
            Column {
                PinField(first, { first = it; error = null }, stringResource(R.string.lock_new))
                Spacer(Modifier.height(8.dp))
                PinField(second, { second = it; error = null }, stringResource(R.string.lock_repeat))
                error?.let { Text(stringResource(it), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    first.length < 4 -> error = R.string.lock_short
                    first != second -> error = R.string.lock_mismatch
                    else -> {
                        // The person setting the PIN stays in; the lock applies from the next time.
                        AppLock.unlock()
                        store.setPin(first)
                        AppLock.pinChanged()
                        onSet()
                    }
                }
            }) { Text(stringResource(R.string.journal_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** Settings rows: lock on/off (turning off needs the PIN) and biometric unlock. */
@Composable
fun LockSettingsRow() {
    val ctx = LocalContext.current
    val store = LocalDataRepository.current.local
    val enabled = AppLock.isEnabled(store)
    var setting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var biometric by remember { mutableStateOf(store.biometricUnlock) }
    val colors = SwitchDefaults.colors(checkedTrackColor = OkOrange)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.lock_title), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = OkBlack)
            Text(stringResource(R.string.lock_desc), fontSize = 12.sp, color = OkMuted)
        }
        Switch(checked = enabled, onCheckedChange = { if (it) setting = true else removing = true }, colors = colors)
    }
    if (enabled && remember { biometricAvailable(ctx) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.lock_biometric), fontSize = 13.sp, color = OkBlack, modifier = Modifier.weight(1f))
            Switch(checked = biometric, onCheckedChange = { biometric = it; store.biometricUnlock = it }, colors = colors)
        }
    }

    if (setting) SetPinDialog(onDismiss = { setting = false }, onSet = { setting = false })
    if (removing) {
        var pin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<Int?>(null) }
        AlertDialog(
            onDismissRequest = { removing = false },
            title = { Text(stringResource(R.string.lock_turn_off)) },
            text = {
                Column {
                    PinField(pin, { pin = it; error = null }, stringResource(R.string.lock_enter))
                    error?.let { Text(stringResource(it), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (store.checkPin(pin)) {
                        store.removePin(); AppLock.pinChanged(); removing = false
                    } else {
                        error = if (System.currentTimeMillis() < store.pinBlockedUntil) R.string.lock_wait else R.string.lock_wrong
                        pin = ""
                    }
                }) { Text(stringResource(R.string.lock_unlock)) }
            },
            dismissButton = { TextButton(onClick = { removing = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
