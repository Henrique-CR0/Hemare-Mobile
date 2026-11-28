package com.example.hemaremobile.data

import com.example.hemaremobile.core.registrar
import com.example.hemaremobile.data.api.ApiHemare
import com.example.hemaremobile.domain.Textos
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.io.IOException

// Ligação com o servidor do Hemare (o backend do site). É opcional: sem endereço, o app segue com os dados do aparelho.

fun HemareStore.definirServidor(endereco: String?) {
    val limpo = endereco?.trim()?.takeIf { it.isNotEmpty() }?.let { ApiHemare.normalizarBase(it) }
    definir(atual().copy(servidor = limpo))
}

/** Junta a lista do servidor com a do aparelho: mantém as coordenadas (que o servidor não manda) dos locais com o mesmo nome. */
fun mesclarLocais(doServidor: List<LocalDoacao>, locais: List<LocalDoacao>): List<LocalDoacao> {
    fun chave(nome: String) = Textos.limpar(Textos.normalizar(nome))
    val porNome = locais.associateBy { chave(it.nome) }
    return doServidor.map { novo ->
        val antigo = porNome[chave(novo.nome)]
        if (novo.lat == null && antigo?.lat != null) novo.copy(lat = antigo.lat, lng = antigo.lng) else novo
    }
}

/**
 * Baixa locais, termômetro de estoque e notícias do servidor e troca os dados públicos do aparelho por eles.
 * As três chamadas são independentes, então rodam em paralelo (async/await): o tempo total é o da mais lenta.
 * Acompanhe no Logcat pelo filtro "HemareCoroutine".
 */
suspend fun HemareStore.sincronizarComServidor(): Res = coroutineScope {
    val base = atual().servidor ?: return@coroutineScope Res.erro("Informe o endereço do servidor do Hemare.")
    val api = ApiHemare(base)
    if (!api.saude()) return@coroutineScope Res.erro("Não consegui falar com $base. Confira o endereço e a internet.")

    registrar("sincronização: disparando 3 chamadas em paralelo")
    val pedidoLocais = async { tentar("locais") { api.locais() } }
    val pedidoEstoque = async { tentar("estoque") { api.estoquePublico() } }
    val pedidoNoticias = async { tentar("notícias") { api.noticias() } }

    val partes = mutableListOf<String>()
    val falhas = mutableListOf<String>()
    var e = atual()

    pedidoLocais.await()
        .onSuccess { if (it.isNotEmpty()) { e = e.copy(locais = mesclarLocais(it, e.locais)); partes.add("${it.size} locais") } }
        .onFailure { falhas.add("locais (${it.message})") }
    pedidoEstoque.await()
        .onSuccess { e = e.copy(estoqueExterno = it); partes.add("${it.size} níveis de estoque") }
        .onFailure { falhas.add("estoque (${it.message})") }
    pedidoNoticias.await()
        .onSuccess { if (it.isNotEmpty()) { e = e.copy(noticias = it, noticiasOcultas = emptySet()); partes.add("${it.size} notícias") } }
        .onFailure { falhas.add("notícias (${it.message})") }
    registrar("sincronização: respostas recebidas")

    if (partes.isEmpty()) {
        return@coroutineScope Res.erro("O servidor respondeu, mas nada foi baixado: ${falhas.joinToString("; ")}.")
    }
    // as mudanças feitas enquanto baixava (ex.: uma ação da pessoa) valem: só os campos públicos vêm do servidor
    val agora = atual()
    definir(
        agora.copy(
            locais = e.locais, estoqueExterno = e.estoqueExterno, noticias = e.noticias,
            noticiasOcultas = e.noticiasOcultas, sincronizadoEm = System.currentTimeMillis()
        )
    )
    Res.ok("Sincronizado: ${partes.joinToString(", ")}." + if (falhas.isNotEmpty()) " Falhou: ${falhas.joinToString("; ")}." else "")
}

/** Executa uma chamada; a falha de uma não derruba as outras que estão em paralelo. */
private suspend fun <T> tentar(nome: String, chamada: suspend () -> T): Result<T> {
    registrar("buscando $nome")
    return try {
        Result.success(chamada())
    } catch (x: IOException) {
        Result.failure(x)
    }
}

/** Confere o login no servidor (usa a conta real do site). Não guarda a senha. */
suspend fun testarLoginNoServidor(base: String, email: String, senha: String): Res = try {
    val s = ApiHemare(base).login(email, senha)
    Res.ok("Conectado como ${s.nome.ifBlank { s.email }} (${s.tipo}).")
} catch (x: IOException) {
    Res.erro(x.message ?: "Falha de conexão.")
}
