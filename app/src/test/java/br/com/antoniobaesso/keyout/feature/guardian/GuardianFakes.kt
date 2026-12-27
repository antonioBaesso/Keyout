package br.com.antoniobaesso.keyout.feature.guardian

import br.com.antoniobaesso.keyout.feature.guardian.domain.BootClock
import br.com.antoniobaesso.keyout.feature.guardian.domain.BootTime
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianAuth
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecord
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStore
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStoreException
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHasher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.yield

const val PASSWORD = "correta1"
const val WRONG = "errada99"
const val WRONG_CODE = "0000-0000-0000-0000"

class FakeGuardianStore : GuardianStore {
    var record: GuardianRecord? = null
    var saves = 0
    var readFails = false
    var saveFails = false
    var saveFailsAfter = Int.MAX_VALUE
    /** Segura a leitura até ser completado. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun read(): GuardianRecord? {
        gate?.await()
        if (readFails) throw GuardianStoreException("leitura")
        return record.also { yield() }
    }

    override suspend fun save(record: GuardianRecord) {
        if (saveFails || saves >= saveFailsAfter) throw GuardianStoreException("gravação")
        yield()
        this.record = record
        saves++
    }
}

class FakeBootClock(var bootCount: Int = 1, var elapsed: () -> Long = { 0 }) : BootClock {
    override fun now() = BootTime(elapsed(), bootCount)

    fun set(elapsedMs: Long, bootCount: Int = this.bootCount) {
        this.bootCount = bootCount
        elapsed = { elapsedMs }
    }
}

fun testAuth(
    store: GuardianStore = FakeGuardianStore(),
    clock: BootClock = FakeBootClock(),
    dispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
) = GuardianAuth(store, clock, SecretHasher(iterations = 1, dispatcher))

/** Cria a senha e devolve o código de recuperação. */
suspend fun GuardianAuth.setUp(password: String = PASSWORD): String {
    val pending = prepareSetup(password)
    confirm(pending)
    return pending.recoveryCode.value
}
