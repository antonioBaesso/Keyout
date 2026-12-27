package br.com.antoniobaesso.keyout.feature.guardian

import br.com.antoniobaesso.keyout.feature.guardian.domain.BootTime
import br.com.antoniobaesso.keyout.feature.guardian.domain.RetryPolicy
import br.com.antoniobaesso.keyout.feature.guardian.domain.RetryState
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryPolicyTest {
    private val start = BootTime(elapsedMs = 100_000, bootCount = 7)

    private fun afterFailures(count: Int) =
        (1..count).fold(RetryState()) { state, _ -> RetryPolicy.afterFailure(state, start) }

    @Test
    fun `a espera cresce a partir do quinto erro ate uma hora`() {
        val seconds = (1..12).map { afterFailures(it).waitMs / 1000 }

        assertEquals(listOf<Long>(0, 0, 0, 0, 30, 60, 300, 900, 1800, 3600, 3600, 3600), seconds)
    }

    @Test
    fun `no mesmo boot desconta o tempo decorrido`() {
        val state = afterFailures(5)

        assertEquals(30_000, RetryPolicy.remainingMs(state, start))
        assertEquals(10_000, RetryPolicy.remainingMs(state, start.copy(elapsedMs = 120_000)))
        assertEquals(0, RetryPolicy.remainingMs(state, start.copy(elapsedMs = 130_000)))
    }

    @Test
    fun `cada reinicio recomeca a espera na inicializacao`() {
        val state = afterFailures(5)

        assertEquals(25_000, RetryPolicy.remainingMs(state, BootTime(5_000, 8)))
        assertEquals(29_000, RetryPolicy.remainingMs(state, BootTime(1_000, 9)))
        assertEquals(0, RetryPolicy.remainingMs(state, BootTime(30_000, 9)))
        // Mesmo com o tempo já maior que o do início da espera, o contador de boot revela o reinício.
        assertEquals(0, RetryPolicy.remainingMs(state, BootTime(110_000, 8)))
    }

    @Test
    fun `sem contador de boot percebe o reinicio pelo tempo menor`() {
        val state = afterFailures(5)

        assertEquals(25_000, RetryPolicy.remainingMs(state, start.copy(elapsedMs = 5_000)))
    }
}
