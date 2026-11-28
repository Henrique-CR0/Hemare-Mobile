package com.example.hemaremobile.data.repository

import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.data.remote.ConfiguracaoFirebase
import com.example.hemaremobile.data.remote.FirestoreMutiraoRepository
import com.example.hemaremobile.data.session.SessaoLocal
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.MutiraoRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Escolhe a fonte dos mutirões sem que telas, ViewModels ou casos de uso percebam:
 * 1. Firestore, se o app foi compilado com o Firebase; 2. API REST, se há um servidor configurado; 3. Room (aparelho).
 */
@Singleton
class MutiraoRepositorySelecionavel @Inject constructor(
    private val room: RoomMutiraoRepository,
    private val firestore: FirestoreMutiraoRepository,
    private val firebase: ConfiguracaoFirebase,
    private val store: HemareStore,
    sessao: SessaoLocal
) : MutiraoRepository {
    private val rest = RestMutiraoRepository({ store.atual().servidor }, { sessao.ler()?.token })

    private fun atual(): MutiraoRepository = when {
        firebase.configurado() -> firestore
        store.atual().servidor != null -> rest
        else -> room
    }

    override fun origem() = atual().origem()
    override fun observarMutiroes(dono: String) = atual().observarMutiroes(dono)
    override suspend fun criarMutirao(mutirao: Mutirao) = atual().criarMutirao(mutirao)
    override suspend fun atualizarMutirao(mutirao: Mutirao) = atual().atualizarMutirao(mutirao)
    override suspend fun excluirMutirao(mutirao: Mutirao) = atual().excluirMutirao(mutirao)
    override fun observarConvidados(dono: String, mutiraoId: String) = atual().observarConvidados(dono, mutiraoId)
    override suspend fun criarConvidado(convidado: Convidado) = atual().criarConvidado(convidado)
    override suspend fun atualizarConvidado(convidado: Convidado) = atual().atualizarConvidado(convidado)
    override suspend fun excluirConvidado(convidado: Convidado) = atual().excluirConvidado(convidado)
}
