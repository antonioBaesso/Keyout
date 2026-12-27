package br.com.antoniobaesso.keyout.feature.devicecontrol.domain

import java.text.Normalizer

private val ACCENTS = Regex("\\p{Mn}+")

/** Apps cujo nome contém [query], sem diferenciar maiúsculas nem acentos. */
fun List<ControlledApp>.matching(query: String): List<ControlledApp> {
    val wanted = query.trim().searchable()
    return if (wanted.isEmpty()) this else filter { wanted in it.label.searchable() }
}

private fun String.searchable() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()
