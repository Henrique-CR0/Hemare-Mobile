package com.example.hemaremobile.fakes

import com.example.hemaremobile.data.local.room.ConvidadoEntity
import com.example.hemaremobile.data.local.room.MutiraoDao
import com.example.hemaremobile.data.local.room.MutiraoEntity
import com.example.hemaremobile.data.local.room.Pendencia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** DAO em memória, com o mesmo comportamento das consultas do Room (inclusive a cascata). */
class FakeMutiraoDao : MutiraoDao {
    private val mutiroes = MutableStateFlow<List<MutiraoEntity>>(emptyList())
    private val convidados = MutableStateFlow<List<ConvidadoEntity>>(emptyList())

    override fun observarMutiroes(dono: String) = mutiroes.map { l ->
        l.filter { it.dono == dono && it.pendencia != Pendencia.EXCLUIR }.sortedByDescending { it.criadoEm }
    }

    override fun observarConvidados(dono: String, mutiraoId: String) = convidados.map { l ->
        l.filter { it.dono == dono && it.mutiraoId == mutiraoId && it.pendencia != Pendencia.EXCLUIR }.sortedByDescending { it.criadoEm }
    }

    override suspend fun mutirao(id: String) = mutiroes.value.firstOrNull { it.id == id }
    override suspend fun convidado(id: String) = convidados.value.firstOrNull { it.id == id }

    override suspend fun gravarMutiroes(mutiroes: List<MutiraoEntity>) {
        val novos = mutiroes.map { it.id }.toSet()
        this.mutiroes.value = this.mutiroes.value.filter { it.id !in novos } + mutiroes
    }

    override suspend fun gravarConvidados(convidados: List<ConvidadoEntity>) {
        val novos = convidados.map { it.id }.toSet()
        this.convidados.value = this.convidados.value.filter { it.id !in novos } + convidados
    }

    override suspend fun apagarMutirao(id: String): Int {
        val antes = mutiroes.value.size
        mutiroes.value = mutiroes.value.filter { it.id != id }
        convidados.value = convidados.value.filter { it.mutiraoId != id }
        return antes - mutiroes.value.size
    }

    override suspend fun apagarConvidado(id: String): Int {
        val antes = convidados.value.size
        convidados.value = convidados.value.filter { it.id != id }
        return antes - convidados.value.size
    }

    override suspend fun mutiroesPendentes(dono: String) =
        mutiroes.value.filter { it.dono == dono && it.pendencia != Pendencia.NENHUMA }.sortedBy { it.criadoEm }

    override suspend fun convidadosPendentes(dono: String) =
        convidados.value.filter { it.dono == dono && it.pendencia != Pendencia.NENHUMA }.sortedBy { it.criadoEm }

    override suspend fun apagarMutiroesSincronizadosFora(dono: String, manter: List<String>) {
        mutiroes.value.filter { it.dono == dono && it.pendencia == Pendencia.NENHUMA && it.id !in manter }
            .forEach { apagarMutirao(it.id) }
    }

    override suspend fun apagarConvidadosSincronizadosFora(dono: String, mutiraoId: String, manter: List<String>) {
        convidados.value = convidados.value.filterNot {
            it.dono == dono && it.mutiraoId == mutiraoId && it.pendencia == Pendencia.NENHUMA && it.id !in manter
        }
    }
}
