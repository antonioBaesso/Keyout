package br.com.antoniobaesso.keyout.core.ui

import android.view.View
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * Campo de senha. Crie o [state] com remember { TextFieldState() }: rememberTextFieldState gravaria o texto
 * no estado salvo da Activity.
 */
@Composable
fun SecretField(state: TextFieldState, label: String, enabled: Boolean = true, visible: Boolean = false) {
    // Evita que o preenchimento automático ofereça salvar a senha no aparelho da criança.
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.importantForAutofill
        view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        onDispose { view.importantForAutofill = previous }
    }
    // Quem reabrir o app não pode encontrar uma senha digitada e não enviada.
    LifecycleStartEffect(state) {
        onStopOrDispose { state.clearText() }
    }
    OutlinedSecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.System,
    )
}

/** Tempo restante no formato m:ss, arredondado para cima. */
fun formatWait(ms: Long): String {
    val seconds = (ms + 999) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
