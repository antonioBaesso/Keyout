package br.com.antoniobaesso.keyout.feature.guardian.domain

import java.security.SecureRandom

object RecoveryCode {
    /** 32 símbolos, sem I, L, O e U, que se confundem com outros: 16 deles dão 80 bits. */
    const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    const val LENGTH = 16
    private const val GROUP = 4

    fun generate(random: SecureRandom = SecureRandom()): Secret {
        val symbols = CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] }.concatToString()
        return Secret(symbols.chunked(GROUP).joinToString("-"))
    }

    fun normalize(typed: String): String = typed.uppercase().filter { it.isLetterOrDigit() }
}
