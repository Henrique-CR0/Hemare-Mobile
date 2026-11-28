package com.example.hemaremobile

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.hemaremobile.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Desenha cada @Preview no aparelho: se uma tela quebrar ao ser montada, o teste falha. */
@RunWith(AndroidJUnit4::class)
class PreviasNoAparelhoTest {
    @get:Rule
    val regra = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun todasAsPreviasDesenhamSemErro() {
        val previas: List<Pair<String, @Composable () -> Unit>> = listOf(
            "Inicio" to { PreviaInicio() }, "Lista" to { PreviaLista() }, "Orientacoes" to { PreviaOrientacoes() },
            "Mitos" to { PreviaMitos() }, "Direitos" to { PreviaDireitos() }, "Estoque" to { PreviaEstoque() },
            "Clima" to { PreviaClima() }, "Placar" to { PreviaPlacar() }, "Locais" to { PreviaLocais() },
            "Noticias" to { PreviaNoticias() }, "Triagem" to { PreviaTriagem() },
            "ContaVisitante" to { PreviaContaVisitante() }, "Portao" to { PreviaPortao() }, "Login" to { PreviaLogin() },
            "Cadastro" to { PreviaCadastro() }, "CadastroHospital" to { PreviaCadastroHospital() },
            "RecuperarSenha" to { PreviaRecuperarSenha() }, "AreaDoador" to { PreviaAreaDoador() },
            "Agendar" to { PreviaAgendar() }, "MinhasDoacoes" to { PreviaMinhasDoacoes() },
            "MeuPerfil" to { PreviaMeuPerfil() }, "CompletarPerfil" to { PreviaCompletarPerfil() },
            "Apadrinhar" to { PreviaApadrinhar() }, "PainelHospital" to { PreviaPainelHospital() },
            "PerfilHospital" to { PreviaPerfilHospital() }, "Radar" to { PreviaRadar() },
            "Admin" to { PreviaAdmin() }, "AdminStatus" to { PreviaAdminStatus() }
        )
        val atual = mutableStateOf(0)
        regra.setContent { key(atual.value) { previas[atual.value].second() } }
        previas.indices.forEach { i ->
            android.util.Log.i("PreviasHemare", "desenhando ${previas[i].first}")
            atual.value = i
            regra.waitForIdle()
        }
    }
}
