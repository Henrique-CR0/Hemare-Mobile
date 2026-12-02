package com.example.hemaremobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.presentation.auth.AuthUiState
import com.example.hemaremobile.ui.telas.*
import com.example.hemaremobile.ui.theme.HemareMobileTheme

// @Preview das telas: aparecem no painel "Split/Design" do Android Studio, sem ligar o emulador.
// Usam a loja em memória com os dados de exemplo. O teste PreviasNoAparelhoTest desenha cada uma.

private const val HEMOCENTRO = "hospital@hemare.com"

/** Loja de exemplo, já logada quando a tela exige conta. */
@Composable
private fun loja(email: String? = null, senha: String = ""): HemareStore = remember {
    HemareStore().also { if (email != null) it.entrar(email, senha) }
}

@Composable
private fun lojaDoador() = loja("doador@hemare.com", "doador123")

@Composable
private fun lojaHospital() = loja(HEMOCENTRO, "hospital123")

@Composable
private fun lojaAdmin() = loja("admin@hemare.com", "admin1234")

@Composable
private fun Tema(conteudo: @Composable () -> Unit) = HemareMobileTheme { conteudo() }

// ---------- públicas ----------
@Preview @Composable internal fun PreviaInicio() = Tema { InicioScreen(loja().atual()) {} }
@Preview @Composable internal fun PreviaLista() = Tema { ListaScreen(loja().atual()) {} }
@Preview @Composable internal fun PreviaOrientacoes() = Tema { OrientacoesScreen() }
@Preview @Composable internal fun PreviaMitos() = Tema { MitosScreen() }
@Preview @Composable internal fun PreviaDireitos() = Tema { DireitosScreen() }
@Preview @Composable internal fun PreviaEstoque() = Tema { EstoqueScreen(loja().atual()) {} }
@Preview @Composable internal fun PreviaClima() = Tema { ClimaScreen(loja().atual()) {} }
@Preview @Composable internal fun PreviaPlacar() = Tema { PlacarScreen(loja().atual()) {} }
@Preview @Composable internal fun PreviaLocais() = Tema { LocaisScreen(loja().atual()) }
@Preview @Composable internal fun PreviaNoticias() = Tema { NoticiasScreen(loja()) }
@Preview @Composable internal fun PreviaTriagem() = Tema { TriagemScreen() }

// ---------- entrada ----------
@Preview @Composable internal fun PreviaContaVisitante() = Tema { ContaVisitanteScreen({}, {}, {}) }
@Preview @Composable internal fun PreviaPortao() = Tema { PortaoDeAcesso(Portoes.GENERICO, {}, {}, {}, {}) }
@Preview @Composable internal fun PreviaLogin() = Tema { LoginConteudo(AuthUiState(verificando = false), { _, _, _ -> }) }
@Preview @Composable internal fun PreviaCadastro() = Tema { CadastroScreen({ _, _, _, _, _ -> }, null, {}, {}) }
@Preview @Composable internal fun PreviaCadastroHospital() = Tema { CadastroHospitalScreen(loja(), {}, {}) }
@Preview @Composable internal fun PreviaRecuperarSenha() = Tema { RecuperarSenhaScreen(loja()) {} }

// ---------- doador ----------
@Preview @Composable internal fun PreviaAreaDoador() = Tema { AreaDoadorScreen(lojaDoador()) {} }
@Preview @Composable internal fun PreviaAgendar() = Tema { AgendarScreen(lojaDoador()) {} }
@Preview @Composable internal fun PreviaMinhasDoacoes() = Tema { MinhasDoacoesScreen(lojaDoador()) {} }
@Preview @Composable internal fun PreviaMeuPerfil() = Tema { MeuPerfilScreen(lojaDoador()) {} }
@Preview @Composable internal fun PreviaCompletarPerfil() = Tema { CompletarPerfilScreen(lojaDoador()) {} }
@Preview @Composable internal fun PreviaApadrinhar() = Tema { ApadrinharScreen(lojaDoador()) {} }

// ---------- hospital e administrador ----------
@Preview @Composable internal fun PreviaPainelHospital() = Tema { PainelHospitalScreen(lojaHospital()) {} }
@Preview @Composable internal fun PreviaPerfilHospital() = Tema { PerfilHospitalScreen(lojaHospital()) {} }
@Preview @Composable internal fun PreviaRadar() = Tema { RadarScreen(lojaHospital()) }
@Preview @Composable internal fun PreviaAdmin() = Tema { AdminScreen(lojaAdmin()) {} }
@Preview @Composable internal fun PreviaAdminStatus() = Tema { AdminStatusScreen(lojaAdmin()) {} }
