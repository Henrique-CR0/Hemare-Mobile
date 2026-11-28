package com.example.hemaremobile.data.api

import com.example.hemaremobile.BuildConfig
import com.example.hemaremobile.data.ItemEstoque
import com.example.hemaremobile.data.LocalDoacao
import com.example.hemaremobile.domain.Noticia
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ErroApi(val codigo: Int, mensagem: String) : IOException(mensagem)

data class SessaoRemota(val token: String, val nome: String, val email: String, val tipo: String)

/** Monta o OkHttp (tempos limite, token e log) e o Retrofit (JSON com Gson). */
object Rede {
    /**
     * No Logcat (filtro "okhttp") aparecem as chamadas completas, só na versão de teste.
     * No login o corpo fica de fora para a senha nunca ser registrada, e o token é escondido.
     */
    private fun log(): Interceptor {
        fun com(nivel: HttpLoggingInterceptor.Level) = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) nivel else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
        }
        val completo = com(HttpLoggingInterceptor.Level.BODY)
        val resumido = com(HttpLoggingInterceptor.Level.BASIC)
        return Interceptor { cadeia ->
            if (cadeia.request().url.encodedPath.contains("/auth/")) resumido.intercept(cadeia) else completo.intercept(cadeia)
        }
    }

    private fun autenticacao(token: String?) = Interceptor { cadeia ->
        val pedido = if (token == null) cadeia.request()
        else cadeia.request().newBuilder().header("Authorization", "Bearer $token").build()
        cadeia.proceed(pedido)
    }

    val base: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    /** Os clientes derivam de um só, então reaproveitam as conexões abertas. */
    fun cliente(token: String?, origem: OkHttpClient = base): OkHttpClient = origem.newBuilder()
        .addInterceptor(autenticacao(token))
        .addInterceptor(log())
        .build()

    fun servico(endereco: String, token: String?, origem: OkHttpClient = base): HemareApiService = Retrofit.Builder()
        .baseUrl(endereco.trimEnd('/') + "/")
        .client(cliente(token, origem))
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(HemareApiService::class.java)
}

/** Cria o cliente da API para um endereço, reaproveitando o OkHttp do app (fornecido pelo Hilt). */
class FabricaApi(private val cliente: OkHttpClient) {
    fun api(endereco: String, token: String? = null) = ApiHemare(endereco, token, cliente)
}

/**
 * Cliente da API do backend do Hemare. Traduz as falhas (inclusive `{ "erro": "..." }`) para a frase que a pessoa lê
 * e entrega ao app os tipos do domínio, nunca os DTOs.
 */
class ApiHemare(base: String, private val token: String? = null, private val cliente: OkHttpClient = Rede.base) {
    private val base = normalizarBase(base)

    suspend fun <T> chamar(bloco: suspend HemareApiService.() -> T): T = withContext(Dispatchers.IO) {
        try {
            Rede.servico(base, token, cliente).bloco()
        } catch (e: HttpException) {
            throw ErroApi(e.code(), mensagemDeErro(e.code(), e.response()?.errorBody()?.string().orEmpty()))
        } catch (e: IOException) {
            throw e
        } catch (e: RuntimeException) {
            // endereço mal formado ou JSON fora do esperado
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            throw IOException(e.message ?: "Resposta inesperada do servidor.")
        }
    }

    /** Para as chamadas sem corpo (DELETE, /saude): o Retrofit não lança erro sozinho nesses casos. */
    suspend fun confirmar(bloco: suspend HemareApiService.() -> Response<Unit>) {
        val r = chamar(bloco)
        if (!r.isSuccessful) throw ErroApi(r.code(), mensagemDeErro(r.code(), r.errorBody()?.string().orEmpty()))
    }

    suspend fun saude(): Boolean = try { confirmar { saude() }; true } catch (e: IOException) { false }

    suspend fun login(email: String, senha: String): SessaoRemota {
        val r = chamar { login(LoginRequestDto(email, senha)) }
        val token = r.token ?: throw IOException("O servidor não devolveu o token do login.")
        val u = r.usuario
        return SessaoRemota(token, u?.nome.orEmpty(), u?.email.orEmpty(), u?.tipo.orEmpty())
    }

    suspend fun locais(): List<LocalDoacao> = chamar { locais().map { it.toDomain() } }

    suspend fun estoquePublico(): List<ItemEstoque> = chamar { estoquePublico().map { it.toDomain() } }

    /** Páginas do feed de notícias (a API devolve 20 por vez). */
    suspend fun noticias(paginas: Int = 2): List<Noticia> = chamar {
        val todas = mutableListOf<Noticia>()
        for (p in 1..paginas) {
            val feed = noticias(p)
            val inicio = todas.size + 1
            feed.itens.orEmpty().forEachIndexed { i, n -> todas.add(n.toDomain(inicio + i)) }
            if (feed.temMais != true) break
        }
        todas
    }

    companion object {
        /** Aceita "meuservidor.com", "http://192.168.0.5:3000/" etc. e devolve a base sem barra no fim. */
        fun normalizarBase(texto: String): String {
            var t = texto.trim().trimEnd('/')
            if (t.isNotEmpty() && !t.startsWith("http://") && !t.startsWith("https://")) t = (if (t.startsWith("localhost") || t.first().isDigit()) "http://" else "https://") + t
            return t
        }

        fun parametro(valor: String): String = URLEncoder.encode(valor, "UTF-8")

        fun mensagemDeErro(codigo: Int, corpo: String): String {
            val doServidor = try {
                Gson().fromJson(corpo, ErroDto::class.java)?.erro?.takeIf { it.isNotBlank() }
            } catch (e: Exception) {
                null
            }
            return doServidor ?: when (codigo) {
                401 -> "Sessão expirada. Entre de novo."
                403 -> "Sua conta não tem permissão para isto."
                404 -> "Não encontrado no servidor."
                429 -> "Muitas tentativas. Espere um pouco."
                else -> "O servidor respondeu com erro ($codigo)."
            }
        }
    }
}
