package br.com.antoniobaesso.keyout.feature.guardian.domain

/** Instante medido desde a inicialização do aparelho. Não depende da data e hora, que podem ser alteradas. */
data class BootTime(val elapsedMs: Long, val bootCount: Int)

interface BootClock {
    fun now(): BootTime
}

/** Erros seguidos e a espera em curso, que começou em [startedAt]. */
data class RetryState(
    val failures: Int = 0,
    val waitMs: Long = 0,
    val startedAt: BootTime = BootTime(0, 0),
)

object RetryPolicy {
    private const val FREE_FAILURES = 4
    private val WAITS_MS = listOf(30L, 60L, 5 * 60L, 15 * 60L, 30 * 60L, 60 * 60L).map { it * 1000 }

    fun afterFailure(state: RetryState, now: BootTime): RetryState {
        val failures = state.failures + 1
        val step = failures - FREE_FAILURES - 1
        val wait = if (step < 0) 0 else WAITS_MS[step.coerceAtMost(WAITS_MS.lastIndex)]
        return RetryState(failures, wait, now)
    }

    /**
     * Depois de reiniciar, a espera recomeça na inicialização: o tempo desligado só poderia ser medido
     * pela data e hora do aparelho.
     */
    fun remainingMs(state: RetryState, now: BootTime): Long {
        val sameBoot = now.bootCount == state.startedAt.bootCount && now.elapsedMs >= state.startedAt.elapsedMs
        val start = if (sameBoot) state.startedAt.elapsedMs else 0
        return (start + state.waitMs - now.elapsedMs).coerceAtLeast(0)
    }
}
