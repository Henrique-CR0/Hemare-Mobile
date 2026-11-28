package com.example.hemaremobile.ui.telas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.presentation.mutirao.ConvidadosUiState
import com.example.hemaremobile.presentation.mutirao.ConvidadosViewModel
import com.example.hemaremobile.presentation.mutirao.MutiroesUiState
import com.example.hemaremobile.presentation.mutirao.MutiroesViewModel
import com.example.hemaremobile.ui.componentes.*
import com.example.hemaremobile.ui.theme.HemareMobileTheme

/** O que a pessoa pode fazer na lista de mutirões (os eventos sobem; o estado desce). */
data class AcoesMutiroes(
    val mudarNome: (String) -> Unit = {},
    val mudarDescricao: (String) -> Unit = {},
    val salvar: () -> Unit = {},
    val cancelar: () -> Unit = {},
    val editar: (Mutirao) -> Unit = {},
    val excluir: (Mutirao) -> Unit = {},
    val abrir: (Mutirao) -> Unit = {}
)

data class AcoesConvidados(
    val mudarNome: (String) -> Unit = {},
    val mudarObservacao: (String) -> Unit = {},
    val salvar: () -> Unit = {},
    val cancelar: () -> Unit = {},
    val editar: (Convidado) -> Unit = {},
    val excluir: (Convidado) -> Unit = {},
    val alternarDoou: (Convidado) -> Unit = {}
)

@Composable
private fun Carregando() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun MutiroesScreen(aoAbrir: (String) -> Unit, vm: MutiroesViewModel = hiltViewModel()) {
    val estado by vm.estado.collectAsState()
    MutiroesConteudo(
        estado,
        AcoesMutiroes(vm::mudarNome, vm::mudarDescricao, vm::salvar, vm::cancelarEdicao, vm::editar, vm::excluir) { aoAbrir(it.id) }
    )
}

@Composable
fun MutiroesConteudo(estado: MutiroesUiState, acoes: AcoesMutiroes) {
    TelaLista("Meus mutirões") {
        bloco {
            Paragrafo("Organize um grupo para doar junto e acompanhe quem já doou.", suave = true)
            Espaco(4)
            Dica("Dados guardados em: ${estado.origem}")
            if (estado.aviso.isNotBlank()) {
                Espaco(8)
                Aviso("📡 ${estado.aviso}")
            }
        }
        bloco {
            Cartao {
                Titulo(if (estado.editando == null) "Novo mutirão" else "Editando mutirão")
                Espaco(8)
                Campo(estado.nome, acoes.mudarNome, "Nome do mutirão")
                Espaco(6)
                Campo(estado.descricao, acoes.mudarDescricao, "Descrição (opcional)", linhas = 2)
                Espaco(10)
                Botao(if (estado.editando == null) "Criar mutirão" else "Salvar alterações", acoes.salvar)
                if (estado.editando != null) {
                    Espaco(6)
                    BotaoVazado("Cancelar edição", acoes.cancelar)
                }
                Mensagem(if (estado.erro.isNotBlank()) "❌ ${estado.erro}" else if (estado.mensagem.isNotBlank()) "✅ ${estado.mensagem}" else "")
            }
        }
        if (estado.carregando) {
            bloco { Carregando() }
        } else if (estado.mutiroes.isEmpty()) {
            bloco { Vazio("Você ainda não criou nenhum mutirão.") }
        } else {
            estado.mutiroes.forEach { m ->
                bloco {
                    Cartao {
                        Titulo("🩸 ${m.nome}")
                        if (estado.sincroniza && m.pendente) Dica("⏳ Aguardando envio ao servidor")
                        if (m.descricao.isNotBlank()) {
                            Espaco(4)
                            Paragrafo(m.descricao, suave = true)
                        }
                        Espaco(10)
                        Botao("Ver convidados", { acoes.abrir(m) })
                        Espaco(6)
                        BotaoVazado("Editar", { acoes.editar(m) })
                        Espaco(6)
                        BotaoVazado("Excluir", { acoes.excluir(m) }, perigo = true)
                    }
                }
            }
        }
    }
}

@Composable
fun MutiraoDetalheScreen(vm: ConvidadosViewModel = hiltViewModel()) {
    val estado by vm.estado.collectAsState()
    MutiraoDetalheConteudo(
        estado,
        AcoesConvidados(vm::mudarNome, vm::mudarObservacao, vm::salvar, vm::cancelarEdicao, vm::editar, vm::excluir, vm::alternarDoou)
    )
}

@Composable
fun MutiraoDetalheConteudo(estado: ConvidadosUiState, acoes: AcoesConvidados) {
    TelaLista(estado.mutirao?.nome ?: "Mutirão") {
        bloco {
            Text("🩸", fontSize = 64.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Espaco(8)
            Paragrafo(
                estado.mutirao?.descricao?.ifBlank { null } ?: "Mutirão sem descrição.",
                suave = true, centro = true
            )
            Espaco(8)
            Text(
                "${estado.quantosDoaram} de ${estado.convidados.size} convidados já doaram",
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
            )
            if (estado.aviso.isNotBlank()) {
                Espaco(8)
                Aviso("📡 ${estado.aviso}")
            }
        }
        bloco {
            Cartao {
                Titulo(if (estado.editando == null) "Adicionar convidado" else "Editando convidado")
                Espaco(8)
                Campo(estado.nome, acoes.mudarNome, "Nome do convidado")
                Espaco(6)
                Campo(estado.observacao, acoes.mudarObservacao, "Observação (opcional)")
                Espaco(10)
                Botao(if (estado.editando == null) "Adicionar" else "Salvar alterações", acoes.salvar)
                if (estado.editando != null) {
                    Espaco(6)
                    BotaoVazado("Cancelar edição", acoes.cancelar)
                }
                Mensagem(if (estado.erro.isNotBlank()) "❌ ${estado.erro}" else if (estado.mensagem.isNotBlank()) "✅ ${estado.mensagem}" else "")
            }
        }
        if (estado.carregando) {
            bloco { Carregando() }
        } else if (estado.convidados.isEmpty()) {
            bloco { Vazio("Nenhum convidado ainda.") }
        } else {
            estado.convidados.forEach { c ->
                bloco {
                    Cartao {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Titulo(c.nome)
                            if (estado.sincroniza && c.pendente) Dica("⏳ Aguardando envio ao servidor")
                            if (c.observacao.isNotBlank()) Paragrafo(c.observacao, suave = true)
                            CaixaMarcar("Já doou", c.doou, { acoes.alternarDoou(c) })
                        }
                        Espaco(6)
                        BotaoVazado("Editar", { acoes.editar(c) })
                        Espaco(6)
                        BotaoVazado("Remover", { acoes.excluir(c) }, perigo = true)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviaMutiroes() {
    HemareMobileTheme {
        MutiroesConteudo(
            MutiroesUiState(
                mutiroes = listOf(Mutirao("1", "6", "Mutirão da turma", "Sábado de manhã no hemocentro.")),
                carregando = false, origem = "Banco do aparelho (Room)"
            ),
            AcoesMutiroes()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviaDetalhe() {
    HemareMobileTheme {
        MutiraoDetalheConteudo(
            ConvidadosUiState(
                mutirao = Mutirao("1", "6", "Mutirão da turma", "Sábado de manhã no hemocentro."),
                convidados = listOf(Convidado("1", "6", "1", "Ana", "Vai de ônibus", doou = true), Convidado("2", "6", "1", "Bruno")),
                carregando = false
            ),
            AcoesConvidados()
        )
    }
}
