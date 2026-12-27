package br.com.antoniobaesso.keyout.feature.limits.domain

import java.time.DayOfWeek

/** Uso de cada app medido até [untilMs]. O que vier depois ainda precisa ser somado. */
data class SavedUsage(val usedMs: Map<String, Long>, val untilMs: Long)

/** Limites, tempo extra e uso por dia. O dia é a data local no formato ISO. */
interface LimitsStore {
    /** Limite por pacote. */
    suspend fun limits(): Map<String, Limit>

    /**
     * Com [limit] null, remove o limite. Com [dropExtraOn], apaga também o tempo extra desse dia, na mesma gravação:
     * ou as duas mudanças valem, ou nenhuma.
     */
    suspend fun setLimit(packageName: String, limit: Limit?, dropExtraOn: String? = null)

    suspend fun extraMs(day: String): Map<String, Long>

    suspend fun addExtra(day: String, packageName: String, ms: Long)

    /** Devolve null se nada foi medido nesse dia. */
    suspend fun usage(day: String): SavedUsage?

    suspend fun saveUsage(day: String, usage: SavedUsage)
}

interface UsageSource {
    /** O acesso ao uso é uma permissão especial, que só pode ser dada nas configurações do Android. */
    suspend fun hasAccess(): Boolean

    /** Eventos em ordem, de [fromMs] (incluído) a [toMs] (excluído). */
    suspend fun events(fromMs: Long, toMs: Long): List<UsageEvent>
}

data class Day(val name: String, val startMs: Long, val endMs: Long, val weekday: DayOfWeek)

interface DayClock {
    fun wallMs(): Long
    fun elapsedMs(): Long
    fun dayOf(wallMs: Long): Day
}
