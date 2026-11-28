package com.example.hemaremobile.data

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** As três buscas (locais, estoque e notícias) rodam em paralelo; a falha de uma não derruba as outras. */
class SincronizarServidorTest {
    private val servidor = MockWebServer()

    @After fun desligar() = servidor.shutdown()

    private fun json(corpo: String, codigo: Int = 200) =
        MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(corpo)

    private fun lojaApontandoPara(rotas: (String) -> MockResponse): HemareStore {
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = rotas(request.path.orEmpty().substringBefore("?"))
        }
        servidor.start()
        return HemareStore().apply { definirServidor(servidor.url("/").toString()) }
    }

    @Test fun `baixa locais, estoque e noticias e aplica no app`() = runBlocking {
        val loja = lojaApontandoPara {
            when (it) {
                "/saude" -> json("{}")
                "/locais" -> json("""[{"id":1,"nome":"Hemocentro do Teste","cidade":"Recife","estado":"PE"}]""")
                "/hospital/estoque-publico" -> json("""[{"tipo_sanguineo":"O-","hospital":"HC","cidade":"Recife","nivel":"critico"}]""")
                else -> json("""{"itens":[{"titulo":"Doe","url":"https://x.org","publicadaEm":"2026-11-01T10:00:00Z","categoria":"doacao"}]}""")
            }
        }
        val r = loja.sincronizarComServidor()
        assertTrue(r.msg, r.ok)
        assertEquals(listOf("Hemocentro do Teste"), loja.atual().locais.map { it.nome })
        assertEquals(1, loja.atual().estoqueExterno.size)
        assertEquals(listOf("Doe"), loja.atual().noticias.map { it.titulo })
    }

    @Test fun `uma rota com erro nao impede as outras`() = runBlocking {
        val loja = lojaApontandoPara {
            when (it) {
                "/saude" -> json("{}")
                "/locais" -> json("""[{"id":1,"nome":"Hemocentro do Teste"}]""")
                "/hospital/estoque-publico" -> json("""{"erro":"quebrou"}""", 500)
                else -> json("""{"itens":[]}""")
            }
        }
        val r = loja.sincronizarComServidor()
        assertTrue(r.msg, r.ok)
        assertTrue(r.msg, r.msg.contains("Falhou: estoque (quebrou)"))
        assertEquals(1, loja.atual().locais.size)
    }
}
