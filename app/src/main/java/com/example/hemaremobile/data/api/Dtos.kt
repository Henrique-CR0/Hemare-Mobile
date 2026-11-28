package com.example.hemaremobile.data.api

import com.example.hemaremobile.data.ItemEstoque
import com.example.hemaremobile.data.LocalDoacao
import com.example.hemaremobile.domain.Noticia
import com.example.hemaremobile.domain.Noticias
import com.example.hemaremobile.domain.Textos
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.google.gson.annotations.SerializedName
import java.time.Instant

// DTOs: o formato exato do JSON da API. Os "mappers" (toDomain) convertem para os tipos do app,
// para o restante do código não depender de como o servidor escreve cada campo.
// O Gson não respeita o "não nulo" do Kotlin, então todo campo é anulável aqui.

data class LoginRequestDto(val email: String, val senha: String)
data class UsuarioDto(val id: Int?, val nome: String?, val email: String?, val tipo: String?)
data class LoginResponseDto(val token: String?, val usuario: UsuarioDto?)
data class ErroDto(val erro: String?)

data class LocalDto(
    val id: Int?, val nome: String?, val cidade: String?, val estado: String?, val endereco: String?,
    val telefone: String?, val latitude: Double?, val longitude: Double?
)

data class EstoqueDto(
    @SerializedName("tipo_sanguineo") val tipoSanguineo: String?,
    val hospital: String?, val cidade: String?, val estado: String?, val nivel: String?
)

data class NoticiaDto(
    val titulo: String?, val resumo: String?, val url: String?, val imagem: String?, val publicadaEm: String?,
    val fonte: String?, val categoria: String?, val uf: String?
)

data class FeedDto(val itens: List<NoticiaDto>?, val temMais: Boolean?)

data class MutiraoDto(val id: String?, val nome: String?, val descricao: String?, val criadoEm: Long?)
data class ConvidadoDto(
    val id: String?, val mutiraoId: String?, val nome: String?, val observacao: String?, val doou: Boolean?, val criadoEm: Long?
)

private fun String?.ouNulo(): String? = this?.takeIf { it.isNotBlank() && it != "null" }
private fun <T> T?.obrigatorio(campo: String): T =
    this ?: throw IllegalStateException("A resposta do servidor veio sem o campo \"$campo\".")

fun LocalDto.toDomain() = LocalDoacao(
    id.obrigatorio("id"), nome.obrigatorio("nome"), cidade.orEmpty(), estado.orEmpty(),
    endereco.ouNulo(), telefone.ouNulo(), latitude, longitude
)

fun EstoqueDto.toDomain() = ItemEstoque(
    tipoSanguineo.obrigatorio("tipo_sanguineo"), hospital.obrigatorio("hospital"), cidade.obrigatorio("cidade"),
    estado.orEmpty(), nivel.obrigatorio("nivel")
)

fun NoticiaDto.toDomain(id: Int): Noticia {
    val t = titulo.obrigatorio("titulo")
    val r = resumo.orEmpty()
    return Noticia(
        id, t, r, url.obrigatorio("url"), imagem.ouNulo(), Instant.parse(publicadaEm.obrigatorio("publicadaEm")).toEpochMilli(),
        fonte.orEmpty(), categoria.obrigatorio("categoria"), uf.ouNulo(), Noticias.chaveDoTitulo(t),
        Textos.normalizar("$t $r ${fonte.orEmpty()}")
    )
}

fun MutiraoDto.toDomain(dono: String) = Mutirao(id.obrigatorio("id"), dono, nome.orEmpty(), descricao.orEmpty(), criadoEm ?: 0L)
fun Mutirao.toDto() = MutiraoDto(id.ifBlank { null }, nome, descricao, criadoEm)
fun ConvidadoDto.toDomain(dono: String) =
    Convidado(id.obrigatorio("id"), dono, mutiraoId.orEmpty(), nome.orEmpty(), observacao.orEmpty(), doou ?: false, criadoEm ?: 0L)
fun Convidado.toDto() = ConvidadoDto(id.ifBlank { null }, mutiraoId, nome, observacao, doou, criadoEm)
