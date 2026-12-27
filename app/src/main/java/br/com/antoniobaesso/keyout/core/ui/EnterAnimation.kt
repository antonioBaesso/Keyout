package br.com.antoniobaesso.keyout.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * Anima só a entrada. O conteúdo anterior sai na hora: ao bloquear o Keyout, a área do responsável não pode
 * continuar visível durante uma transição de saída.
 */
@Composable
fun EnterAnimation(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(visible, modifier, enter = fadeIn() + slideInVertically { it / 16 }) { content() }
}
