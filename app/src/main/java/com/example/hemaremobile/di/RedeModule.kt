package com.example.hemaremobile.di

import com.example.hemaremobile.data.api.FabricaApi
import com.example.hemaremobile.data.api.Rede
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

/** Rede: um único OkHttp (com tempos limite) para o app e a fábrica que cria o Retrofit para cada servidor. */
@Module
@InstallIn(SingletonComponent::class)
object RedeModule {
    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = Rede.base

    @Provides
    @Singleton
    fun fabricaApi(cliente: OkHttpClient): FabricaApi = FabricaApi(cliente)
}
