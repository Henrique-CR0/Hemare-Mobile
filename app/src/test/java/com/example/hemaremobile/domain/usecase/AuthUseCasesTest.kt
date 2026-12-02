package com.example.hemaremobile.domain.usecase

import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.domain.model.SessaoUsuario
import com.example.hemaremobile.fakes.FakeAuthRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthUseCasesTest {
    private val agora = Relogio { 1_000_000L }
    private fun sessao(expiraEm: Long) = SessaoUsuario(6, "doador@hemare.com", null, expiraEm)

    @Test fun `login sem e-mail ou sem senha nem chega ao repositorio`() = runTest {
        val repo = FakeAuthRepository()
        assertTrue(LoginUseCase(repo)("", "doador123") is AppResult.Falha)
        assertTrue(LoginUseCase(repo)("doador@hemare.com", "") is AppResult.Falha)
        assertEquals(0, repo.chamadasDeLogin)
    }

    @Test fun `login preenchido chama o repositorio com o e-mail sem espacos`() = runTest {
        val repo = FakeAuthRepository()
        val r = LoginUseCase(repo)("  doador@hemare.com ", "doador123")
        assertEquals("doador@hemare.com", (r as AppResult.Sucesso).dado.email)
    }

    @Test fun `cadastro exige todos os campos e senha de 8 caracteres`() = runTest {
        val repo = FakeAuthRepository()
        val cadastrar = RegisterUseCase(repo)
        assertTrue(cadastrar("", "a@a.com", "senha1234", null) is AppResult.Falha)
        assertTrue(cadastrar("Ana", "a@a.com", "curta", null) is AppResult.Falha)
        assertEquals(0, repo.chamadasDeCadastro)
        assertTrue(cadastrar("Ana", "a@a.com", "senha1234", "") is AppResult.Sucesso)
        assertEquals(1, repo.chamadasDeCadastro)
    }

    @Test fun `auto-login entra com sessao dentro da validade`() = runTest {
        val repo = FakeAuthRepository(salva = sessao(expiraEm = 1_000_001L))
        val r = AutoLoginUseCase(repo, agora)()
        assertTrue(r is ResultadoAutoLogin.Ativa)
        assertEquals(6, repo.restaurada?.uid)
    }

    @Test fun `o login repassa a escolha de manter conectado`() = runTest {
        val repo = FakeAuthRepository()
        LoginUseCase(repo)("a@a.com", "senha1234", manter = false)
        assertEquals(false, repo.ultimoManter)
        LoginUseCase(repo)("a@a.com", "senha1234")
        assertEquals(true, repo.ultimoManter)
    }

    @Test fun `auto-login renova so a sessao de quem pediu para ficar conectado`() = runTest {
        val lembrada = FakeAuthRepository(salva = sessao(expiraEm = 2_000_000L).copy(lembrar = true))
        AutoLoginUseCase(lembrada, agora)()
        assertEquals(1, lembrada.renovadas)
        val comum = FakeAuthRepository(salva = sessao(expiraEm = 2_000_000L))
        AutoLoginUseCase(comum, agora)()
        assertEquals(0, comum.renovadas)
    }

    @Test fun `auto-login com sessao vencida encerra e avisa`() = runTest {
        val repo = FakeAuthRepository(salva = sessao(expiraEm = 1_000_000L))
        assertEquals(ResultadoAutoLogin.Expirada, AutoLoginUseCase(repo, agora)())
        assertEquals(1, repo.encerramentos)
        assertEquals(null, repo.salva)
    }

    @Test fun `auto-login sem sessao salva fica como visitante`() = runTest {
        val repo = FakeAuthRepository()
        assertEquals(ResultadoAutoLogin.SemSessao, AutoLoginUseCase(repo, agora)())
    }

    @Test fun `auto-login de conta que nao existe mais descarta a sessao`() = runTest {
        val repo = FakeAuthRepository(salva = sessao(expiraEm = 2_000_000L), contaExiste = false)
        assertEquals(ResultadoAutoLogin.SemSessao, AutoLoginUseCase(repo, agora)())
        assertEquals(null, repo.salva)
    }

    @Test fun `verificar expiracao so encerra quando venceu`() = runTest {
        val repo = FakeAuthRepository(salva = sessao(expiraEm = 1_000_001L))
        assertEquals(false, VerificarExpiracaoUseCase(repo, agora)())
        repo.salva = sessao(expiraEm = 999_999L)
        assertEquals(true, VerificarExpiracaoUseCase(repo, agora)())
        assertEquals(1, repo.encerramentos)
    }

    @Test fun `logout encerra a sessao`() = runTest {
        val repo = FakeAuthRepository(salva = sessao(expiraEm = 2_000_000L))
        LogoutUseCase(repo)()
        assertEquals(null, repo.salva)
    }
}
