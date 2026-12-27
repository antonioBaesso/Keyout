package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

import java.text.Normalizer

private val ACCENTS = Regex("\\p{Mn}+")

enum class AppFilter { All, Limited, Suspended }

/** Apps do filtro. [limited] são os que têm limite de tempo e [blocked], os bloqueados por ele. */
fun List<ControlledApp>.filteredBy(filter: AppFilter, limited: Set<String>, blocked: Set<String>): List<ControlledApp> =
    when (filter) {
        AppFilter.All -> this
        AppFilter.Limited -> filter { it.packageName in limited }
        // O estado lido do sistema pode ser anterior ao bloqueio por tempo.
        AppFilter.Suspended -> filter { it.packageName in blocked || (it.suspended && it.packageName !in limited) }
    }

/** Apps cujo nome contém [query], sem diferenciar maiúsculas nem acentos. */
fun List<ControlledApp>.matching(query: String): List<ControlledApp> {
    val wanted = query.trim().searchable()
    return if (wanted.isEmpty()) this else filter { wanted in it.label.searchable() }
}

private fun String.searchable() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()
