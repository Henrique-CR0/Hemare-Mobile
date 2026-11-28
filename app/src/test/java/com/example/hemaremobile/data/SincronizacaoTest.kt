package com.example.hemaremobile.data

import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.data.api.FabricaApi
import com.example.hemaremobile.data.api.Rede
import com.example.hemaremobile.data.local.room.Pendencia
import com.example.hemaremobile.data.remote.MutiraoRemoteDataSource
import com.example.hemaremobile.data.repository.OfflineFirstMutiraoRepository
import com.example.hemaremobile.data.repository.RoomMutiraoRepository
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.fakes.FakeMutiraoDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** "Primeiro o aparelho": grava no banco local (aqui, um DAO em memória) e sincroniza com um servidor de mentira. */
class SincronizacaoTest {
    private val servidor = MockWebServer()
    private val dao = FakeMutiraoDao()
    private var endereco: String? = null
    private var token: String? = "token-123"
    private val repo = OfflineFirstMutiraoRepository(
        RoomMutiraoRepository(dao), dao, MutiraoRemoteDataSource(FabricaApi(Rede.base)), { endereco }, { token }
    )

    @Before fun ligar() {
        servidor.start()
        endereco = servidor.url("/").toString().trimEnd('/')
    }

    @After fun desligar() = servidor.shutdown()

    private fun responder(corpo: String = "{}", codigo: Int = 200) =
        servidor.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(corpo))

    private fun pedidos(n: Int): List<RecordedRequest> = List(n) { servidor.takeRequest() }

    private suspend fun lista() = (repo.observarMutiroes("6").first() as AppResult.Sucesso).dado

    @Test fun `sem servidor grava no aparelho e nao chama a rede`() = runBlocking {
        endereco = null
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        assertTrue(repo.sincronizar("6") is AppResult.Sucesso)
        assertEquals("Turma", lista().single().nome)
        assertEquals(0, servidor.requestCount)
    }

    @Test fun `com o servidor fora do ar os dados continuam disponiveis e pendentes`() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        servidor.shutdown()
        val r = repo.sincronizar("6")
        assertTrue((r as AppResult.Falha).erro is AppError.Rede)
        assertTrue(lista().single().pendente)
    }

    @Test fun `envia o que foi criado com POST e o token, depois traz a lista`() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        val id = lista().single().id
        responder()
        responder("""[{"id":"$id","nome":"Turma","criadoEm":5},{"id":"s","nome":"Do servidor","criadoEm":9}]""")

        assertTrue(repo.sincronizar("6") is AppResult.Sucesso)

        val enviados = pedidos(2)
        assertEquals(listOf("POST /mutiroes", "GET /mutiroes"), enviados.map { "${it.method} ${it.path}" })
        assertTrue(enviados.all { it.getHeader("Authorization") == "Bearer token-123" })
        assertEquals(listOf("Do servidor", "Turma"), lista().map { it.nome })
        assertTrue(lista().none { it.pendente })
    }

    @Test fun `editar e excluir viram PUT e DELETE, e o convidado vai antes de apagar o mutirao`() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        val m = lista().single()
        repo.criarConvidado(Convidado(dono = "6", mutiraoId = m.id, nome = "Ana"))
        responder(); responder(); responder("""[{"id":"${m.id}","nome":"Turma"}]""")
        repo.sincronizar("6")
        pedidos(3)

        repo.atualizarMutirao(lista().single().copy(nome = "Turma nova"))
        assertEquals(Pendencia.ATUALIZAR, dao.mutirao(m.id)?.pendencia)
        responder(); responder("""[{"id":"${m.id}","nome":"Turma nova"}]""")
        repo.sincronizar("6")
        assertEquals("PUT /mutiroes/${m.id}", pedidos(2).first().let { "${it.method} ${it.path}" })

        repo.excluirMutirao(lista().single())
        assertTrue("some da tela na hora", lista().isEmpty())
        responder(); responder("[]")
        repo.sincronizar("6")
        assertEquals("DELETE /mutiroes/${m.id}", pedidos(2).first().let { "${it.method} ${it.path}" })
        assertEquals(null, dao.mutirao(m.id))
    }

    @Test fun `o que ainda nao foi enviado nao e apagado pela lista do servidor`() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        responder("""{"erro":"ocupado"}""", 500)
        assertTrue(repo.sincronizar("6") is AppResult.Falha)
        assertEquals("Turma", lista().single().nome)

        // criado e apagado sem nunca ter ido ao servidor: nada a enviar
        repo.excluirMutirao(lista().single())
        responder("[]")
        repo.sincronizar("6")
        servidor.takeRequest()
        assertEquals("GET /mutiroes", servidor.takeRequest().let { "${it.method} ${it.path}" })
    }

    @Test fun `token ausente ou recusado pede para entrar de novo sem perder dados`() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        token = null
        assertTrue((repo.sincronizar("6") as AppResult.Falha).erro is AppError.NaoAutorizado)
        assertEquals(0, servidor.requestCount)

        token = "velho"
        responder("""{"erro":"Token inválido"}""", 401)
        val r = repo.sincronizar("6") as AppResult.Falha
        assertEquals("Token inválido", r.erro.mensagem)
        assertEquals(1, lista().size)
    }
}
