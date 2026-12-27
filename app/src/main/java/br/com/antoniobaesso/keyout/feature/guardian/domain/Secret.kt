package br.com.antoniobaesso.keyout.feature.guardian.domain

/** Texto sigiloso que precisa passar pelo estado da tela. Não aparece em log nem em toString(). */
class Secret(val value: String) {
    override fun toString() = "***"
}
