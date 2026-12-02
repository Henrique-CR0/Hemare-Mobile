package com.example.hemaremobile.fakes

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.data.remote.AutenticacaoRemota
import com.example.hemaremobile.data.session.SessaoLocal
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.model.SessaoUsuario
import com.example.hemaremobile.domain.repository.AuthRepository
import com.example.hemaremobile.domain.repository.MutiraoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

// "Fakes": implementam os mesmos contratos, mas guardam tudo em memória. Assim as regras são testadas
// sem banco, sem rede e sem Android.

class FakeMutiraoRepository : MutiraoRepository {
    val mutiroes = MutableStateFlow<List<Mutirao>>(emptyList())
    val convidados = MutableStateFlow<List<Convidado>>(emptyList())
    var chamadasDeGravacao = 0
    var falhar = false
    private var proximo = 1

    private fun gravar(acao: () -> Unit): AppResult<Unit> {
        chamadasDeGravacao++
        if (falhar) return AppResult.Falha(AppError.Rede("Sem conexão."))
        acao()
        return AppResult.Sucesso(Unit)
    }

    override fun origem() = "memória"
    var temServidor = false
    var falhaAoSincronizar: AppError? = null
    var sincronizacoes = 0
    override fun sincroniza() = temServidor
    override suspend fun sincronizar(dono: String, mutiraoId: String?): AppResult<Unit> {
        sincronizacoes++
        return falhaAoSincronizar?.let { AppResult.Falha(it) } ?: AppResult.Sucesso(Unit)
    }

    override fun observarMutiroes(dono: String) =
        mutiroes.map<List<Mutirao>, AppResult<List<Mutirao>>> { l -> AppResult.Sucesso(l.filter { it.dono == dono }) }

    override suspend fun criarMutirao(mutirao: Mutirao) = gravar { mutiroes.value += mutirao.copy(id = "m${proximo++}") }

    override suspend fun atualizarMutirao(mutirao: Mutirao) =
        gravar { mutiroes.value = mutiroes.value.map { if (it.id == mutirao.id) mutirao else it } }

    override suspend fun excluirMutirao(mutirao: Mutirao) = gravar {
        mutiroes.value = mutiroes.value.filter { it.id != mutirao.id }
        convidados.value = convidados.value.filter { it.mutiraoId != mutirao.id }
    }

    override fun observarConvidados(dono: String, mutiraoId: String) =
        convidados.map<List<Convidado>, AppResult<List<Convidado>>> { l ->
            AppResult.Sucesso(l.filter { it.dono == dono && it.mutiraoId == mutiraoId })
        }

    override suspend fun criarConvidado(convidado: Convidado) = gravar { convidados.value += convidado.copy(id = "c${proximo++}") }

    override suspend fun atualizarConvidado(convidado: Convidado) =
        gravar { convidados.value = convidados.value.map { if (it.id == convidado.id) convidado else it } }

    override suspend fun excluirConvidado(convidado: Convidado) =
        gravar { convidados.value = convidados.value.filter { it.id != convidado.id } }
}

class FakeAuthRepository(var salva: SessaoUsuario? = null, var contaExiste: Boolean = true) : AuthRepository {
    override val usuarioAtualId = MutableStateFlow<Int?>(null)
    var chamadasDeLogin = 0
    var chamadasDeCadastro = 0
    var encerramentos = 0
    var restaurada: SessaoUsuario? = null

    var ultimoManter: Boolean? = null
    var renovadas = 0
    var escolha = true

    override suspend fun escolhaManterConectado() = escolha

    override suspend fun renovar(sessao: SessaoUsuario) {
        renovadas++
    }

    override suspend fun autenticar(email: String, senha: String, manter: Boolean): AppResult<SessaoUsuario> {
        chamadasDeLogin++
        ultimoManter = manter
        val s = SessaoUsuario(1, email, null, Long.MAX_VALUE, manter)
        salva = s
        usuarioAtualId.value = 1
        return AppResult.Sucesso(s)
    }

    override suspend fun cadastrarDoador(nome: String, email: String, senha: String, convite: String?): AppResult<Unit> {
        chamadasDeCadastro++
        return AppResult.Sucesso(Unit)
    }

    override suspend fun sessaoSalva() = salva

    override suspend fun restaurar(sessao: SessaoUsuario): Boolean {
        if (!contaExiste) return false
        restaurada = sessao
        usuarioAtualId.value = sessao.uid
        return true
    }

    override suspend fun sincronizarSessao() {}

    override suspend fun encerrar() {
        encerramentos++
        salva = null
        usuarioAtualId.value = null
    }
}

class FakeSessaoLocal : SessaoLocal {
    var sessao: SessaoUsuario? = null
    override suspend fun ler() = sessao
    override suspend fun salvar(sessao: SessaoUsuario) { this.sessao = sessao }
    override suspend fun limpar() { sessao = null }
    var escolha: Boolean? = null
    override suspend fun escolhaManter() = escolha ?: true
    override suspend fun salvarEscolhaManter(manter: Boolean) { escolha = manter }
}

class FakeAutenticacaoRemota : AutenticacaoRemota {
    var entradas = 0
    var saidas = 0
    override suspend fun entrarOuCriar(email: String, senha: String) { entradas++ }
    override fun sair() { saidas++ }
}
