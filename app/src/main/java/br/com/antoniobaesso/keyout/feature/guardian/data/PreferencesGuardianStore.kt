package br.com.antoniobaesso.keyout.feature.guardian.data

import android.content.Context
import android.content.SharedPreferences
import br.com.antoniobaesso.keyout.feature.guardian.domain.BootTime
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecord
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianRecordDamagedException
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStore
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStoreException
import br.com.antoniobaesso.keyout.feature.guardian.domain.RetryState
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Base64

/** O arquivo [name] fica fora do backup: ver backup_rules.xml e data_extraction_rules.xml. */
class PreferencesGuardianStore(private val context: Context, private val name: String) : GuardianStore {
    private val preferences by lazy { context.getSharedPreferences(name, Context.MODE_PRIVATE) }

    // Se commit() falha, a memória fica diferente do disco: nada mais é lido até o processo reiniciar.
    @Volatile
    private var outOfSync = false

    override suspend fun read(): GuardianRecord? = withContext(Dispatchers.IO) {
        if (outOfSync) throw GuardianStoreException("A última gravação falhou")
        if (preferences.all.isEmpty()) {
            // O SharedPreferences trata XML danificado como vazio. Nunca gravamos um arquivo vazio.
            if (File(context.dataDir, "shared_prefs/$name.xml").exists()) {
                throw GuardianRecordDamagedException()
            }
            return@withContext null
        }
        try {
            GuardianRecord(
                password = preferences.hash("password"),
                recovery = preferences.hash("recovery"),
                passwordRetry = preferences.retry("password"),
                recoveryRetry = preferences.retry("recovery"),
            )
        } catch (e: IllegalArgumentException) {
            throw GuardianRecordDamagedException(e)
        } catch (e: ClassCastException) {
            throw GuardianRecordDamagedException(e)
        }
    }

    override suspend fun save(record: GuardianRecord) = withContext(Dispatchers.IO) {
        val saved = preferences.edit()
            .putHash("password", record.password)
            .putHash("recovery", record.recovery)
            .putRetry("password", record.passwordRetry)
            .putRetry("recovery", record.recoveryRetry)
            .commit()
        if (!saved) {
            outOfSync = true
            throw GuardianStoreException("Não foi possível gravar")
        }
    }

    private fun SharedPreferences.hash(key: String) = SecretHash(
        iterations = getInt(present("${key}_iterations"), 0),
        salt = Base64.getDecoder().decode(getString(present("${key}_salt"), "")),
        hash = Base64.getDecoder().decode(getString(present("${key}_hash"), "")),
    ).also { require(it.iterations > 0 && it.salt.isNotEmpty() && it.hash.isNotEmpty()) }

    private fun SharedPreferences.retry(key: String) = RetryState(
        failures = getInt(present("${key}_failures"), 0),
        waitMs = getLong(present("${key}_wait_ms"), 0),
        startedAt = BootTime(
            elapsedMs = getLong(present("${key}_wait_elapsed_ms"), 0),
            bootCount = getInt(present("${key}_wait_boot"), 0),
        ),
    )

    private fun SharedPreferences.present(key: String) = key.also { require(contains(it)) { "Falta $it" } }

    private fun SharedPreferences.Editor.putHash(key: String, value: SecretHash) = this
        .putInt("${key}_iterations", value.iterations)
        .putString("${key}_salt", Base64.getEncoder().encodeToString(value.salt))
        .putString("${key}_hash", Base64.getEncoder().encodeToString(value.hash))

    private fun SharedPreferences.Editor.putRetry(key: String, value: RetryState) = this
        .putInt("${key}_failures", value.failures)
        .putLong("${key}_wait_ms", value.waitMs)
        .putLong("${key}_wait_elapsed_ms", value.startedAt.elapsedMs)
        .putInt("${key}_wait_boot", value.startedAt.bootCount)

    companion object {
        const val NAME = "guardian_auth"
    }
}
