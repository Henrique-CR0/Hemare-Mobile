package com.example.hemaremobile.core

import android.util.Log

/** Erros que a tela sabe explicar para a pessoa. Nenhuma exceção técnica chega até a interface. */
sealed class AppError(val mensagem: String) {
    class Validacao(mensagem: String) : AppError(mensagem)
    class Rede(mensagem: String) : AppError(mensagem)
    class NaoAutorizado(mensagem: String) : AppError(mensagem)
    class Desconhecido(mensagem: String) : AppError(mensagem)
}

/** Resultado de uma operação: deu certo (com o dado) ou falhou (com o motivo). */
sealed class AppResult<out T> {
    data class Sucesso<T>(val dado: T) : AppResult<T>()
    data class Falha(val erro: AppError) : AppResult<Nothing>()
}

/** Marca usada no Logcat para acompanhar as coroutines: filtre por "HemareCoroutine". */
const val TAG_COROUTINE = "HemareCoroutine"

/** Registra no Logcat com o nome da thread. Nos testes da JVM não há Logcat, então a falha é ignorada. */
fun registrar(mensagem: String) {
    try {
        Log.d(TAG_COROUTINE, "$mensagem [thread: ${Thread.currentThread().name}]")
    } catch (e: RuntimeException) {
        // android.util.Log não existe fora do Android
    }
}
