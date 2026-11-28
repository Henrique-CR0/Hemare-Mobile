package com.example.hemaremobile.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.hemaremobile.domain.model.Mutirao
import com.example.hemaremobile.domain.usecase.AtualizarConvidadoUseCase
import com.example.hemaremobile.domain.usecase.AtualizarMutiraoUseCase
import com.example.hemaremobile.domain.usecase.CriarConvidadoUseCase
import com.example.hemaremobile.domain.usecase.CriarMutiraoUseCase
import com.example.hemaremobile.domain.usecase.ExcluirConvidadoUseCase
import com.example.hemaremobile.domain.usecase.ExcluirMutiraoUseCase
import com.example.hemaremobile.domain.usecase.ObservarConvidadosUseCase
import com.example.hemaremobile.domain.usecase.ObservarMutiroesUseCase
import com.example.hemaremobile.domain.usecase.SincronizarMutiroesUseCase
import com.example.hemaremobile.core.AppError
import com.example.hemaremobile.fakes.FakeAuthRepository
import com.example.hemaremobile.fakes.FakeMutiraoRepository
import com.example.hemaremobile.presentation.mutirao.ARGUMENTO_MUTIRAO
import com.example.hemaremobile.presentation.mutirao.ConvidadosViewModel
import com.example.hemaremobile.presentation.mutirao.MutiroesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MutiraoViewModelsTest {
    private val repo = FakeMutiraoRepository()
    private val auth = FakeAuthRepository().apply { usuarioAtualId.value = 6 }

    @Before fun preparar() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun limpar() = Dispatchers.resetMain()

    private fun mutiroes() = MutiroesViewModel(
        ObservarMutiroesUseCase(repo), CriarMutiraoUseCase(repo), AtualizarMutiraoUseCase(repo),
        ExcluirMutiraoUseCase(repo), SincronizarMutiroesUseCase(repo), auth, repo
    )

    private fun convidados(mutiraoId: String) = ConvidadosViewModel(
        SavedStateHandle(mapOf(ARGUMENTO_MUTIRAO to mutiraoId)), ObservarMutiroesUseCase(repo), ObservarConvidadosUseCase(repo),
        CriarConvidadoUseCase(repo), AtualizarConvidadoUseCase(repo), ExcluirConvidadoUseCase(repo),
        SincronizarMutiroesUseCase(repo), auth, repo
    )

    @Test fun `a lista mostra so os mutiroes de quem esta logado`() = runTest {
        repo.mutiroes.value = listOf(Mutirao("a", "6", "Meu"), Mutirao("b", "7", "De outra pessoa"))
        assertEquals(listOf("Meu"), mutiroes().estado.value.mutiroes.map { it.nome })
    }

    @Test fun `salvar cria, limpa o formulario e mostra a mensagem`() = runTest {
        val vm = mutiroes()
        vm.mudarNome("Turma de ADS")
        vm.salvar()
        val s = vm.estado.value
        assertEquals(listOf("Turma de ADS"), s.mutiroes.map { it.nome })
        assertEquals("", s.nome)
        assertEquals("Mutirão criado.", s.mensagem)
    }

    @Test fun `o mesmo salvar atualiza quando ha um mutirao em edicao`() = runTest {
        repo.mutiroes.value = listOf(Mutirao("a", "6", "Antigo"))
        val vm = mutiroes()
        vm.editar(vm.estado.value.mutiroes.single())
        vm.mudarNome("Novo")
        vm.salvar()
        assertEquals(listOf("Novo"), vm.estado.value.mutiroes.map { it.nome })
        assertNull(vm.estado.value.editando)
    }

    @Test fun `erro de validacao e erro do repositorio aparecem no estado`() = runTest {
        val vm = mutiroes()
        vm.salvar()
        assertEquals("Informe o nome do mutirão.", vm.estado.value.erro)
        repo.falhar = true
        vm.mudarNome("Turma")
        vm.salvar()
        assertEquals("Sem conexão.", vm.estado.value.erro)
        assertEquals("Turma", vm.estado.value.nome) // o que foi digitado não se perde
    }

    @Test fun `sincroniza ao abrir e depois de salvar, e a falha vira aviso sem desfazer o que foi salvo`() = runTest {
        val vm = mutiroes()
        assertEquals(1, repo.sincronizacoes)
        repo.falhaAoSincronizar = AppError.Rede("Sem conexão com o servidor.")
        vm.mudarNome("Turma")
        vm.salvar()
        assertEquals(2, repo.sincronizacoes)
        assertEquals("Sem conexão com o servidor.", vm.estado.value.aviso)
        assertEquals("Mutirão criado.", vm.estado.value.mensagem)
        assertEquals(1, vm.estado.value.mutiroes.size)
    }

    @Test fun `detalhe adiciona convidado, marca como doou e remove`() = runTest {
        repo.mutiroes.value = listOf(Mutirao("a", "6", "Turma"))
        val vm = convidados("a")
        assertEquals("Turma", vm.estado.value.mutirao?.nome)

        vm.mudarNome("Ana")
        vm.salvar()
        val ana = vm.estado.value.convidados.single()
        assertEquals(0, vm.estado.value.quantosDoaram)

        vm.alternarDoou(ana)
        assertEquals(1, vm.estado.value.quantosDoaram)

        vm.excluir(vm.estado.value.convidados.single())
        assertTrue(vm.estado.value.convidados.isEmpty())
    }
}
