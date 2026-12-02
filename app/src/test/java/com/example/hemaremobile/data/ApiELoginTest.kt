package com.example.hemaremobile.data

import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.data.api.ApiHemare
import com.example.hemaremobile.data.api.ErroApi
import com.example.hemaremobile.data.api.FabricaApi
import com.example.hemaremobile.data.api.Rede
import com.example.hemaremobile.data.repository.AuthRepositoryImpl
import com.example.hemaremobile.domain.model.SessaoUsuario
import com.example.hemaremobile.domain.usecase.AutoLoginUseCase
import com.example.hemaremobile.domain.usecase.Relogio
import com.example.hemaremobile.domain.usecase.ResultadoAutoLogin
import com.example.hemaremobile.fakes.FakeAutenticacaoRemota
import com.example.hemaremobile.fakes.FakeSessaoLocal
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Retrofit, OkHttp e o login de ponta a ponta contra um servidor HTTP de mentira (MockWebServer). */
class ApiELoginTest {
    private val servidor = MockWebServer()

    @Before fun ligar() = servidor.start()

    @After fun desligar() = servidor.shutdown()

    private val base get() = servidor.url("/").toString().trimEnd('/')

    private fun responder(corpo: String, codigo: Int = 200) =
        servidor.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(corpo))

    @Test fun `converte locais, estoque e noticias do formato da API`() = runBlocking {
        responder("""[{"id":1,"nome":"Hemocentro","cidade":"Recife","estado":"PE","endereco":null,"telefone":"","latitude":null,"longitude":null}]""")
        responder("""[{"tipo_sanguineo":"O-","hospital":"HC","cidade":"Recife","estado":"PE","nivel":"critico"}]""")
        responder("""{"itens":[{"titulo":"Doe sangue","url":"https://x.org","publicadaEm":"2026-11-01T10:00:00Z","categoria":"doacao","imagem":null}],"temMais":false}""")
        val api = ApiHemare(base)

        val local = api.locais().single()
        assertEquals("Hemocentro", local.nome)
        assertNull(local.endereco)
        assertNull(local.telefone)
        assertEquals("O-", api.estoquePublico().single().tipo)
        assertEquals("Doe sangue", api.noticias().single().titulo)

        assertEquals("/locais", servidor.takeRequest().path)
        assertEquals("/hospital/estoque-publico", servidor.takeRequest().path)
        assertEquals("/noticias/feed?pagina=1", servidor.takeRequest().path)
    }

    @Test fun `erro do servidor vira a frase que a pessoa le`() = runBlocking {
        responder("""{"erro":"E-mail ou senha incorretos."}""", 401)
        val erro = runCatching { ApiHemare(base).login("a@a.com", "x") }.exceptionOrNull()
        assertEquals("E-mail ou senha incorretos.", (erro as ErroApi).message)
        assertEquals("Sessão expirada. Entre de novo.", ApiHemare.mensagemDeErro(401, "<html>nada</html>"))
        assertTrue(ApiHemare.mensagemDeErro(500, "").contains("500"))
    }

    @Test fun `login guarda a sessao com validade de 1 hora e o token da API`() = runBlocking {
        val store = HemareStore()
        store.definirServidor(base)
        val sessao = FakeSessaoLocal()
        val nuvem = FakeAutenticacaoRemota()
        val repo = AuthRepositoryImpl(store, sessao, nuvem, Relogio { 1_000L }, FabricaApi(Rede.base))
        responder("""{"token":"jwt-abc","usuario":{"email":"doador@hemare.com","tipo":"doador"}}""")

        val r = repo.autenticar("doador@hemare.com", "doador123", manter = false)

        assertTrue(r is AppResult.Sucesso)
        assertEquals("jwt-abc", sessao.sessao?.token)
        assertEquals(1_000L + SessaoUsuario.VALIDADE_MS, sessao.sessao?.expiraEm)
        assertEquals(1, nuvem.entradas)
        assertEquals("/auth/login", servidor.takeRequest().path)
    }

    @Test fun `servidor recusando o login nao impede entrar no app, e sair limpa tudo`() = runBlocking {
        val store = HemareStore()
        store.definirServidor(base)
        val sessao = FakeSessaoLocal()
        val repo = AuthRepositoryImpl(store, sessao, FakeAutenticacaoRemota(), Relogio { 0L }, FabricaApi(Rede.base))
        responder("""{"erro":"não conheço"}""", 401)

        assertTrue(repo.autenticar("doador@hemare.com", "doador123") is AppResult.Sucesso)
        assertNull(sessao.sessao?.token)

        repo.encerrar()
        assertNull(sessao.sessao)
        assertNull(store.atual().sessaoUsuarioId)
    }

    @Test fun `manter conectado vale 30 dias, renova a cada abertura e a escolha fica salva`() = runBlocking {
        var hora = 1_000L
        val sessao = FakeSessaoLocal()
        val repo = AuthRepositoryImpl(HemareStore(), sessao, FakeAutenticacaoRemota(), Relogio { hora }, FabricaApi(Rede.base))
        val autoLogin = AutoLoginUseCase(repo, Relogio { hora })

        repo.autenticar("doador@hemare.com", "doador123", manter = true)
        assertEquals(1_000L + SessaoUsuario.VALIDADE_LEMBRADA_MS, sessao.sessao?.expiraEm)
        assertEquals(true, sessao.sessao?.lembrar)

        // 2 horas depois (e 20 dias depois) o app ainda entra direto, e a validade anda para frente
        hora = 1_000L + 2 * 60 * 60 * 1000L
        assertTrue(autoLogin() is ResultadoAutoLogin.Ativa)
        hora += 20L * 24 * 60 * 60 * 1000L
        assertTrue(autoLogin() is ResultadoAutoLogin.Ativa)
        assertEquals(hora + SessaoUsuario.VALIDADE_LEMBRADA_MS, sessao.sessao?.expiraEm)
        // só depois de 30 dias sem abrir é que pede o login
        hora += SessaoUsuario.VALIDADE_LEMBRADA_MS + 1
        assertEquals(ResultadoAutoLogin.Expirada, autoLogin())

        repo.autenticar("doador@hemare.com", "doador123", manter = true)
        repo.encerrar()
        assertEquals(true, repo.escolhaManterConectado()) // sair não apaga a escolha
    }

    @Test fun `sem manter conectado a sessao continua valendo 1 hora`() = runBlocking {
        var hora = 0L
        val sessao = FakeSessaoLocal()
        val repo = AuthRepositoryImpl(HemareStore(), sessao, FakeAutenticacaoRemota(), Relogio { hora }, FabricaApi(Rede.base))
        val autoLogin = AutoLoginUseCase(repo, Relogio { hora })

        repo.autenticar("doador@hemare.com", "doador123", manter = false)
        assertEquals(SessaoUsuario.VALIDADE_MS, sessao.sessao?.expiraEm)
        assertEquals(false, repo.escolhaManterConectado())
        hora = SessaoUsuario.VALIDADE_MS - 1
        assertTrue(autoLogin() is ResultadoAutoLogin.Ativa)
        assertEquals(SessaoUsuario.VALIDADE_MS, sessao.sessao?.expiraEm) // não renova
        hora = SessaoUsuario.VALIDADE_MS
        assertEquals(ResultadoAutoLogin.Expirada, autoLogin())
    }

    @Test fun `senha errada nao cria sessao e a sincronizacao acompanha o app`() = runBlocking {
        val store = HemareStore()
        val sessao = FakeSessaoLocal()
        val repo = AuthRepositoryImpl(store, sessao, FakeAutenticacaoRemota(), Relogio { 0L }, FabricaApi(Rede.base))

        assertTrue(repo.autenticar("doador@hemare.com", "errada123") is AppResult.Falha)
        assertNull(sessao.sessao)

        store.entrar("hospital@hemare.com", "hospital123") // entrada por outro caminho (cadastro de hospital)
        repo.sincronizarSessao()
        assertEquals(store.atual().sessaoUsuarioId, sessao.sessao?.uid)

        store.sair()
        repo.sincronizarSessao()
        assertNull(sessao.sessao)
    }
}
