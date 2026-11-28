package com.example.hemaremobile

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hemaremobile.data.local.room.BancoMutiroes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A AutoMigration da versão 1 para a 2 não perde dados e marca o que existia para ser enviado. */
@RunWith(AndroidJUnit4::class)
class MigracaoRoomTest {
    private val nome = "migracao-teste.db"

    @get:Rule
    val ajudante = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), BancoMutiroes::class.java)

    @Test
    fun daVersao1Para2MantemOsDados() {
        ajudante.createDatabase(nome, 1).use { banco ->
            banco.execSQL("INSERT INTO mutiroes (id, dono, nome, descricao, criadoEm) VALUES ('a', '6', 'Turma', '', 1)")
            banco.execSQL(
                "INSERT INTO convidados (id, dono, mutiraoId, nome, observacao, doou, criadoEm) VALUES ('c', '6', 'a', 'Ana', '', 1, 2)"
            )
        }
        ajudante.runMigrationsAndValidate(nome, 2, true).use { banco ->
            banco.query("SELECT nome, pendencia FROM mutiroes").use {
                it.moveToFirst()
                assertEquals("Turma", it.getString(0))
                assertEquals("criar", it.getString(1))
            }
            banco.query("SELECT doou, pendencia FROM convidados").use {
                it.moveToFirst()
                assertEquals(1, it.getInt(0))
                assertEquals("criar", it.getString(1))
            }
        }
    }
}
