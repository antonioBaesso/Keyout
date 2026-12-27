package br.com.antoniobaesso.keyout.feature.guardian.domain

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface AuthResult {
    data object Ok : AuthResult
    data object Wrong : AuthResult
    data class Wait(val remainingMs: Long) : AuthResult
}

sealed interface ResetResult {
    class Ready(val pending: PendingCredentials) : ResetResult
    data object WrongCode : ResetResult
    data class Wait(val remainingMs: Long) : ResetResult
}

/** Senha e código novos, ainda não gravados. Só [GuardianAuth] cria. */
sealed interface PendingCredentials {
    val recoveryCode: Secret
}

private class Pending(
    override val recoveryCode: Secret,
    val record: GuardianRecord,
    /** Código que autorizou a troca, ou null na criação. */
    val authorizedBy: SecretHash?,
) : PendingCredentials

/** Regras da senha do responsável. O Mutex impede tentativas simultâneas de escaparem da contagem. */
@Singleton
class GuardianAuth @Inject constructor(
    private val store: GuardianStore,
    private val clock: BootClock,
    private val hasher: SecretHasher,
) {
    private val mutex = Mutex()

    suspend fun isConfigured(): Boolean = mutex.withLock { store.read() != null }

    suspend fun passwordWaitMs(): Long = mutex.withLock { waitMs(configured(), Counter.Password) }

    suspend fun recoveryWaitMs(): Long = mutex.withLock { waitMs(configured(), Counter.Recovery) }

    suspend fun verify(password: String): AuthResult = mutex.withLock {
        attempt(configured(), Counter.Password, password)
    }

    /** Troca a senha e mantém o código de recuperação. Uma senha atual errada conta como tentativa. */
    suspend fun changePassword(current: String, new: String): AuthResult = mutex.withLock {
        require(new.length >= MIN_PASSWORD_LENGTH) { "Senha curta demais" }
        attempt(configured(), Counter.Password, current).also {
            if (it == AuthResult.Ok) {
                val changed = configured().copy(password = hasher.hash(new))
                withContext(NonCancellable) { store.save(changed) }
            }
        }
    }

    suspend fun prepareSetup(password: String): PendingCredentials = mutex.withLock {
        check(store.read() == null) { "A senha já foi criada" }
        pending(password, authorizedBy = null)
    }

    /** Exige o código de recuperação atual. Ele continua valendo até [confirm]. */
    suspend fun prepareReset(code: String, newPassword: String): ResetResult = mutex.withLock {
        val typed = RecoveryCode.normalize(code)
        // Digitação incompleta nunca seria aceita: não gasta uma tentativa.
        if (typed.length != RecoveryCode.LENGTH) return@withLock ResetResult.WrongCode
        val record = configured()
        when (val result = attempt(record, Counter.Recovery, typed)) {
            AuthResult.Ok -> ResetResult.Ready(pending(newPassword, record.recovery))
            AuthResult.Wrong -> ResetResult.WrongCode
            is AuthResult.Wait -> ResetResult.Wait(result.remainingMs)
        }
    }

    /** Grava senha e código juntos e zera as esperas. Chamar só depois de o responsável anotar o código. */
    suspend fun confirm(credentials: PendingCredentials) = mutex.withLock {
        val pending = credentials as Pending
        val current = store.read()
        val stillValid = if (current == null || pending.authorizedBy == null) {
            current == null && pending.authorizedBy == null
        } else {
            current.recovery.sameAs(pending.authorizedBy)
        }
        check(stillValid) { "As credenciais mudaram depois da autorização" }
        store.save(pending.record)
    }

    private suspend fun pending(password: String, authorizedBy: SecretHash?): PendingCredentials {
        require(password.length >= MIN_PASSWORD_LENGTH) { "Senha curta demais" }
        val code = RecoveryCode.generate()
        // Cada hash é lento de propósito: os dois juntos levam quase o tempo de um.
        val record = coroutineScope {
            val passwordHash = async { hasher.hash(password) }
            GuardianRecord(recovery = hasher.hash(RecoveryCode.normalize(code.value)), password = passwordHash.await())
        }
        return Pending(code, record, authorizedBy)
    }

    /**
     * Grava a tentativa como erro antes de comparar e só o acerto a desfaz. Assim, encerrar o processo ou
     * encher o armazenamento não permite testar senhas sem que sejam contadas.
     */
    private suspend fun attempt(record: GuardianRecord, counter: Counter, secret: String): AuthResult {
        val wait = waitMs(record, counter)
        if (wait > 0) return AuthResult.Wait(wait)

        val counted = counter.with(record, RetryPolicy.afterFailure(counter.retry(record), clock.now()))
        store.save(counted)
        if (hasher.matches(secret, counter.hash(record))) {
            store.save(counter.with(record, RetryState()))
            return AuthResult.Ok
        }
        val newWait = RetryPolicy.remainingMs(counter.retry(counted), clock.now())
        return if (newWait > 0) AuthResult.Wait(newWait) else AuthResult.Wrong
    }

    private suspend fun waitMs(record: GuardianRecord, counter: Counter): Long {
        val retry = counter.retry(record)
        val remaining = RetryPolicy.remainingMs(retry, clock.now())
        // Espera cumprida: esquece a duração, senão ela voltaria a cada reinício. Os erros continuam contados.
        if (remaining == 0L && retry.waitMs > 0) store.save(counter.with(record, retry.copy(waitMs = 0)))
        return remaining
    }

    private suspend fun configured() = checkNotNull(store.read()) { "A senha ainda não foi criada" }

    private enum class Counter {
        Password {
            override fun hash(record: GuardianRecord) = record.password
            override fun retry(record: GuardianRecord) = record.passwordRetry
            override fun with(record: GuardianRecord, retry: RetryState) = record.copy(passwordRetry = retry)
        },
        Recovery {
            override fun hash(record: GuardianRecord) = record.recovery
            override fun retry(record: GuardianRecord) = record.recoveryRetry
            override fun with(record: GuardianRecord, retry: RetryState) = record.copy(recoveryRetry = retry)
        }, ;

        abstract fun hash(record: GuardianRecord): SecretHash
        abstract fun retry(record: GuardianRecord): RetryState
        abstract fun with(record: GuardianRecord, retry: RetryState): GuardianRecord
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
    }
}
