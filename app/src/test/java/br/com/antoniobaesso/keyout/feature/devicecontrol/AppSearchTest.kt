package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.AppFilter
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.filteredBy
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.matching
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSearchTest {
    private val apps = listOf("Calendário", "Chrome", "YouTube").map { ControlledApp(it, it, suspended = false) }

    private fun search(query: String) = apps.matching(query).map { it.label }

    @Test
    fun `sem texto mostra todos`() {
        assertEquals(apps, apps.matching(""))
        assertEquals(apps, apps.matching("  "))
    }

    @Test
    fun `ignora maiusculas acentos e espacos nas pontas`() {
        assertEquals(listOf("Calendário"), search(" CALENDARIO "))
        assertEquals(listOf("Calendário"), search("dár"))
        assertEquals(listOf("YouTube"), search("tube"))
    }

    @Test
    fun `filtra por limite e por suspensao`() {
        val apps = listOf(
            ControlledApp("livre", "Livre", suspended = false),
            ControlledApp("manual", "Manual", suspended = true),
            ControlledApp("limite", "Limite", suspended = false),
            ControlledApp("esgotado", "Esgotado", suspended = false), // bloqueado depois da última leitura
            ControlledApp("liberado", "Liberado", suspended = true), // liberado depois da última leitura
        )
        fun names(filter: AppFilter) = apps
            .filteredBy(filter, limited = setOf("limite", "esgotado", "liberado"), blocked = setOf("esgotado"))
            .map { it.packageName }

        assertEquals(apps.map { it.packageName }, names(AppFilter.All))
        assertEquals(listOf("limite", "esgotado", "liberado"), names(AppFilter.Limited))
        assertEquals(listOf("manual", "esgotado"), names(AppFilter.Suspended))
    }

    @Test
    fun `sem correspondencia devolve vazio`() = assertEquals(emptyList<String>(), search("xyz"))
}
