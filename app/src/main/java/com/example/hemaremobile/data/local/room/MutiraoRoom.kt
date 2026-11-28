package com.example.hemaremobile.data.local.room

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import kotlinx.coroutines.flow.Flow

/** O que ainda falta enviar à API. Vazio = igual ao servidor. */
object Pendencia {
    const val NENHUMA = ""
    const val CRIAR = "criar"
    const val ATUALIZAR = "atualizar"
    const val EXCLUIR = "excluir"
}

// A coluna "pendencia" entrou na versão 2 do banco. O valor padrão "criar" faz o que já existia ser enviado.

@Entity(tableName = "mutiroes", indices = [Index("dono")])
data class MutiraoEntity(
    @PrimaryKey val id: String, val dono: String, val nome: String, val descricao: String, val criadoEm: Long,
    @ColumnInfo(defaultValue = "criar") val pendencia: String = Pendencia.CRIAR
)

/** Excluir o mutirão apaga os convidados dele (chave estrangeira em cascata). */
@Entity(
    tableName = "convidados",
    foreignKeys = [
        ForeignKey(entity = MutiraoEntity::class, parentColumns = ["id"], childColumns = ["mutiraoId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mutiraoId")]
)
data class ConvidadoEntity(
    @PrimaryKey val id: String, val dono: String, val mutiraoId: String, val nome: String, val observacao: String,
    val doou: Boolean, val criadoEm: Long,
    @ColumnInfo(defaultValue = "criar") val pendencia: String = Pendencia.CRIAR
)

fun MutiraoEntity.toDomain() = Mutirao(id, dono, nome, descricao, criadoEm, pendente = pendencia != Pendencia.NENHUMA)
fun Mutirao.toEntity(pendencia: String) = MutiraoEntity(id, dono, nome, descricao, criadoEm, pendencia)
fun ConvidadoEntity.toDomain() =
    Convidado(id, dono, mutiraoId, nome, observacao, doou, criadoEm, pendente = pendencia != Pendencia.NENHUMA)
fun Convidado.toEntity(pendencia: String) = ConvidadoEntity(id, dono, mutiraoId, nome, observacao, doou, criadoEm, pendencia)

@Dao
interface MutiraoDao {
    // ---------- o que a tela vê (o que está marcado para excluir some na hora) ----------
    @Query("SELECT * FROM mutiroes WHERE dono = :dono AND pendencia != 'excluir' ORDER BY criadoEm DESC")
    fun observarMutiroes(dono: String): Flow<List<MutiraoEntity>>

    @Query("SELECT * FROM convidados WHERE dono = :dono AND mutiraoId = :mutiraoId AND pendencia != 'excluir' ORDER BY criadoEm DESC")
    fun observarConvidados(dono: String, mutiraoId: String): Flow<List<ConvidadoEntity>>

    // ---------- registros ----------
    @Query("SELECT * FROM mutiroes WHERE id = :id")
    suspend fun mutirao(id: String): MutiraoEntity?

    @Query("SELECT * FROM convidados WHERE id = :id")
    suspend fun convidado(id: String): ConvidadoEntity?

    @Upsert suspend fun gravarMutiroes(mutiroes: List<MutiraoEntity>)
    @Upsert suspend fun gravarConvidados(convidados: List<ConvidadoEntity>)

    @Query("DELETE FROM mutiroes WHERE id = :id")
    suspend fun apagarMutirao(id: String): Int

    @Query("DELETE FROM convidados WHERE id = :id")
    suspend fun apagarConvidado(id: String): Int

    // ---------- sincronização ----------
    @Query("SELECT * FROM mutiroes WHERE dono = :dono AND pendencia != '' ORDER BY criadoEm")
    suspend fun mutiroesPendentes(dono: String): List<MutiraoEntity>

    @Query("SELECT * FROM convidados WHERE dono = :dono AND pendencia != '' ORDER BY criadoEm")
    suspend fun convidadosPendentes(dono: String): List<ConvidadoEntity>

    @Query("DELETE FROM mutiroes WHERE dono = :dono AND pendencia = '' AND id NOT IN (:manter)")
    suspend fun apagarMutiroesSincronizadosFora(dono: String, manter: List<String>)

    @Query("DELETE FROM convidados WHERE dono = :dono AND mutiraoId = :mutiraoId AND pendencia = '' AND id NOT IN (:manter)")
    suspend fun apagarConvidadosSincronizadosFora(dono: String, mutiraoId: String, manter: List<String>)

    /** Traz a lista do servidor sem passar por cima do que ainda não foi enviado. */
    @Transaction
    suspend fun receberMutiroes(dono: String, doServidor: List<MutiraoEntity>) {
        val pendentes = mutiroesPendentes(dono).map { it.id }.toSet()
        gravarMutiroes(doServidor.filter { it.id !in pendentes })
        apagarMutiroesSincronizadosFora(dono, doServidor.map { it.id })
    }

    @Transaction
    suspend fun receberConvidados(dono: String, mutiraoId: String, doServidor: List<ConvidadoEntity>) {
        val pendentes = convidadosPendentes(dono).map { it.id }.toSet()
        gravarConvidados(doServidor.filter { it.id !in pendentes })
        apagarConvidadosSincronizadosFora(dono, mutiraoId, doServidor.map { it.id })
    }
}

/**
 * Banco Room dos mutirões. Cada versão do esquema fica registrada em app/schemas;
 * a passagem da versão 1 para a 2 (coluna "pendencia") é feita pela AutoMigration.
 */
@Database(
    entities = [MutiraoEntity::class, ConvidadoEntity::class], version = 2, exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
abstract class BancoMutiroes : RoomDatabase() {
    abstract fun mutiraoDao(): MutiraoDao
}
