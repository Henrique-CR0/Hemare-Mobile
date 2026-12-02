package com.example.hemaremobile.ui.telas

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.hemaremobile.R
import com.example.hemaremobile.ui.componentes.*
import com.example.hemaremobile.ui.theme.HemareMobileTheme

/** Tela "Sobre": o que é o app e quem fez. Os e-mails vêm de res/values/strings.xml (aparecem só se preenchidos). */
@Composable
fun SobreScreen() {
    val autores = listOf(
        "Henrique Carneiro Ribeiro" to stringResource(R.string.autor_henrique_email),
        "Lucas Pereira Vietiez" to stringResource(R.string.autor_lucas_email)
    )
    TelaLista("Sobre o Hemare") {
        bloco {
            LogoHemare(altura = 80)
            Espaco(8)
            Text(
                "Sobre", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Espaco(8)
            Paragrafo("O Hemare conecta doadores de sangue a hospitais e hemocentros. Projeto integrador.", suave = true)
        }
        bloco {
            Cartao {
                Titulo("Autores")
                autores.forEach { (nome, email) ->
                    Espaco(8)
                    Paragrafo(if (email.isBlank()) nome else "$nome — $email")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviaSobre() {
    HemareMobileTheme { SobreScreen() }
}
