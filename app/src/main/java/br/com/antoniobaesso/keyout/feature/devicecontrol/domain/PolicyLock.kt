package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Impede que o monitoramento e a saída de emergência alterem as políticas ao mesmo tempo. */
@Singleton
class PolicyLock @Inject constructor() {
    private val mutex = Mutex()

    private val changed = Channel<Unit>(Channel.CONFLATED)

    /** Acorda quem espera em [awaitChange], para reagir já a um limite novo ou ao fim do controle. */
    fun notifyChange() {
        changed.trySend(Unit)
    }

    suspend fun awaitChange(timeoutMs: Long) {
        withTimeoutOrNull(timeoutMs) { changed.receive() }
    }

    suspend fun <T> withLock(block: suspend () -> T): T = mutex.withLock { block() }
}
