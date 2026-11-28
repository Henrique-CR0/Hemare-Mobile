package com.example.hemaremobile.data.repository

import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.data.local.room.MutiraoDao
import com.example.hemaremobile.data.remote.ConfiguracaoFirebase
import com.example.hemaremobile.data.remote.FirestoreMutiraoRepository
import com.example.hemaremobile.data.remote.MutiraoRemoteDataSource
import com.example.hemaremobile.data.session.SessaoLocal
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.MutiraoRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Escolhe a fonte dos mutirões sem que telas, ViewModels ou casos de uso percebam:
 * Firestore (que tem cache próprio), se o app foi compilado com o Firebase; senão, o Room do aparelho,
 * sincronizado com a API quando há um servidor configurado.
 */
@Singleton
class MutiraoRepositorySelecionavel @Inject constructor(
    room: RoomMutiraoRepository,
    dao: MutiraoDao,
    remoto: MutiraoRemoteDataSource,
    private val firestore: FirestoreMutiraoRepository,
    private val firebase: ConfiguracaoFirebase,
    store: HemareStore,
    sessao: SessaoLocal
) : MutiraoRepository {
    private val offline = OfflineFirstMutiraoRepository(room, dao, remoto, { store.atual().servidor }, { sessao.ler()?.token })

    private fun atual(): MutiraoRepository = if (firebase.configurado()) firestore else offline

    override fun origem() = atual().origem()
    override fun sincroniza() = atual().sincroniza()
    override suspend fun sincronizar(dono: String, mutiraoId: String?) = atual().sincronizar(dono, mutiraoId)
    override fun observarMutiroes(dono: String) = atual().observarMutiroes(dono)
    override suspend fun criarMutirao(mutirao: Mutirao) = atual().criarMutirao(mutirao)
    override suspend fun atualizarMutirao(mutirao: Mutirao) = atual().atualizarMutirao(mutirao)
    override suspend fun excluirMutirao(mutirao: Mutirao) = atual().excluirMutirao(mutirao)
    override fun observarConvidados(dono: String, mutiraoId: String) = atual().observarConvidados(dono, mutiraoId)
    override suspend fun criarConvidado(convidado: Convidado) = atual().criarConvidado(convidado)
    override suspend fun atualizarConvidado(convidado: Convidado) = atual().atualizarConvidado(convidado)
    override suspend fun excluirConvidado(convidado: Convidado) = atual().excluirConvidado(convidado)
}
