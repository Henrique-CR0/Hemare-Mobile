package com.example.hemaremobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hemaremobile.data.Estado
import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.data.definirServidor
import com.example.hemaremobile.data.sincronizarComServidor
import com.example.hemaremobile.domain.Datas
import com.example.hemaremobile.services.Notificacoes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import com.example.hemaremobile.data.TipoConta
import com.example.hemaremobile.ui.componentes.*
import com.example.hemaremobile.ui.theme.HemareVermelhoAcao

private const val PERMISSAO_REDE_LOCAL = "android.permission.ACCESS_LOCAL_NETWORK"

@Composable
fun ConfiguracaoScreen(
    viewModel: ConfiguracaoViewModel,
    store: HemareStore,
    estado: Estado,
    onSair: () -> Unit,
    onEntrar: () -> Unit,
    onInicio: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val usuario = estado.usuario
    val escopo = rememberCoroutineScope()
    var endereco by remember { mutableStateOf(estado.servidor ?: "") }
    var sincronizando by remember { mutableStateOf(false) }
    var avisoServidor by remember { mutableStateOf("") }
    val contexto = LocalContext.current
    var avisoNotificacao by remember { mutableStateOf("") }
    val pedirNotificacoes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedida ->
        if (!concedida) avisoNotificacao = "❌ Sem a permissão do sistema, nenhum aviso aparece."
    }

    fun sincronizar() {
        escopo.launch { sincronizando = true; avisoServidor = store.sincronizarComServidor().texto; sincronizando = false }
    }

    // No Android 17+, falar com um servidor da rede local (IP do computador) pede esta permissão. Se a pessoa negar,
    // ainda tentamos: um servidor público com https não precisa dela.
    val pedirRedeLocal = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sincronizar() }
    val precisaPerguntarRedeLocal = Build.VERSION.SDK_INT >= 37 &&
        ContextCompat.checkSelfPermission(contexto, PERMISSAO_REDE_LOCAL) != PackageManager.PERMISSION_GRANTED

    TelaLista("Configuração") {
        bloco {
            Rotulo("CONTA")
            Cartao {
                if (usuario == null) {
                    Titulo("Você não está logado")
                    Dica("Entre para agendar, ver seu histórico e cuidar do seu perfil.")
                    Espaco(8)
                    Botao("Entrar ou criar conta", onEntrar)
                } else {
                    Text(usuario.nome, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Dica(usuario.email)
                    Dica(
                        when (usuario.tipo) {
                            TipoConta.DOADOR -> "Conta de doador"
                            TipoConta.HOSPITAL -> "Conta de hospital"
                            TipoConta.ADMIN -> "Conta de administrador"
                        }
                    )
                    Espaco(8)
                    BotaoVazado("Sair", onSair)
                }
            }
            Espaco(16)

            Rotulo("SERVIDOR DO HEMARE")
            Cartao {
                Dica("Opcional. Com o endereço do backend do Hemare, o app baixa os locais, o termômetro de estoque e as notícias do servidor. Sem ele, usa os dados do aparelho.")
                Espaco(8)
                Campo(endereco, { endereco = it }, "Endereço do servidor", placeholder = "http://192.168.0.10:3000")
                Espaco(8)
                Botao(if (sincronizando) "Sincronizando..." else "🔄 Salvar e sincronizar", {
                    if (!sincronizando) {
                        store.definirServidor(endereco)
                        if (endereco.isBlank()) avisoServidor = "✅ Servidor removido. O app usa os dados do aparelho."
                        else if (precisaPerguntarRedeLocal) pedirRedeLocal.launch(PERMISSAO_REDE_LOCAL)
                        else sincronizar()
                    }
                }, habilitado = !sincronizando)
                Mensagem(avisoServidor)
                estado.sincronizadoEm?.let { Dica("Última sincronização: ${Datas.haQuanto(it)}.") }
            }
            Espaco(16)

            Rotulo("PREFERÊNCIAS")
            ItemSwitch(Icons.Filled.DarkMode, "Tema escuro", state.temaEscuro, viewModel::alternarTemaEscuro)
            Espaco(8)
            ItemSwitch(Icons.Filled.Notifications, "Notificações", estado.notificacoes) { ligar ->
                store.definirNotificacoes(ligar)
                avisoNotificacao = ""
                if (ligar && !Notificacoes.permitido(contexto)) pedirNotificacoes.launch(Notificacoes.PERMISSAO)
            }
            if (estado.notificacoes) {
                Dica("Avisa quando você puder doar de novo (se ligar o lembrete na sua área) e antes da doação agendada, mesmo com o app fechado.")
                BotaoVazado("🔔 Enviar notificação de teste", {
                    avisoNotificacao = if (Notificacoes.mostrar(contexto, 99, "Hemare 🩸", "Teste: é assim que os lembretes de doação aparecem."))
                        "✅ Notificação enviada." else "❌ Permita as notificações para o Hemare nas configurações do aparelho."
                })
                Mensagem(avisoNotificacao)
            }
            Espaco(8)
            ItemSwitch(Icons.Filled.Contrast, "Alto contraste", state.altoContraste, viewModel::alternarAltoContraste)
            Espaco(8)
            ItemSwitch(Icons.Filled.Accessibility, "Libras", state.librasAtivo, viewModel::alternarLibras)
            Espaco(16)

            Rotulo("TAMANHO DO TEXTO")
            Cartao {
                Text("${Math.round(state.escalaFonte * 100)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Espaco(6)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("A−", false, state.escalaFonte > 0.91f) { viewModel.mudarFonte(-1) }
                    Chip("Normal", state.escalaFonte == 1f) { viewModel.restaurarFonte() }
                    Chip("A+", false, state.escalaFonte < 1.29f) { viewModel.mudarFonte(1) }
                }
            }
            Espaco(16)

            Rotulo("SOBRE O APP")
            Cartao {
                LinhaValor("Versão", "2.0.0")
                Espaco(8)
                Text("Desenvolvido por", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Espaco(6)
                Desenvolvedor("Henrique Carneiro Ribeiro", stringResource(R.string.autor_henrique_email))
                Espaco(6)
                Desenvolvedor("Lucas Pereira Vietiez", stringResource(R.string.autor_lucas_email))
            }
            Espaco(12)
            BotaoVazado("Voltar ao início", onInicio)
        }
    }
}

@Composable
private fun ItemSwitch(icone: ImageVector, titulo: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Text(
                text = titulo,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LinhaValor(titulo: String, valor: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(titulo, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(valor, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Desenvolvedor(nome: String, email: String) {
    androidx.compose.foundation.layout.Column {
        Text(nome, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        Text(email, fontSize = 13.sp, color = HemareVermelhoAcao, modifier = Modifier.padding(top = 1.dp))
    }
}
