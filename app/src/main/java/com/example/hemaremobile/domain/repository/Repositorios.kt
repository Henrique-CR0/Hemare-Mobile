package com.example.hemaremobile.domain.repository

import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.model.SessaoUsuario
import kotlinx.coroutines.flow.Flow

/** Contrato do login. O domínio não sabe se a conta está no aparelho, na API ou no Firebase. */
interface AuthRepository {
    /** Id de quem está logado no app agora (null = visitante). */
    val usuarioAtualId: Flow<Int?>

    suspend fun autenticar(email: String, senha: String, manter: Boolean = true): AppResult<SessaoUsuario>

    /** O que a pessoa escolheu da última vez em "Manter conectado". */
    suspend fun escolhaManterConectado(): Boolean

    /** Prolonga uma sessão lembrada: cada abertura do app vale mais 30 dias. */
    suspend fun renovar(sessao: SessaoUsuario)
    suspend fun cadastrarDoador(nome: String, email: String, senha: String, convite: String?): AppResult<Unit>
    suspend fun sessaoSalva(): SessaoUsuario?

    /** Reativa no app a conta de uma sessão salva. Devolve false se a conta não existe mais. */
    suspend fun restaurar(sessao: SessaoUsuario): Boolean

    /** Mantém a sessão salva de acordo com quem está logado no app (ex.: hospital que entra ao se cadastrar). */
    suspend fun sincronizarSessao()
    suspend fun encerrar()
}

/** Contrato dos mutirões e convidados: Room (com sincronização pela API) ou Firestore. */
interface MutiraoRepository {
    /** De onde os dados estão vindo, para mostrar na tela. */
    fun origem(): String

    /** Há um servidor para onde enviar as alterações? */
    fun sincroniza(): Boolean

    /** Envia o que está pendente e traz o que há no servidor. Falhar não perde nada do que foi salvo. */
    suspend fun sincronizar(dono: String, mutiraoId: String? = null): AppResult<Unit>

    fun observarMutiroes(dono: String): Flow<AppResult<List<Mutirao>>>
    suspend fun criarMutirao(mutirao: Mutirao): AppResult<Unit>
    suspend fun atualizarMutirao(mutirao: Mutirao): AppResult<Unit>
    suspend fun excluirMutirao(mutirao: Mutirao): AppResult<Unit>

    fun observarConvidados(dono: String, mutiraoId: String): Flow<AppResult<List<Convidado>>>
    suspend fun criarConvidado(convidado: Convidado): AppResult<Unit>
    suspend fun atualizarConvidado(convidado: Convidado): AppResult<Unit>
    suspend fun excluirConvidado(convidado: Convidado): AppResult<Unit>
}
