package com.example.hemaremobile.data.remote

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.core.registrar
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.MutiraoRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mutirões no Cloud Firestore, com escuta em tempo real. Coleções "mutiroes" e "convidados";
 * cada documento guarda o uid do Firebase Auth do dono (usado pelas regras de segurança, ver firestore.rules).
 */
@Singleton
class FirestoreMutiraoRepository @Inject constructor(private val autenticacao: AutenticacaoFirebase) : MutiraoRepository {
    private val banco get() = FirebaseFirestore.getInstance()
    private val mutiroes get() = banco.collection("mutiroes")
    private val convidados get() = banco.collection("convidados")

    override fun origem() = "Nuvem (Cloud Firestore)"
    override fun sincroniza() = false // o próprio Firestore guarda em cache e sincroniza
    override suspend fun sincronizar(dono: String, mutiraoId: String?): AppResult<Unit> = AppResult.Sucesso(Unit)

    private fun semLogin() = AppResult.Falha(AppError.NaoAutorizado("Entre de novo para sincronizar com a nuvem."))

    private fun <T> observar(consulta: (String) -> Query, converter: (String, Map<String, Any?>) -> T): Flow<AppResult<List<T>>> =
        callbackFlow {
            val uid = autenticacao.uid
            if (uid == null) {
                trySend(semLogin())
                close()
                return@callbackFlow
            }
            val escuta = consulta(uid).addSnapshotListener { foto, erro ->
                if (erro != null) {
                    registrar("Firestore: ${erro.message}")
                    trySend(AppResult.Falha(FirebaseExceptionMapper.mapear(erro)))
                    return@addSnapshotListener
                }
                trySend(AppResult.Sucesso(foto?.documents.orEmpty().map { converter(it.id, it.data.orEmpty()) }))
            }
            awaitClose { escuta.remove() }
        }

    private suspend fun gravar(acao: suspend (String) -> Unit): AppResult<Unit> {
        val uid = autenticacao.uid ?: return semLogin()
        return try {
            acao(uid)
            AppResult.Sucesso(Unit)
        } catch (e: Exception) {
            AppResult.Falha(FirebaseExceptionMapper.mapear(e))
        }
    }

    private fun campos(m: Mutirao, uid: String) =
        mapOf("userId" to uid, "nome" to m.nome, "descricao" to m.descricao, "criadoEm" to m.criadoEm)

    private fun campos(c: Convidado, uid: String) = mapOf(
        "userId" to uid, "mutiraoId" to c.mutiraoId, "nome" to c.nome, "observacao" to c.observacao,
        "doou" to c.doou, "criadoEm" to c.criadoEm
    )

    override fun observarMutiroes(dono: String) = observar(
        { uid -> mutiroes.whereEqualTo("userId", uid).orderBy("criadoEm", Query.Direction.DESCENDING) },
        { id, d -> Mutirao(id, dono, d["nome"] as? String ?: "", d["descricao"] as? String ?: "", d["criadoEm"] as? Long ?: 0L) }
    )

    override suspend fun criarMutirao(mutirao: Mutirao) = gravar { uid ->
        mutiroes.document().set(campos(mutirao.copy(criadoEm = System.currentTimeMillis()), uid)).await()
    }

    override suspend fun atualizarMutirao(mutirao: Mutirao) =
        gravar { uid -> mutiroes.document(mutirao.id).set(campos(mutirao, uid)).await() }

    override suspend fun excluirMutirao(mutirao: Mutirao) = gravar { uid ->
        val filhos = convidados.whereEqualTo("userId", uid).whereEqualTo("mutiraoId", mutirao.id).get().await()
        val lote = banco.batch()
        filhos.documents.forEach { lote.delete(it.reference) }
        lote.delete(mutiroes.document(mutirao.id))
        lote.commit().await()
    }

    override fun observarConvidados(dono: String, mutiraoId: String) = observar(
        { uid ->
            convidados.whereEqualTo("userId", uid).whereEqualTo("mutiraoId", mutiraoId)
                .orderBy("criadoEm", Query.Direction.DESCENDING)
        },
        { id, d ->
            Convidado(
                id, dono, mutiraoId, d["nome"] as? String ?: "", d["observacao"] as? String ?: "",
                d["doou"] as? Boolean ?: false, d["criadoEm"] as? Long ?: 0L
            )
        }
    )

    override suspend fun criarConvidado(convidado: Convidado) = gravar { uid ->
        convidados.document().set(campos(convidado.copy(criadoEm = System.currentTimeMillis()), uid)).await()
    }

    override suspend fun atualizarConvidado(convidado: Convidado) =
        gravar { uid -> convidados.document(convidado.id).set(campos(convidado, uid)).await() }

    override suspend fun excluirConvidado(convidado: Convidado) = gravar { convidados.document(convidado.id).delete().await() }
}
