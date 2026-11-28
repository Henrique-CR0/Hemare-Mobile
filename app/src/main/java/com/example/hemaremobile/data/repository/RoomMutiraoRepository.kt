package com.example.hemaremobile.data.repository

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.data.local.room.MutiraoDao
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

/** Mutirões no banco do aparelho: funciona sem internet. O Room já tira as consultas da thread da tela. */
@Singleton
class RoomMutiraoRepository @Inject constructor(private val dao: MutiraoDao) : MutiraoRepository {
    override fun origem() = "Banco do aparelho (Room)"

    private fun <T> Flow<List<T>>.comoResultado(): Flow<AppResult<List<T>>> =
        map<List<T>, AppResult<List<T>>> { AppResult.Sucesso(it) }
            .catch { emit(AppResult.Falha(AppError.Desconhecido("Não foi possível ler o banco do aparelho."))) }

    private suspend fun gravar(acao: suspend () -> Unit): AppResult<Unit> = try {
        acao()
        AppResult.Sucesso(Unit)
    } catch (e: Exception) {
        AppResult.Falha(AppError.Desconhecido("Não foi possível gravar no banco do aparelho."))
    }

    override fun observarMutiroes(dono: String) =
        dao.observarMutiroes(dono).map { lista -> lista.map { it.toDomain() } }.comoResultado()

    override suspend fun criarMutirao(mutirao: Mutirao) = gravar {
        dao.inserir(mutirao.copy(id = UUID.randomUUID().toString(), criadoEm = System.currentTimeMillis()).toEntity())
    }

    override suspend fun atualizarMutirao(mutirao: Mutirao) = gravar { check(dao.atualizar(mutirao.toEntity()) == 1) }

    override suspend fun excluirMutirao(mutirao: Mutirao) = gravar { check(dao.excluir(mutirao.toEntity()) == 1) }

    override fun observarConvidados(dono: String, mutiraoId: String) =
        dao.observarConvidados(dono, mutiraoId).map { lista -> lista.map { it.toDomain() } }.comoResultado()

    override suspend fun criarConvidado(convidado: Convidado) = gravar {
        dao.inserirConvidado(convidado.copy(id = UUID.randomUUID().toString(), criadoEm = System.currentTimeMillis()).toEntity())
    }

    override suspend fun atualizarConvidado(convidado: Convidado) =
        gravar { check(dao.atualizarConvidado(convidado.toEntity()) == 1) }

    override suspend fun excluirConvidado(convidado: Convidado) =
        gravar { check(dao.excluirConvidado(convidado.toEntity()) == 1) }
}
