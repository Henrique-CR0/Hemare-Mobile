package com.example.hemaremobile.data.remote

import com.example.hemaremobile.data.api.ApiHemare
import com.example.hemaremobile.data.api.ErroApi
import com.example.hemaremobile.data.api.FabricaApi
import com.example.hemaremobile.data.api.toDomain
import com.example.hemaremobile.data.api.toDto
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import javax.inject.Inject

/** Para qual servidor falar e com que token (o do login). */
data class Conexao(val endereco: String, val token: String)

/** Fonte remota dos mutirões: só fala com a API REST e devolve tipos do domínio. */
class MutiraoRemoteDataSource @Inject constructor(private val fabrica: FabricaApi) {
    private fun api(c: Conexao): ApiHemare = fabrica.api(c.endereco, c.token)

    suspend fun mutiroes(c: Conexao, dono: String): List<Mutirao> = api(c).chamar { mutiroes().map { it.toDomain(dono) } }

    suspend fun criar(c: Conexao, m: Mutirao) {
        api(c).chamar { criarMutirao(m.toDto()) }
    }

    suspend fun atualizar(c: Conexao, m: Mutirao) {
        api(c).chamar { atualizarMutirao(m.id, m.toDto()) }
    }

    suspend fun excluirMutirao(c: Conexao, id: String) = jaApagadoTambemVale { api(c).confirmar { excluirMutirao(id) } }

    suspend fun convidados(c: Conexao, dono: String, mutiraoId: String): List<Convidado> =
        api(c).chamar { convidados(mutiraoId).map { it.toDomain(dono) } }

    suspend fun criar(c: Conexao, convidado: Convidado) {
        api(c).chamar { criarConvidado(convidado.mutiraoId, convidado.toDto()) }
    }

    suspend fun atualizar(c: Conexao, convidado: Convidado) {
        api(c).chamar { atualizarConvidado(convidado.id, convidado.toDto()) }
    }

    suspend fun excluirConvidado(c: Conexao, id: String) = jaApagadoTambemVale { api(c).confirmar { excluirConvidado(id) } }

    /** Se o servidor já não tem o registro, o objetivo (não existir) está cumprido. */
    private suspend fun jaApagadoTambemVale(acao: suspend () -> Unit) {
        try {
            acao()
        } catch (e: ErroApi) {
            if (e.codigo != 404) throw e
        }
    }
}
