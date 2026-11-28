package com.example.hemaremobile.data.repository

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.core.registrar
import com.example.hemaremobile.data.api.ErroApi
import com.example.hemaremobile.data.local.room.MutiraoDao
import com.example.hemaremobile.data.local.room.Pendencia
import com.example.hemaremobile.data.local.room.toDomain
import com.example.hemaremobile.data.local.room.toEntity
import com.example.hemaremobile.data.remote.Conexao
import com.example.hemaremobile.data.remote.MutiraoRemoteDataSource
import com.example.hemaremobile.domain.repository.MutiraoRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

private const val SEM_CONEXAO = "Sem conexão com o servidor: tudo fica salvo no aparelho e será enviado depois."

/**
 * "Primeiro o aparelho": a tela sempre lê e grava no Room (delegado a [local]), então funciona sem internet.
 * Com um servidor configurado, [sincronizar] envia o que está pendente e depois traz o que há no servidor.
 */
class OfflineFirstMutiraoRepository(
    private val local: RoomMutiraoRepository,
    private val dao: MutiraoDao,
    private val remoto: MutiraoRemoteDataSource,
    private val endereco: () -> String?,
    private val token: suspend () -> String?
) : MutiraoRepository by local {
    private val trava = Mutex() // duas telas não enviam a mesma pendência ao mesmo tempo

    override fun origem(): String =
        endereco()?.let { "Banco do aparelho, sincronizado com $it" } ?: local.origem()

    override fun sincroniza() = endereco() != null

    override suspend fun sincronizar(dono: String, mutiraoId: String?): AppResult<Unit> {
        val base = endereco() ?: return AppResult.Sucesso(Unit)
        val t = token() ?: return AppResult.Falha(
            AppError.NaoAutorizado("Para sincronizar, saia e entre de novo com o servidor ligado. Os dados estão salvos no aparelho.")
        )
        val conexao = Conexao(base, t)
        return trava.withLock {
            try {
                enviar(conexao, dono)
                receber(conexao, dono, mutiraoId)
                AppResult.Sucesso(Unit)
            } catch (e: ErroApi) {
                val texto = e.message ?: "O servidor recusou o pedido."
                AppResult.Falha(if (e.codigo == 401 || e.codigo == 403) AppError.NaoAutorizado(texto) else AppError.Rede(texto))
            } catch (e: IOException) {
                registrar("sincronização dos mutirões falhou: ${e.message}")
                AppResult.Falha(AppError.Rede(SEM_CONEXAO))
            }
        }
    }

    /** Ordem importa: mutirões novos antes dos convidados deles; convidados apagados antes dos mutirões. */
    private suspend fun enviar(c: Conexao, dono: String) {
        val mutiroes = dao.mutiroesPendentes(dono)
        mutiroes.filter { it.pendencia != Pendencia.EXCLUIR }.forEach { enviado ->
            if (enviado.pendencia == Pendencia.CRIAR) remoto.criar(c, enviado.toDomain()) else remoto.atualizar(c, enviado.toDomain())
            // só marca como sincronizado se ninguém editou enquanto enviava
            if (dao.mutirao(enviado.id) == enviado) dao.gravarMutiroes(listOf(enviado.copy(pendencia = Pendencia.NENHUMA)))
        }

        val sendoApagados = mutiroes.filter { it.pendencia == Pendencia.EXCLUIR }.map { it.id }.toSet()
        dao.convidadosPendentes(dono).filter { it.mutiraoId !in sendoApagados }.forEach { enviado ->
            if (enviado.pendencia == Pendencia.EXCLUIR) {
                remoto.excluirConvidado(c, enviado.id)
                dao.apagarConvidado(enviado.id)
            } else {
                if (enviado.pendencia == Pendencia.CRIAR) remoto.criar(c, enviado.toDomain()) else remoto.atualizar(c, enviado.toDomain())
                if (dao.convidado(enviado.id) == enviado) dao.gravarConvidados(listOf(enviado.copy(pendencia = Pendencia.NENHUMA)))
            }
        }

        sendoApagados.forEach { id ->
            remoto.excluirMutirao(c, id)
            dao.apagarMutirao(id)
        }
    }

    private suspend fun receber(c: Conexao, dono: String, mutiraoId: String?) {
        val mutiroes = remoto.mutiroes(c, dono)
        dao.receberMutiroes(dono, mutiroes.map { it.toEntity(Pendencia.NENHUMA) })
        if (mutiraoId != null && dao.mutirao(mutiraoId) != null && mutiroes.any { it.id == mutiraoId }) {
            val convidados = remoto.convidados(c, dono, mutiraoId)
            dao.receberConvidados(dono, mutiraoId, convidados.map { it.toEntity(Pendencia.NENHUMA) })
        }
    }
}
