package com.example.hemaremobile.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** As rotas da API REST do Hemare. O Retrofit gera a implementação; o OkHttp faz o tráfego. */
interface HemareApiService {
    @GET("saude")
    suspend fun saude(): Response<Unit>

    @POST("auth/login")
    suspend fun login(@Body dados: LoginRequestDto): LoginResponseDto

    @GET("locais")
    suspend fun locais(): List<LocalDto>

    @GET("hospital/estoque-publico")
    suspend fun estoquePublico(): List<EstoqueDto>

    @GET("noticias/feed")
    suspend fun noticias(@Query("pagina") pagina: Int): FeedDto

    // ---------- CRUD de mutirões (exige o token do login) ----------
    @GET("mutiroes")
    suspend fun mutiroes(): List<MutiraoDto>

    @POST("mutiroes")
    suspend fun criarMutirao(@Body mutirao: MutiraoDto): MutiraoDto

    @PUT("mutiroes/{id}")
    suspend fun atualizarMutirao(@Path("id") id: String, @Body mutirao: MutiraoDto): MutiraoDto

    @DELETE("mutiroes/{id}")
    suspend fun excluirMutirao(@Path("id") id: String): Response<Unit>

    @GET("mutiroes/{id}/convidados")
    suspend fun convidados(@Path("id") mutiraoId: String): List<ConvidadoDto>

    @POST("mutiroes/{id}/convidados")
    suspend fun criarConvidado(@Path("id") mutiraoId: String, @Body convidado: ConvidadoDto): ConvidadoDto

    @PUT("convidados/{id}")
    suspend fun atualizarConvidado(@Path("id") id: String, @Body convidado: ConvidadoDto): ConvidadoDto

    @DELETE("convidados/{id}")
    suspend fun excluirConvidado(@Path("id") id: String): Response<Unit>
}
