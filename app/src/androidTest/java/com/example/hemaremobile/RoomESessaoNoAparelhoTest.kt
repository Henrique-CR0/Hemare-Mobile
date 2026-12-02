package com.example.hemaremobile

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.data.local.room.BancoMutiroes
import com.example.hemaremobile.data.repository.RoomMutiraoRepository
import com.example.hemaremobile.data.session.CriptografiaKeystore
import com.example.hemaremobile.data.session.SecureSessionDataStore
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.model.SessaoUsuario
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Room e DataStore cifrado funcionando no Android de verdade. */
@RunWith(AndroidJUnit4::class)
class RoomESessaoNoAparelhoTest {
    private val contexto: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val banco = Room.inMemoryDatabaseBuilder(contexto, BancoMutiroes::class.java).build()
    private val repo = RoomMutiraoRepository(banco.mutiraoDao())
    private val escopo = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val arquivo = "sessao_teste_${System.nanoTime()}"
    private val dados = PreferenceDataStoreFactory.create(scope = escopo) { contexto.preferencesDataStoreFile(arquivo) }

    @After fun limpar() {
        banco.close()
        escopo.cancel()
        contexto.preferencesDataStoreFile(arquivo).delete()
    }

    private suspend fun mutiroes(dono: String = "6") = (repo.observarMutiroes(dono).first() as AppResult.Sucesso).dado
    private suspend fun convidados(id: String) = (repo.observarConvidados("6", id).first() as AppResult.Sucesso).dado

    @Test fun roomFazOCrudEFiltraPorDono() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        repo.criarMutirao(Mutirao(dono = "7", nome = "De outra pessoa"))
        val m = mutiroes().single()
        assertEquals("Turma", m.nome)

        assertTrue(repo.atualizarMutirao(m.copy(nome = "Turma de ADS")) is AppResult.Sucesso)
        assertEquals("Turma de ADS", mutiroes().single().nome)

        assertTrue(repo.excluirMutirao(m) is AppResult.Sucesso)
        assertTrue(mutiroes().isEmpty())
        assertEquals(1, mutiroes("7").size)
    }

    @Test fun excluirMutiraoApagaOsConvidadosEmCascata() = runBlocking {
        repo.criarMutirao(Mutirao(dono = "6", nome = "Turma"))
        val m = mutiroes().single()
        repo.criarConvidado(Convidado(dono = "6", mutiraoId = m.id, nome = "Ana"))
        val ana = convidados(m.id).single()
        repo.atualizarConvidado(ana.copy(doou = true))
        assertTrue(convidados(m.id).single().doou)

        repo.excluirMutirao(m)
        assertTrue(convidados(m.id).isEmpty())
    }

    @Test fun convidadoSemMutiraoNaoEntraNoBanco() = runBlocking {
        val r = repo.criarConvidado(Convidado(dono = "6", mutiraoId = "nao-existe", nome = "Ana"))
        assertTrue(r is AppResult.Falha)
    }

    @Test fun sessaoVoltaIgualEOArquivoNaoTemOTextoPuro() = runBlocking {
        val sessoes = SecureSessionDataStore(dados, CriptografiaKeystore("chave_de_teste"))
        val sessao = SessaoUsuario(6, "doador@hemare.com", "jwt-secreto-123", 123_456L)
        sessoes.salvar(sessao)
        assertEquals(sessao, sessoes.ler())

        val bytes = String(contexto.preferencesDataStoreFile(arquivo).readBytes(), Charsets.ISO_8859_1)
        assertFalse(bytes.contains("doador@hemare.com"))
        assertFalse(bytes.contains("jwt-secreto-123"))

        sessoes.limpar()
        assertNull(sessoes.ler())
    }

    @Test fun sessaoLembradaEAEscolhaSobrevivemAoDataStore() = runBlocking {
        val sessoes = SecureSessionDataStore(dados, CriptografiaKeystore("chave_de_teste"))
        assertEquals(true, sessoes.escolhaManter()) // sem escolha anterior, vem marcado
        sessoes.salvarEscolhaManter(false)
        sessoes.salvar(SessaoUsuario(6, "doador@hemare.com", null, 99L, lembrar = true))
        assertEquals(true, sessoes.ler()?.lembrar)
        sessoes.limpar() // sair apaga a sessão, mas não a escolha
        assertNull(sessoes.ler())
        assertEquals(false, sessoes.escolhaManter())
    }
}
