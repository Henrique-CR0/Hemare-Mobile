package com.example.hemaremobile.domain.usecase

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.MutiraoRepository
import javax.inject.Inject

// Regras obrigatórias ficam aqui (domínio): nenhum dado inválido chega ao repositório, ao banco ou à API.

private const val TAMANHO_MAXIMO = 80

private fun invalido(mensagem: String) = AppResult.Falha(AppError.Validacao(mensagem))

private fun problema(m: Mutirao): String? = when {
    m.dono.isBlank() -> "Usuário não identificado."
    m.nome.isBlank() -> "Informe o nome do mutirão."
    m.nome.trim().length > TAMANHO_MAXIMO -> "O nome do mutirão tem no máximo $TAMANHO_MAXIMO letras."
    else -> null
}

private fun problema(c: Convidado): String? = when {
    c.dono.isBlank() -> "Usuário não identificado."
    c.mutiraoId.isBlank() -> "Selecione um mutirão."
    c.nome.isBlank() -> "Informe o nome do convidado."
    c.nome.trim().length > TAMANHO_MAXIMO -> "O nome do convidado tem no máximo $TAMANHO_MAXIMO letras."
    else -> null
}

private fun Mutirao.limpo() = copy(nome = nome.trim(), descricao = descricao.trim())
private fun Convidado.limpo() = copy(nome = nome.trim(), observacao = observacao.trim())

class SincronizarMutiroesUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(dono: String, mutiraoId: String? = null): AppResult<Unit> =
        if (dono.isBlank()) invalido("Usuário não identificado.") else repositorio.sincronizar(dono, mutiraoId)
}

class ObservarMutiroesUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    operator fun invoke(dono: String) = repositorio.observarMutiroes(dono)
}

class CriarMutiraoUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(mutirao: Mutirao): AppResult<Unit> =
        problema(mutirao)?.let { invalido(it) } ?: repositorio.criarMutirao(mutirao.limpo())
}

class AtualizarMutiraoUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(mutirao: Mutirao): AppResult<Unit> {
        if (mutirao.id.isBlank()) return invalido("Mutirão inválido.")
        return problema(mutirao)?.let { invalido(it) } ?: repositorio.atualizarMutirao(mutirao.limpo())
    }
}

class ExcluirMutiraoUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(mutirao: Mutirao): AppResult<Unit> =
        if (mutirao.id.isBlank()) invalido("Mutirão inválido.") else repositorio.excluirMutirao(mutirao)
}

class ObservarConvidadosUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    operator fun invoke(dono: String, mutiraoId: String) = repositorio.observarConvidados(dono, mutiraoId)
}

class CriarConvidadoUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(convidado: Convidado): AppResult<Unit> =
        problema(convidado)?.let { invalido(it) } ?: repositorio.criarConvidado(convidado.limpo())
}

class AtualizarConvidadoUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(convidado: Convidado): AppResult<Unit> {
        if (convidado.id.isBlank()) return invalido("Convidado inválido.")
        return problema(convidado)?.let { invalido(it) } ?: repositorio.atualizarConvidado(convidado.limpo())
    }
}

class ExcluirConvidadoUseCase @Inject constructor(private val repositorio: MutiraoRepository) {
    suspend operator fun invoke(convidado: Convidado): AppResult<Unit> =
        if (convidado.id.isBlank()) invalido("Convidado inválido.") else repositorio.excluirConvidado(convidado)
}
