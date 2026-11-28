package com.example.hemaremobile.domain.usecase

import com.example.hemaremobile.core.AppResult
import com.example.hemaremobile.domain.model.Convidado
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.fakes.FakeMutiraoRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MutiraoUseCasesTest {
    private val repo = FakeMutiraoRepository()
    private val bom = Mutirao(dono = "6", nome = "  Mutirão da turma ", descricao = " sábado ")

    private fun mensagem(r: AppResult<Unit>) = (r as AppResult.Falha).erro.mensagem

    @Test fun `criar rejeita nome vazio sem chamar o repositorio`() = runTest {
        assertEquals("Informe o nome do mutirão.", mensagem(CriarMutiraoUseCase(repo)(bom.copy(nome = "   "))))
        assertEquals(0, repo.chamadasDeGravacao)
    }

    @Test fun `criar exige usuario identificado e limita o tamanho do nome`() = runTest {
        assertEquals("Usuário não identificado.", mensagem(CriarMutiraoUseCase(repo)(bom.copy(dono = ""))))
        assertTrue(CriarMutiraoUseCase(repo)(bom.copy(nome = "a".repeat(81))) is AppResult.Falha)
        assertEquals(0, repo.chamadasDeGravacao)
    }

    @Test fun `criar salva o mutirao valido sem espacos sobrando`() = runTest {
        assertTrue(CriarMutiraoUseCase(repo)(bom) is AppResult.Sucesso)
        assertEquals("Mutirão da turma", repo.mutiroes.value.single().nome)
        assertEquals("sábado", repo.mutiroes.value.single().descricao)
    }

    @Test fun `atualizar e excluir exigem o identificador`() = runTest {
        assertEquals("Mutirão inválido.", mensagem(AtualizarMutiraoUseCase(repo)(bom)))
        assertEquals("Mutirão inválido.", mensagem(ExcluirMutiraoUseCase(repo)(bom)))
        assertEquals(0, repo.chamadasDeGravacao)
    }

    @Test fun `excluir o mutirao leva os convidados junto`() = runTest {
        CriarMutiraoUseCase(repo)(bom)
        val m = repo.mutiroes.value.single()
        CriarConvidadoUseCase(repo)(Convidado(dono = "6", mutiraoId = m.id, nome = "Ana"))
        ExcluirMutiraoUseCase(repo)(m)
        assertTrue(repo.mutiroes.value.isEmpty())
        assertTrue(repo.convidados.value.isEmpty())
    }

    @Test fun `convidado exige mutirao e nome`() = runTest {
        val criar = CriarConvidadoUseCase(repo)
        assertEquals("Selecione um mutirão.", mensagem(criar(Convidado(dono = "6", nome = "Ana"))))
        assertEquals("Informe o nome do convidado.", mensagem(criar(Convidado(dono = "6", mutiraoId = "m1", nome = " "))))
        assertEquals("Convidado inválido.", mensagem(AtualizarConvidadoUseCase(repo)(Convidado(dono = "6", mutiraoId = "m1", nome = "Ana"))))
        assertEquals("Convidado inválido.", mensagem(ExcluirConvidadoUseCase(repo)(Convidado())))
        assertEquals(0, repo.chamadasDeGravacao)
    }

    @Test fun `marcar como doou atualiza o convidado`() = runTest {
        CriarConvidadoUseCase(repo)(Convidado(dono = "6", mutiraoId = "m1", nome = "Ana"))
        val ana = repo.convidados.value.single()
        assertTrue(AtualizarConvidadoUseCase(repo)(ana.copy(doou = true)) is AppResult.Sucesso)
        assertTrue(repo.convidados.value.single().doou)
    }
}
