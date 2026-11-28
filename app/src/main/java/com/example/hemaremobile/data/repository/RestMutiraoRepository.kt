package com.example.hemaremobile.data.repository

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.core.registrar
import com.example.hemaremobile.data.api.ApiHemare
import com.example.hemaremobile.data.api.ErroApi
import com.example.hemaremobile.data.api.toDomain
import com.example.hemaremobile.data.api.toDto
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.MutiraoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.mapLatest
import java.io.IOException

/**
 * Mutirões pela API REST (GET, POST, PUT e DELETE), com o token do login no cabeçalho.
 * A API não avisa mudanças, então a lista é buscada de novo depois de cada gravação.
 */
class RestMutiraoRepository(
    private val endereco: () -> String?,
    private val token: suspend () -> String?
) : MutiraoRepository {
    private val versao = MutableStateFlow(0)

    override fun origem() = "API do Hemare (${endereco() ?: "sem endereço"})"

    private suspend fun api(): ApiHemare {
        val base = endereco() ?: throw IOException("Sem endereço de servidor.")
        val t = token() ?: throw ErroApi(401, "Sua sessão não tem o token da API. Saia e entre de novo com o servidor ligado.")
        return ApiHemare(base, t)
    }

    private suspend fun <T> executar(acao: suspend (ApiHemare) -> T): AppResult<T> = try {
        AppResult.Sucesso(acao(api()))
    } catch (e: ErroApi) {
        val texto = e.message ?: "O servidor recusou o pedido."
        AppResult.Falha(if (e.codigo == 401 || e.codigo == 403) AppError.NaoAutorizado(texto) else AppError.Rede(texto))
    } catch (e: IOException) {
        registrar("API de mutirões falhou: ${e.message}")
        AppResult.Falha(AppError.Rede("Não consegui falar com o servidor. Confira o endereço e a internet."))
    }

    private suspend fun gravar(acao: suspend (ApiHemare) -> Unit): AppResult<Unit> =
        executar(acao).also { if (it is AppResult.Sucesso) versao.value++ }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observarMutiroes(dono: String) = versao.mapLatest {
        executar { api -> api.chamar { mutiroes().map { it.toDomain(dono) } } }
    }

    override suspend fun criarMutirao(mutirao: Mutirao) =
        gravar { api -> api.chamar { criarMutirao(mutirao.toDto()) } }

    override suspend fun atualizarMutirao(mutirao: Mutirao) =
        gravar { api -> api.chamar { atualizarMutirao(mutirao.id, mutirao.toDto()) } }

    override suspend fun excluirMutirao(mutirao: Mutirao) =
        gravar { api -> api.confirmar { excluirMutirao(mutirao.id) } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observarConvidados(dono: String, mutiraoId: String) = versao.mapLatest {
        executar { api -> api.chamar { convidados(mutiraoId).map { it.toDomain(dono) } } }
    }

    override suspend fun criarConvidado(convidado: Convidado) =
        gravar { api -> api.chamar { criarConvidado(convidado.mutiraoId, convidado.toDto()) } }

    override suspend fun atualizarConvidado(convidado: Convidado) =
        gravar { api -> api.chamar { atualizarConvidado(convidado.id, convidado.toDto()) } }

    override suspend fun excluirConvidado(convidado: Convidado) =
        gravar { api -> api.confirmar { excluirConvidado(convidado.id) } }
}
