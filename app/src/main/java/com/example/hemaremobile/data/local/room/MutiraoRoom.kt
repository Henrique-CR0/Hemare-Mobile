package com.example.hemaremobile.data.local.room

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "mutiroes", indices = [Index("dono")])
data class MutiraoEntity(
    @PrimaryKey val id: String, val dono: String, val nome: String, val descricao: String, val criadoEm: Long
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
    val doou: Boolean, val criadoEm: Long
)

fun MutiraoEntity.toDomain() = Mutirao(id, dono, nome, descricao, criadoEm)
fun Mutirao.toEntity() = MutiraoEntity(id, dono, nome, descricao, criadoEm)
fun ConvidadoEntity.toDomain() = Convidado(id, dono, mutiraoId, nome, observacao, doou, criadoEm)
fun Convidado.toEntity() = ConvidadoEntity(id, dono, mutiraoId, nome, observacao, doou, criadoEm)

@Dao
interface MutiraoDao {
    @Query("SELECT * FROM mutiroes WHERE dono = :dono ORDER BY criadoEm DESC")
    fun observarMutiroes(dono: String): Flow<List<MutiraoEntity>>

    @Query("SELECT * FROM convidados WHERE dono = :dono AND mutiraoId = :mutiraoId ORDER BY criadoEm DESC")
    fun observarConvidados(dono: String, mutiraoId: String): Flow<List<ConvidadoEntity>>

    @Insert suspend fun inserir(mutirao: MutiraoEntity)
    @Update suspend fun atualizar(mutirao: MutiraoEntity): Int
    @Delete suspend fun excluir(mutirao: MutiraoEntity): Int

    @Insert suspend fun inserirConvidado(convidado: ConvidadoEntity)
    @Update suspend fun atualizarConvidado(convidado: ConvidadoEntity): Int
    @Delete suspend fun excluirConvidado(convidado: ConvidadoEntity): Int
}

/** Banco Room dos mutirões. Cada versão do esquema fica registrada em app/schemas. */
@Database(entities = [MutiraoEntity::class, ConvidadoEntity::class], version = 1, exportSchema = true)
abstract class BancoMutiroes : RoomDatabase() {
    abstract fun mutiraoDao(): MutiraoDao
}
