package com.example.hemaremobile.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.core.registrar
import com.example.hemaremobile.domain.repository.AuthRepository
import com.example.hemaremobile.domain.usecase.AutoLoginUseCase
import com.example.hemaremobile.domain.usecase.LoginUseCase
import com.example.hemaremobile.domain.usecase.LogoutUseCase
import com.example.hemaremobile.domain.usecase.RegisterUseCase
import com.example.hemaremobile.domain.usecase.ResultadoAutoLogin
import com.example.hemaremobile.domain.usecase.VerificarExpiracaoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    /** Ainda conferindo a sessão salva (auto-login). */
    val verificando: Boolean = true,
    val carregando: Boolean = false,
    val erro: String = "",
    /** Aviso mostrado na tela de entrada, como "sua sessão expirou". */
    val aviso: String = "",
    /** Última escolha de "Manter conectado" (já vem marcada na primeira vez). */
    val manterConectado: Boolean = true
)

private const val SESSAO_EXPIROU = "Sua sessão expirou. Entre de novo."

/** Login, cadastro, auto-login e logout. A tela só observa o estado e envia eventos. */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val login: LoginUseCase,
    private val registrarConta: RegisterUseCase,
    private val autoLogin: AutoLoginUseCase,
    private val verificarExpiracao: VerificarExpiracaoUseCase,
    private val logout: LogoutUseCase,
    private val repositorio: AuthRepository
) : ViewModel() {
    private val _estado = MutableStateFlow(AuthUiState())
    val estado: StateFlow<AuthUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            val escolha = repositorio.escolhaManterConectado()
            _estado.update { it.copy(manterConectado = escolha) }
            val resultado = autoLogin()
            registrar("auto-login: ${resultado.javaClass.simpleName}")
            _estado.update {
                it.copy(verificando = false, aviso = if (resultado is ResultadoAutoLogin.Expirada) SESSAO_EXPIROU else "")
            }
            // Daqui em diante, toda entrada ou saída (inclusive pelo cadastro de hospital) atualiza a sessão salva.
            repositorio.usuarioAtualId.collect { repositorio.sincronizarSessao() }
        }
    }

    fun entrar(email: String, senha: String, manter: Boolean, aoResultado: (Boolean) -> Unit) {
        if (_estado.value.carregando) return
        _estado.update { it.copy(carregando = true, erro = "", aviso = "", manterConectado = manter) }
        viewModelScope.launch {
            val r = login(email, senha, manter)
            _estado.update { it.copy(carregando = false, erro = (r as? AppResult.Falha)?.erro?.mensagem.orEmpty()) }
            aoResultado(r is AppResult.Sucesso)
        }
    }

    fun cadastrar(nome: String, email: String, senha: String, convite: String?, aoResultado: (String?) -> Unit) {
        viewModelScope.launch {
            val r = registrarConta(nome, email, senha, convite)
            aoResultado((r as? AppResult.Falha)?.erro?.mensagem)
        }
    }

    fun sair() {
        viewModelScope.launch {
            logout()
            _estado.update { it.copy(erro = "", aviso = "") }
        }
    }

    /** O app voltou para a frente: a sessão de 1 hora pode ter vencido. */
    fun aoRetomar() {
        if (_estado.value.verificando) return
        viewModelScope.launch {
            if (verificarExpiracao()) _estado.update { it.copy(aviso = SESSAO_EXPIROU) }
        }
    }

    fun limparErro() {
        _estado.update { it.copy(erro = "") }
    }
}
