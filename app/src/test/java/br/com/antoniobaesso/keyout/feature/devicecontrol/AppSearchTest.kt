package br.com.antoniobaesso.keyout.feature.devicecontrol

import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlledApp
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
    fun `sem correspondencia devolve vazio`() = assertEquals(emptyList<String>(), search("xyz"))
}
