package com.example.hemaremobile.domain.model

/** Sessão do login: quem está dentro, o token da API (se houver) e até quando vale. */
data class SessaoUsuario(val uid: Int, val email: String, val token: String?, val expiraEm: Long) {
    fun expirada(agora: Long): Boolean = agora >= expiraEm

    companion object {
        /** A sessão vale 1 hora, mesmo com o app aberto (como na aula de login e auto-login). */
        const val VALIDADE_MS = 60 * 60 * 1000L
    }
}

/** Mutirão de doação (registro "mestre"): um grupo que a pessoa organiza para chamar gente para doar. */
data class Mutirao(
    val id: String = "",
    val dono: String = "",
    val nome: String = "",
    val descricao: String = "",
    val criadoEm: Long = 0L,
    /** Ainda não enviado ao servidor. */
    val pendente: Boolean = false
)

/** Convidado de um mutirão (registro "detalhe"). */
data class Convidado(
    val id: String = "",
    val dono: String = "",
    val mutiraoId: String = "",
    val nome: String = "",
    val observacao: String = "",
    val doou: Boolean = false,
    val criadoEm: Long = 0L,
    val pendente: Boolean = false
)
