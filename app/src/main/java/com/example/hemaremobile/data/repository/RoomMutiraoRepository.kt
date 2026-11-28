package com.example.hemaremobile.data.repository

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.data.local.room.MutiraoDao
import com.example.hemaremobile.data.local.room.Pendencia
import com.example.hemaremobile.data.local.room.toDomain
import com.example.hemaremobile.data.local.room.toEntity
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.MutiraoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mutirões no banco do aparelho: funciona sem internet. Cada alteração fica marcada como pendente,
 * para o [OfflineFirstMutiraoRepository] enviar à API quando houver servidor.
 */
@Singleton
class RoomMutiraoRepository @Inject constructor(private val dao: MutiraoDao) : MutiraoRepository {
    override fun origem() = "Banco do aparelho (Room)"
    override fun sincroniza() = false
    override suspend fun sincronizar(dono: String, mutiraoId: String?): AppResult<Unit> = AppResult.Sucesso(Unit)

    private fun <T> Flow<List<T>>.comoResultado(): Flow<AppResult<List<T>>> =
        map<List<T>, AppResult<List<T>>> { AppResult.Sucesso(it) }
            .catch { emit(AppResult.Falha(AppError.Desconhecido("Não foi possível ler o banco do aparelho."))) }

    private suspend fun gravar(acao: suspend () -> Unit): AppResult<Unit> = try {
        acao()
        AppResult.Sucesso(Unit)
    } catch (e: Exception) {
        AppResult.Falha(AppError.Desconhecido("Não foi possível gravar no banco do aparelho."))
    }

    /** Quem ainda não chegou ao servidor continua "a criar"; o resto vira "a atualizar". */
    private fun aoEditar(anterior: String) = if (anterior == Pendencia.CRIAR) Pendencia.CRIAR else Pendencia.ATUALIZAR

    override fun observarMutiroes(dono: String) =
        dao.observarMutiroes(dono).map { lista -> lista.map { it.toDomain() } }.comoResultado()

    override suspend fun criarMutirao(mutirao: Mutirao) = gravar {
        val novo = mutirao.copy(id = UUID.randomUUID().toString(), criadoEm = System.currentTimeMillis())
        dao.gravarMutiroes(listOf(novo.toEntity(Pendencia.CRIAR)))
    }

    override suspend fun atualizarMutirao(mutirao: Mutirao) = gravar {
        val atual = checkNotNull(dao.mutirao(mutirao.id))
        dao.gravarMutiroes(listOf(mutirao.toEntity(aoEditar(atual.pendencia))))
    }

    override suspend fun excluirMutirao(mutirao: Mutirao) = gravar {
        val atual = checkNotNull(dao.mutirao(mutirao.id))
        // nunca enviado: apaga de vez. Já no servidor: marca, para apagar lá também.
        if (atual.pendencia == Pendencia.CRIAR) dao.apagarMutirao(atual.id)
        else dao.gravarMutiroes(listOf(atual.copy(pendencia = Pendencia.EXCLUIR)))
    }

    override fun observarConvidados(dono: String, mutiraoId: String) =
        dao.observarConvidados(dono, mutiraoId).map { lista -> lista.map { it.toDomain() } }.comoResultado()

    override suspend fun criarConvidado(convidado: Convidado) = gravar {
        val novo = convidado.copy(id = UUID.randomUUID().toString(), criadoEm = System.currentTimeMillis())
        dao.gravarConvidados(listOf(novo.toEntity(Pendencia.CRIAR)))
    }

    override suspend fun atualizarConvidado(convidado: Convidado) = gravar {
        val atual = checkNotNull(dao.convidado(convidado.id))
        dao.gravarConvidados(listOf(convidado.toEntity(aoEditar(atual.pendencia))))
    }

    override suspend fun excluirConvidado(convidado: Convidado) = gravar {
        val atual = checkNotNull(dao.convidado(convidado.id))
        if (atual.pendencia == Pendencia.CRIAR) dao.apagarConvidado(atual.id)
        else dao.gravarConvidados(listOf(atual.copy(pendencia = Pendencia.EXCLUIR)))
    }
}
