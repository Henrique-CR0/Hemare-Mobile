package com.example.hemaremobile.di

import android.content.Context
import androidx.room.Room
import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.data.local.BancoHemare
import com.example.hemaremobile.data.local.room.BancoMutiroes
import com.example.hemaremobile.data.local.room.MutiraoDao
import com.example.hemaremobile.data.remote.AutenticacaoFirebase
import com.example.hemaremobile.data.remote.AutenticacaoRemota
import com.example.hemaremobile.data.repository.AuthRepositoryImpl
import com.example.hemaremobile.data.repository.MutiraoRepositorySelecionavel
import com.example.hemaremobile.data.session.CriptografiaKeystore
import com.example.hemaremobile.data.session.SecureSessionDataStore
import com.example.hemaremobile.data.session.SessaoLocal
import com.example.hemaremobile.data.session.sessaoDataStore
import com.example.hemaremobile.domain.repository.AuthRepository
import com.example.hemaremobile.domain.repository.MutiraoRepository
import com.example.hemaremobile.domain.usecase.Relogio
import com.example.hemaremobile.services.AgendadorLembretes
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Como criar os objetos que o app compartilha. @Singleton = uma única instância para o app inteiro. */
@Module
@InstallIn(SingletonComponent::class)
object DadosModule {
    @Provides
    @Singleton
    fun loja(@ApplicationContext contexto: Context): HemareStore =
        HemareStore(BancoHemare(contexto), AgendadorLembretes(contexto)::reagendar)

    @Provides
    @Singleton
    fun bancoMutiroes(@ApplicationContext contexto: Context): BancoMutiroes =
        Room.databaseBuilder(contexto, BancoMutiroes::class.java, "hemare-mutiroes.db").build()

    @Provides
    fun mutiraoDao(banco: BancoMutiroes): MutiraoDao = banco.mutiraoDao()

    @Provides
    @Singleton
    fun sessaoLocal(@ApplicationContext contexto: Context): SessaoLocal =
        SecureSessionDataStore(contexto.sessaoDataStore, CriptografiaKeystore())

    @Provides
    fun relogio(): Relogio = Relogio { System.currentTimeMillis() }
}

/** Liga cada contrato do domínio à sua implementação (inversão de dependência). */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositorioModule {
    @Binds
    abstract fun autenticacao(implementacao: AuthRepositoryImpl): AuthRepository

    @Binds
    abstract fun autenticacaoRemota(implementacao: AutenticacaoFirebase): AutenticacaoRemota

    @Binds
    abstract fun mutiroes(implementacao: MutiraoRepositorySelecionavel): MutiraoRepository
}
