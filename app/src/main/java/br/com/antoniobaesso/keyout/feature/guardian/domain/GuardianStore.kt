package br.com.antoniobaesso.keyout.feature.guardian.domain

/** Tudo o que é guardado sobre a senha do responsável. Nenhum campo contém a senha nem o código. */
class GuardianRecord(
    val password: SecretHash,
    val recovery: SecretHash,
    val passwordRetry: RetryState = RetryState(),
    val recoveryRetry: RetryState = RetryState(),
) {
    fun copy(
        password: SecretHash = this.password,
        passwordRetry: RetryState = this.passwordRetry,
        recoveryRetry: RetryState = this.recoveryRetry,
    ) = GuardianRecord(password, recovery, passwordRetry, recoveryRetry)
}

open class GuardianStoreException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** O registro existe, mas não pode ser interpretado. Tentar de novo não resolve. */
class GuardianRecordDamagedException(cause: Throwable? = null) : GuardianStoreException("Registro danificado", cause)

/** As operações lançam [GuardianStoreException] se o registro não puder ser lido ou gravado. */
interface GuardianStore {
    /** Devolve null só se a senha nunca foi criada. Registro danificado é erro, não ausência. */
    suspend fun read(): GuardianRecord?

    /** Substitui o registro inteiro de uma vez. */
    suspend fun save(record: GuardianRecord)
}
