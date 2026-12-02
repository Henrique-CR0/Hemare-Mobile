package com.example.hemaremobile

import android.Manifest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.example.hemaremobile.data.api.ApiHemare
import com.example.hemaremobile.data.definirServidor
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

private const val SERVIDOR = "http://10.0.2.2:3000"

/** Testes de tela com o app de verdade (Hilt, Room, DataStore): o que a pessoa faria com o dedo. */
@RunWith(AndroidJUnit4::class)
class TelasNoAparelhoTest {
    private val permissao = GrantPermissionRule.grant("android.permission.ACCESS_LOCAL_NETWORK", Manifest.permission.POST_NOTIFICATIONS)
    private val regra = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val regras: RuleChain = RuleChain.outerRule(permissao).around(regra)

    /** Cada teste começa como visitante e sem servidor. */
    @Before
    fun comecarDoZero() {
        esperar("Configuração")
        regra.runOnUiThread {
            regra.activity.store.definirServidor(null)
            regra.activity.store.sair()
        }
        regra.waitForIdle()
        esperar("Entrar")
    }

    // ---------------------------------------------------------------- ajudantes
    private fun existe(m: SemanticsMatcher) = regra.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    private fun esperar(texto: String) {
        regra.waitUntil(20_000) { existe(hasText(texto, substring = true)) }
    }

    /** As telas são listas preguiçosas: rola até o item antes de usar. */
    private fun rolarAte(m: SemanticsMatcher) {
        regra.waitUntil(20_000) {
            existe(m) || runCatching { regra.onNode(hasScrollToNodeAction()).performScrollToNode(m) }.isSuccess
        }
    }

    private fun tocar(texto: String) {
        val botao = hasText(texto) and hasClickAction()
        rolarAte(botao)
        regra.onAllNodes(botao)[0].performClick()
        regra.waitForIdle()
    }

    private fun escrever(rotulo: String, valor: String) {
        val campo = hasText(rotulo) and hasSetTextAction()
        rolarAte(campo)
        regra.onNode(campo).performTextInput(valor)
    }

    private fun ver(texto: String) {
        rolarAte(hasText(texto, substring = true))
    }

    /** O botão da aba Entrar e a própria aba têm o mesmo texto: o botão vem primeiro na tela. */
    private fun abrirFormularioDeLogin() {
        regra.onAllNodes(hasText("Entrar") and hasClickAction()).let { nos ->
            val total = nos.fetchSemanticsNodes().size
            nos[total - 1].performClick() // aba
        }
        esperar("Entre no Hemare")
        regra.onAllNodes(hasText("Entrar") and hasClickAction())[0].performClick()
        esperar("Entrar no Hemare")
    }

    private fun entrarComoDoador() {
        abrirFormularioDeLogin()
        escrever("Email", "doador@hemare.com")
        escrever("Senha", "doador123")
        regra.onNodeWithTag("botao-entrar").performClick()
        esperar("Minha área")
    }

    private fun voltar() {
        regra.onNode(hasContentDescription("Voltar")).performClick()
        regra.waitForIdle()
    }

    // ---------------------------------------------------------------- testes
    @Test
    fun botaoEntrarSoHabilitaComOsCamposPreenchidosEMostraSenhaErrada() {
        abrirFormularioDeLogin()
        regra.onNodeWithTag("botao-entrar").assertIsNotEnabled()
        escrever("Email", "doador@hemare.com")
        regra.onNodeWithTag("botao-entrar").assertIsNotEnabled()
        escrever("Senha", "errada123")
        regra.onNodeWithTag("botao-entrar").assertIsEnabled()
        regra.onNodeWithTag("botao-entrar").performClick()
        esperar("E-mail ou senha incorretos")
    }

    @Test
    fun manterConectadoVemMarcadoEAEscolhaFicaSalva() {
        abrirFormularioDeLogin()
        regra.onNodeWithTag("logo-hemare").assertExists()
        val caixa = hasText("Manter conectado neste aparelho") and isToggleable()
        rolarAte(caixa)
        regra.onNode(caixa).assertIsOn()
        regra.onNode(caixa).performClick()
        regra.onNode(caixa).assertIsOff()
        escrever("Email", "doador@hemare.com")
        escrever("Senha", "doador123")
        regra.onNodeWithTag("botao-entrar").performClick()
        esperar("Minha área")
        tocar("Configuração")
        tocar("Sair")
        esperar("Entrar")
        abrirFormularioDeLogin()
        rolarAte(caixa)
        regra.onNode(caixa).assertIsOff() // lembrou a escolha de antes
        regra.onNode(caixa).performClick() // devolve ao padrão para os outros testes
    }

    @Test
    fun criaMutiraoMarcaQuemDoouEVoltaParaALista() {
        val nome = "Turma ${System.currentTimeMillis() % 100000}"
        entrarComoDoador()
        tocar("Minha área")
        tocar("Meus mutirões")
        escrever("Nome do mutirão", nome)
        tocar("Criar mutirão")
        ver("🩸 $nome")
        tocar("Ver convidados")
        escrever("Nome do convidado", "Ana")
        tocar("Adicionar")
        ver("Já doou")
        regra.onNode(hasText("Já doou") and hasClickAction()).performClick() // a linha inteira marca
        ver("convidados já doaram")
        regra.waitUntil(10_000) {
            runCatching { regra.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("1 de 1", substring = true)) }.isSuccess
        }
        voltar()
        esperar("Meus mutirões")
        ver("Ver convidados")
    }

    @Test
    fun sairPelaConfiguracaoVoltaParaVisitante() {
        entrarComoDoador()
        tocar("Configuração")
        tocar("Sair")
        esperar("Entrar")
        regra.waitUntil(10_000) { !existe(hasText("Minha área")) }
    }

    @Test
    fun cadastroLevaAoLogin() {
        regra.onAllNodes(hasText("Entrar") and hasClickAction())[0].performClick()
        esperar("Entre no Hemare")
        tocar("Criar conta de doador")
        escrever("Nome completo", "Pessoa Teste")
        escrever("Email", "pessoa${System.currentTimeMillis()}@exemplo.com")
        escrever("Senha (mín. 8 caracteres)", "Senha#Forte1")
        tocar("Cadastrar")
        esperar("Entrar no Hemare")
    }

    @Test
    fun telaSobreMostraOsAutores() {
        tocar("Lista")
        tocar("Sobre")
        ver("Henrique Carneiro Ribeiro")
        ver("Lucas Pereira Vietiez")
        voltar()
        esperar("Placar das cidades") // de volta ao menu (a lista continua rolada até o fim)
    }

    /** Só roda com o servidor de demonstração ligado no computador (node tools/servidor-demo/servidor.js). */
    @Test
    fun mutiroesSaoEnviadosAoServidorDeDemonstracao() {
        assumeTrue("servidor de demonstração desligado", runBlocking { ApiHemare(SERVIDOR).saude() })
        val nome = "Api ${System.currentTimeMillis() % 100000}"
        regra.runOnUiThread { regra.activity.store.definirServidor(SERVIDOR) }
        entrarComoDoador() // é no login que o token da API é obtido
        tocar("Minha área")
        tocar("Meus mutirões")
        ver("sincronizado com")
        escrever("Nome do mutirão", nome)
        tocar("Criar mutirão")
        ver("🩸 $nome")
        regra.waitUntil(20_000) { !existe(hasText("Aguardando envio", substring = true)) }
        val noServidor = runBlocking {
            val api = ApiHemare(SERVIDOR)
            val token = api.login("doador@hemare.com", "doador123").token
            ApiHemare(SERVIDOR, token).chamar { mutiroes() }.any { it.nome == nome }
        }
        check(noServidor) { "o mutirão não chegou ao servidor" }
    }
}
