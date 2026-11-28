package com.example.hemaremobile.data.remote

import android.content.Context
import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.core.registrar
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** O Firebase só existe se o projeto foi compilado com app/google-services.json. */
@Singleton
class ConfiguracaoFirebase @Inject constructor(@ApplicationContext private val contexto: Context) {
    fun configurado(): Boolean = FirebaseApp.getApps(contexto).isNotEmpty()
}

/** Autenticação na nuvem. É uma interface para o login poder ser testado sem o Firebase. */
interface AutenticacaoRemota {
    suspend fun entrarOuCriar(email: String, senha: String)
    fun sair()
}

/** Firebase Authentication por e-mail e senha, usado junto com o login do app quando configurado. */
@Singleton
class AutenticacaoFirebase @Inject constructor(private val configuracao: ConfiguracaoFirebase) : AutenticacaoRemota {
    val uid: String? get() = if (configuracao.configurado()) FirebaseAuth.getInstance().currentUser?.uid else null

    /** Entra na conta do Firebase; se ela ainda não existir lá, cria. Uma falha não impede o login do app. */
    override suspend fun entrarOuCriar(email: String, senha: String) {
        if (!configuracao.configurado()) return
        val auth = FirebaseAuth.getInstance()
        try {
            auth.signInWithEmailAndPassword(email, senha).await()
        } catch (e: Exception) {
            try {
                auth.createUserWithEmailAndPassword(email, senha).await()
            } catch (outra: Exception) {
                registrar("Firebase Auth não entrou: ${outra.javaClass.simpleName}")
            }
        }
    }

    override fun sair() {
        if (configuracao.configurado()) FirebaseAuth.getInstance().signOut()
    }
}

/** Transforma exceções do Firebase em erros que a tela sabe explicar. */
object FirebaseExceptionMapper {
    fun mapear(e: Throwable): AppError = when {
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            AppError.NaoAutorizado("Sem permissão no Firestore. Entre de novo e confira as regras de segurança.")
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            AppError.Rede("Sem conexão com o Firestore.")
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            AppError.Desconhecido("O Firestore pede um índice. Abra o link que aparece no Logcat para criá-lo.")
        e is FirebaseAuthException -> AppError.NaoAutorizado("Não foi possível autenticar no Firebase.")
        else -> AppError.Desconhecido("Falha ao falar com o Firebase.")
    }
}
