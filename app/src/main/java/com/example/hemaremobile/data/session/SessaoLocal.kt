package com.example.hemaremobile.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.hemaremobile.domain.model.SessaoUsuario
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Onde a sessão do login fica guardada entre uma abertura e outra do app. */
interface SessaoLocal {
    suspend fun ler(): SessaoUsuario?
    suspend fun salvar(sessao: SessaoUsuario)
    suspend fun limpar()

    /** A última escolha em "Manter conectado". Fica salva mesmo depois de sair. Sem escolha, vale marcado. */
    suspend fun escolhaManter(): Boolean
    suspend fun salvarEscolhaManter(manter: Boolean)
}

/** O DataStore não criptografa sozinho: os dados sensíveis passam por aqui antes de serem gravados. */
interface Criptografia {
    fun cifrar(texto: String): String
    fun decifrar(cifrado: String): String
}

/** AES-GCM com uma chave criada dentro do Android Keystore, que nunca sai do aparelho. */
class CriptografiaKeystore(private val apelido: String = "hemare_sessao") : Criptografia {
    private fun chave(): SecretKey {
        val cofre = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (cofre.getKey(apelido, null) as? SecretKey)?.let { return it }
        val gerador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gerador.init(
            KeyGenParameterSpec.Builder(apelido, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gerador.generateKey()
    }

    override fun cifrar(texto: String): String {
        val cifra = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, chave()) }
        val dados = cifra.doFinal(texto.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(byteArrayOf(cifra.iv.size.toByte()) + cifra.iv + dados)
    }

    override fun decifrar(cifrado: String): String {
        val tudo = Base64.getDecoder().decode(cifrado)
        val tamanho = tudo[0].toInt()
        val cifra = Cipher.getInstance("AES/GCM/NoPadding")
        cifra.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, tudo, 1, tamanho))
        return String(cifra.doFinal(tudo, 1 + tamanho, tudo.size - 1 - tamanho), Charsets.UTF_8)
    }
}

val Context.sessaoDataStore: DataStore<Preferences> by preferencesDataStore(name = "sessao_segura")

/** Sessão do login em DataStore: identificador, e-mail e token cifrados, mais a data de validade. */
class SecureSessionDataStore(private val dados: DataStore<Preferences>, private val cripto: Criptografia) : SessaoLocal {
    private val uid = stringPreferencesKey("uid")
    private val email = stringPreferencesKey("email")
    private val token = stringPreferencesKey("token")
    private val expira = longPreferencesKey("expira_em")
    private val lembrar = booleanPreferencesKey("lembrar")
    private val manter = booleanPreferencesKey("manter_conectado")

    override suspend fun ler(): SessaoUsuario? {
        val p = dados.data.first()
        val id = p[uid] ?: return null
        return try {
            SessaoUsuario(
                cripto.decifrar(id).toInt(), cripto.decifrar(p[email].orEmpty()),
                p[token]?.let { cripto.decifrar(it) }, p[expira] ?: 0L, p[lembrar] ?: false
            )
        } catch (e: Exception) {
            limpar() // chave trocada ou arquivo adulterado: melhor pedir o login de novo
            null
        }
    }

    override suspend fun salvar(sessao: SessaoUsuario) {
        dados.edit { p ->
            p[uid] = cripto.cifrar(sessao.uid.toString())
            p[email] = cripto.cifrar(sessao.email)
            val t = sessao.token
            if (t == null) p.remove(token) else p[token] = cripto.cifrar(t)
            p[expira] = sessao.expiraEm
            p[lembrar] = sessao.lembrar
        }
    }

    /** Apaga só a sessão: a escolha de "Manter conectado" continua salva. */
    override suspend fun limpar() {
        dados.edit { p ->
            p.remove(uid); p.remove(email); p.remove(token); p.remove(expira); p.remove(lembrar)
        }
    }

    override suspend fun escolhaManter(): Boolean = dados.data.first()[manter] ?: true

    override suspend fun salvarEscolhaManter(manter: Boolean) {
        dados.edit { it[this.manter] = manter }
    }
}
