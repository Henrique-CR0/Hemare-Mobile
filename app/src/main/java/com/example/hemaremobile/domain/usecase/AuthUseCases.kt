package com.example.hemaremobile.domain.usecase

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.domain.model.SessaoUsuario
import com.example.hemaremobile.domain.repository.AuthRepository
import javax.inject.Inject

/** Hora atual. É uma dependência para os testes poderem "viajar no tempo". */
fun interface Relogio {
    fun agora(): Long
}

private fun invalido(mensagem: String) = AppResult.Falha(AppError.Validacao(mensagem))

class LoginUseCase @Inject constructor(private val repositorio: AuthRepository) {
    suspend operator fun invoke(email: String, senha: String, manter: Boolean = true): AppResult<SessaoUsuario> {
        if (email.isBlank() || senha.isEmpty()) return invalido("Informe e-mail e senha.")
        return repositorio.autenticar(email.trim(), senha, manter)
    }
}

class RegisterUseCase @Inject constructor(private val repositorio: AuthRepository) {
    suspend operator fun invoke(nome: String, email: String, senha: String, convite: String?): AppResult<Unit> {
        if (nome.isBlank() || email.isBlank() || senha.isEmpty()) return invalido("Preencha todos os campos.")
        if (senha.length < 8) return invalido("A senha deve ter pelo menos 8 caracteres.")
        return repositorio.cadastrarDoador(nome.trim(), email.trim(), senha, convite?.trim()?.ifBlank { null })
    }
}

sealed class ResultadoAutoLogin {
    data class Ativa(val sessao: SessaoUsuario) : ResultadoAutoLogin()
    object SemSessao : ResultadoAutoLogin()
    object Expirada : ResultadoAutoLogin()
}

/** Ao abrir o app: só entra direto se houver sessão salva, dentro da validade e de uma conta que ainda existe. */
class AutoLoginUseCase @Inject constructor(private val repositorio: AuthRepository, private val relogio: Relogio) {
    suspend operator fun invoke(): ResultadoAutoLogin {
        val sessao = repositorio.sessaoSalva()
        if (sessao == null) {
            repositorio.encerrar()
            return ResultadoAutoLogin.SemSessao
        }
        if (sessao.expirada(relogio.agora())) {
            repositorio.encerrar()
            return ResultadoAutoLogin.Expirada
        }
        if (!repositorio.restaurar(sessao)) {
            repositorio.encerrar()
            return ResultadoAutoLogin.SemSessao
        }
        // quem pediu para ficar conectado ganha mais 30 dias a cada abertura; a sessão comum não é prolongada
        if (sessao.lembrar) repositorio.renovar(sessao)
        return ResultadoAutoLogin.Ativa(sessao)
    }
}

/** Quando o app volta para a frente: se a sessão venceu, encerra. Devolve true se encerrou. */
class VerificarExpiracaoUseCase @Inject constructor(private val repositorio: AuthRepository, private val relogio: Relogio) {
    suspend operator fun invoke(): Boolean {
        val sessao = repositorio.sessaoSalva() ?: return false
        if (!sessao.expirada(relogio.agora())) return false
        repositorio.encerrar()
        return true
    }
}

class LogoutUseCase @Inject constructor(private val repositorio: AuthRepository) {
    suspend operator fun invoke() = repositorio.encerrar()
}
