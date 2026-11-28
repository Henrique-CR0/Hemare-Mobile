package com.example.hemaremobile.presentation.mutirao

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.repository.AuthRepository
import com.example.hemaremobile.domain.repository.MutiraoRepository
import com.example.hemaremobile.domain.usecase.AtualizarConvidadoUseCase
import com.example.hemaremobile.domain.usecase.AtualizarMutiraoUseCase
import com.example.hemaremobile.domain.usecase.CriarConvidadoUseCase
import com.example.hemaremobile.domain.usecase.CriarMutiraoUseCase
import com.example.hemaremobile.domain.usecase.ExcluirConvidadoUseCase
import com.example.hemaremobile.domain.usecase.ExcluirMutiraoUseCase
import com.example.hemaremobile.domain.usecase.ObservarConvidadosUseCase
import com.example.hemaremobile.domain.usecase.ObservarMutiroesUseCase
import com.example.hemaremobile.domain.usecase.SincronizarMutiroesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MutiroesUiState(
    val mutiroes: List<Mutirao> = emptyList(),
    val carregando: Boolean = true,
    val nome: String = "",
    val descricao: String = "",
    val editando: Mutirao? = null,
    val erro: String = "",
    val mensagem: String = "",
    val origem: String = "",
    /** Há servidor: as telas mostram o que ainda não foi enviado. */
    val sincroniza: Boolean = false,
    /** Aviso da última sincronização (sem conexão, por exemplo). */
    val aviso: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MutiroesViewModel @Inject constructor(
    private val observar: ObservarMutiroesUseCase,
    private val criar: CriarMutiraoUseCase,
    private val atualizar: AtualizarMutiraoUseCase,
    private val excluirMutirao: ExcluirMutiraoUseCase,
    private val sincronizar: SincronizarMutiroesUseCase,
    private val autenticacao: AuthRepository,
    private val repositorio: MutiraoRepository
) : ViewModel() {
    private val _estado = MutableStateFlow(MutiroesUiState(origem = repositorio.origem(), sincroniza = repositorio.sincroniza()))
    val estado: StateFlow<MutiroesUiState> = _estado.asStateFlow()
    private var dono = ""

    init {
        viewModelScope.launch {
            autenticacao.usuarioAtualId
                .flatMapLatest { id ->
                    dono = id?.toString().orEmpty()
                    if (id == null) emptyFlow() else { atualizarDoServidor(); observar(dono) }
                }
                .collectLatest { resultado ->
                    _estado.update {
                        when (resultado) {
                            is AppResult.Sucesso -> it.copy(mutiroes = resultado.dado, carregando = false, erro = "")
                            is AppResult.Falha -> it.copy(carregando = false, erro = resultado.erro.mensagem)
                        }
                    }
                }
        }
    }

    /** Não bloqueia a tela: o que já está no aparelho aparece enquanto o servidor responde. */
    fun atualizarDoServidor() {
        if (dono.isBlank()) return
        viewModelScope.launch {
            val r = sincronizar(dono)
            _estado.update { it.copy(aviso = (r as? AppResult.Falha)?.erro?.mensagem.orEmpty()) }
        }
    }

    fun mudarNome(texto: String) = _estado.update { it.copy(nome = texto, erro = "", mensagem = "") }
    fun mudarDescricao(texto: String) = _estado.update { it.copy(descricao = texto) }

    fun editar(mutirao: Mutirao) =
        _estado.update { it.copy(editando = mutirao, nome = mutirao.nome, descricao = mutirao.descricao, erro = "", mensagem = "") }

    fun cancelarEdicao() = _estado.update { it.copy(editando = null, nome = "", descricao = "", erro = "") }

    /** O mesmo botão cria ou atualiza, conforme haja um mutirão em edição. */
    fun salvar() {
        val s = _estado.value
        viewModelScope.launch {
            val r = s.editando?.let { atualizar(it.copy(nome = s.nome, descricao = s.descricao)) }
                ?: criar(Mutirao(dono = dono, nome = s.nome, descricao = s.descricao))
            _estado.update {
                when (r) {
                    is AppResult.Sucesso -> it.copy(
                        editando = null, nome = "", descricao = "", erro = "",
                        mensagem = if (s.editando == null) "Mutirão criado." else "Mutirão atualizado."
                    )
                    is AppResult.Falha -> it.copy(erro = r.erro.mensagem, mensagem = "")
                }
            }
            if (r is AppResult.Sucesso) atualizarDoServidor()
        }
    }

    fun excluir(mutirao: Mutirao) {
        viewModelScope.launch {
            val r = excluirMutirao(mutirao)
            _estado.update {
                when (r) {
                    is AppResult.Sucesso -> it.copy(
                        mensagem = "Mutirão excluído.", erro = "",
                        editando = it.editando?.takeIf { e -> e.id != mutirao.id }
                    )
                    is AppResult.Falha -> it.copy(erro = r.erro.mensagem, mensagem = "")
                }
            }
            if (r is AppResult.Sucesso) atualizarDoServidor()
        }
    }
}

data class ConvidadosUiState(
    val mutirao: Mutirao? = null,
    val convidados: List<Convidado> = emptyList(),
    val carregando: Boolean = true,
    val nome: String = "",
    val observacao: String = "",
    val editando: Convidado? = null,
    val erro: String = "",
    val mensagem: String = "",
    val sincroniza: Boolean = false,
    val aviso: String = ""
) {
    val quantosDoaram: Int get() = convidados.count { it.doou }
}

const val ARGUMENTO_MUTIRAO = "mutiraoId"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ConvidadosViewModel @Inject constructor(
    argumentos: SavedStateHandle,
    private val observarMutiroes: ObservarMutiroesUseCase,
    private val observar: ObservarConvidadosUseCase,
    private val criar: CriarConvidadoUseCase,
    private val atualizar: AtualizarConvidadoUseCase,
    private val excluirConvidado: ExcluirConvidadoUseCase,
    private val sincronizar: SincronizarMutiroesUseCase,
    private val autenticacao: AuthRepository,
    repositorio: MutiraoRepository
) : ViewModel() {
    private val mutiraoId: String = argumentos.get<String>(ARGUMENTO_MUTIRAO).orEmpty()
    private val _estado = MutableStateFlow(ConvidadosUiState(sincroniza = repositorio.sincroniza()))
    val estado: StateFlow<ConvidadosUiState> = _estado.asStateFlow()
    private var dono = ""

    init {
        viewModelScope.launch {
            autenticacao.usuarioAtualId
                .flatMapLatest { id ->
                    dono = id?.toString().orEmpty()
                    if (id == null) emptyFlow() else observarMutiroes(dono)
                }
                .collectLatest { r ->
                    if (r is AppResult.Sucesso) _estado.update { it.copy(mutirao = r.dado.firstOrNull { m -> m.id == mutiraoId }) }
                }
        }
        viewModelScope.launch {
            autenticacao.usuarioAtualId
                .flatMapLatest { id ->
                    if (id == null) emptyFlow() else { atualizarDoServidor(id.toString()); observar(id.toString(), mutiraoId) }
                }
                .collectLatest { r ->
                    _estado.update {
                        when (r) {
                            is AppResult.Sucesso -> it.copy(convidados = r.dado, carregando = false, erro = "")
                            is AppResult.Falha -> it.copy(carregando = false, erro = r.erro.mensagem)
                        }
                    }
                }
        }
    }

    fun mudarNome(texto: String) = _estado.update { it.copy(nome = texto, erro = "", mensagem = "") }
    fun mudarObservacao(texto: String) = _estado.update { it.copy(observacao = texto) }

    fun editar(c: Convidado) =
        _estado.update { it.copy(editando = c, nome = c.nome, observacao = c.observacao, erro = "", mensagem = "") }

    fun cancelarEdicao() = _estado.update { it.copy(editando = null, nome = "", observacao = "", erro = "") }

    private fun atualizarDoServidor(de: String = dono) {
        if (de.isBlank()) return
        viewModelScope.launch {
            val r = sincronizar(de, mutiraoId)
            _estado.update { it.copy(aviso = (r as? AppResult.Falha)?.erro?.mensagem.orEmpty()) }
        }
    }

    private fun aplicar(r: AppResult<Unit>, sucesso: ConvidadosUiState.() -> ConvidadosUiState) {
        _estado.update {
            when (r) {
                is AppResult.Sucesso -> it.sucesso()
                is AppResult.Falha -> it.copy(erro = r.erro.mensagem, mensagem = "")
            }
        }
        if (r is AppResult.Sucesso) atualizarDoServidor()
    }

    fun salvar() {
        val s = _estado.value
        viewModelScope.launch {
            val r = s.editando?.let { atualizar(it.copy(nome = s.nome, observacao = s.observacao)) }
                ?: criar(Convidado(dono = dono, mutiraoId = mutiraoId, nome = s.nome, observacao = s.observacao))
            aplicar(r) {
                copy(
                    editando = null, nome = "", observacao = "", erro = "",
                    mensagem = if (s.editando == null) "Convidado adicionado." else "Convidado atualizado."
                )
            }
        }
    }

    fun alternarDoou(c: Convidado) {
        viewModelScope.launch { aplicar(atualizar(c.copy(doou = !c.doou))) { copy(erro = "", mensagem = "") } }
    }

    fun excluir(c: Convidado) {
        viewModelScope.launch {
            aplicar(excluirConvidado(c)) {
                copy(mensagem = "Convidado removido.", erro = "", editando = editando?.takeIf { it.id != c.id })
            }
        }
    }
}
