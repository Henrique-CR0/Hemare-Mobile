package com.example.hemaremobile.data.repository

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.core.registrar
import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.data.api.FabricaApi
import com.example.hemaremobile.data.remote.AutenticacaoRemota
import com.example.hemaremobile.data.session.SessaoLocal
import com.example.hemaremobile.domain.model.SessaoUsuario
import com.example.hemaremobile.domain.repository.AuthRepository
import com.example.hemaremobile.domain.usecase.Relogio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Login: confere a conta no app, busca o token da API (se houver servidor) e guarda a sessão cifrada. */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val store: HemareStore,
    private val sessaoLocal: SessaoLocal,
    private val firebase: AutenticacaoRemota,
    private val relogio: Relogio,
    private val fabrica: FabricaApi
) : AuthRepository {
    private val trava = Mutex() // login e sincronização não podem gravar a sessão ao mesmo tempo

    override val usuarioAtualId: Flow<Int?> = store.estado.map { it.sessaoUsuarioId }.distinctUntilChanged()

    private fun novaSessao(id: Int, email: String, token: String?, lembrar: Boolean) =
        SessaoUsuario(id, email, token, relogio.agora() + SessaoUsuario.validade(lembrar), lembrar)

    override suspend fun escolhaManterConectado(): Boolean = sessaoLocal.escolhaManter()

    override suspend fun renovar(sessao: SessaoUsuario) {
        if (sessao.lembrar) sessaoLocal.salvar(sessao.copy(expiraEm = relogio.agora() + SessaoUsuario.VALIDADE_LEMBRADA_MS))
    }

    override suspend fun autenticar(email: String, senha: String, manter: Boolean): AppResult<SessaoUsuario> = trava.withLock {
        val resposta = store.entrar(email, senha)
        val usuario = store.atual().usuario
        if (!resposta.ok || usuario == null) return@withLock AppResult.Falha(AppError.Validacao(resposta.msg))

        // O token é um extra: sem servidor (ou se ele recusar), o login do app continua valendo.
        val token = store.atual().servidor?.let { base ->
            try {
                fabrica.api(base).login(usuario.email, senha).token
            } catch (e: IOException) {
                registrar("login na API não foi possível: ${e.message}")
                null
            }
        }
        firebase.entrarOuCriar(usuario.email, senha)

        val sessao = novaSessao(usuario.id, usuario.email, token, manter)
        sessaoLocal.salvarEscolhaManter(manter)
        sessaoLocal.salvar(sessao)
        AppResult.Sucesso(sessao)
    }

    override suspend fun cadastrarDoador(nome: String, email: String, senha: String, convite: String?): AppResult<Unit> {
        val r = store.cadastrarDoador(nome, email, senha, convite)
        return if (r.ok) AppResult.Sucesso(Unit) else AppResult.Falha(AppError.Validacao(r.msg))
    }

    override suspend fun sessaoSalva(): SessaoUsuario? = sessaoLocal.ler()

    override suspend fun restaurar(sessao: SessaoUsuario): Boolean {
        val estado = store.atual()
        if (estado.usuarios.none { it.id == sessao.uid }) return false
        if (estado.sessaoUsuarioId != sessao.uid) store.definir(estado.copy(sessaoUsuarioId = sessao.uid))
        return true
    }

    override suspend fun sincronizarSessao() = trava.withLock {
        val id = store.atual().sessaoUsuarioId
        val salva = sessaoLocal.ler()
        val usuario = store.atual().usuario
        if (id == null) {
            if (salva != null) sessaoLocal.limpar()
        } else if (salva?.uid != id && usuario != null) {
            sessaoLocal.salvar(novaSessao(id, usuario.email, null, sessaoLocal.escolhaManter()))
        }
    }

    override suspend fun encerrar() {
        if (store.atual().sessaoUsuarioId != null) store.sair()
        firebase.sair()
        sessaoLocal.limpar()
    }
}
