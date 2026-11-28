# Requisitos das aulas aplicados ao Hemare Mobile

Mapa de onde cada requisito está no código e em que situação.

**Legenda:** ✅ feito e verificado (teste ou emulador) · 🟡 feito, mas não verificado em execução · 🔧 depende de você · ➖ não se aplica

Os exemplos das aulas (produtos, contatos, receitas, projetos e tarefas) viraram uma funcionalidade do próprio Hemare:
**Mutirões de doação** (registro mestre) e **Convidados** (registro detalhe). Entre como doador e abra
**Minha área → Meus mutirões**.

## Fluxo da arquitetura

```
Tela Compose → ViewModel (StateFlow) → Use Case → Repository (interface) → Repository (implementação)
                                                                            ├─ Room (aparelho)
                                                                            ├─ API REST (Retrofit)
                                                                            └─ Cloud Firestore
```

Camadas em `app/src/main/java/com/example/hemaremobile/`: `presentation/` e `ui/` (telas e ViewModels),
`domain/` (entidades, contratos e casos de uso), `data/` (implementações), `di/` (Hilt), `core/` (AppResult e AppError).

## Aula: Arquitetura MVVM + Clean Architecture e Coroutines

| Requisito | Onde | Situação |
|---|---|---|
| MVVM com estado observável | `presentation/`, `UiState` + `StateFlow` | ✅ |
| Camadas presentation, domain e data | pacotes acima | ✅ no login, nos mutirões e na API |
| Coroutines, `viewModelScope`, trabalho fora da tela | ViewModels, `ApiHemare` (`Dispatchers.IO`) | ✅ |
| Chamadas em paralelo com `async/await` | `data/StoreServidor.kt` | 🟡 |
| Acompanhar threads no Logcat | filtro `HemareCoroutine` | ✅ (auto-login visto no Logcat) |
| Botão de login só habilita com os campos preenchidos | `ui/telas/Entrada.kt` | ✅ |
| Lista com `LazyColumn`, tela de detalhe e voltar | `ui/telas/Mutiroes.kt` | ✅ lista e detalhe; 🟡 voltar do detalhe para a lista |
| Tela "Sobre" com autores e e-mails | `ui/telas/Sobre.kt` (menu Lista e Início) | 🟡 |
| `@Preview` | telas de mutirões e Sobre | 🟡 só nas telas novas |
| Botão para voltar à Home na tela de configuração | `ConfiguracaoScreen.kt` | 🟡 |
| Trocar cores e tamanho de fonte | o app já tem tema claro/escuro, alto contraste e A−/A+ | ➖ identidade mantida |

## Aula: Uso de API para persistência remota

| Requisito | Onde | Situação |
|---|---|---|
| Retrofit com `GET`, `POST`, `PUT`, `DELETE` | `data/api/HemareApiService.kt` | ✅ testes com MockWebServer |
| OkHttp com log e tempos limite | `data/api/ApiHemare.kt` (`Rede`) | ✅ |
| DTOs e mappers para o domínio | `data/api/Dtos.kt` | ✅ |
| Repositório que usa a API | `data/repository/RestMutiraoRepository.kt` | ✅ nos testes · 🟡 no emulador |
| Estados de carregando, erro e sucesso | ViewModels e telas | ✅ |
| Servidor para testar | `tools/servidor-demo/servidor.js` | ✅ CRUD conferido com `curl` |

## Aula: Login, auto-login, validações e testes

| Requisito | Onde | Situação |
|---|---|---|
| `LoginUseCase` e `RegisterUseCase` validam antes de chamar o repositório | `domain/usecase/AuthUseCases.kt` | ✅ |
| Token da API guardado e enviado no cabeçalho | `AuthRepositoryImpl`, `Rede` | ✅ nos testes |
| DataStore com a sessão, cifrada pelo Android Keystore | `data/session/SessaoLocal.kt` | ✅ teste no aparelho |
| Auto-login ao abrir o app | `AutoLoginUseCase`, `AuthViewModel` | ✅ emulador |
| Sessão expira em 1 hora, mesmo com o app aberto | `SessaoUsuario.VALIDADE_MS` | ✅ por teste · 🟡 não esperei 1 hora |
| Logout | `LogoutUseCase` | ✅ por teste · 🟡 no emulador |
| Cadastro leva ao login | `navigation/Navegacao.kt` | 🟡 |
| CRUD com validação no caso de uso | `domain/usecase/MutiraoUseCases.kt` | ✅ |
| `http://` só para desenvolvimento | `app/src/debug` (a versão de lançamento exige HTTPS) | ✅ |

O token do servidor de demonstração é um código aleatório, e não um JWT de verdade.

## Aula: Persistência local e remota, Hilt e testes

| Requisito | Onde | Situação |
|---|---|---|
| Room com `@Entity`, `@Dao`, `@Database` e `Flow` | `data/local/room/MutiraoRoom.kt` | ✅ teste no aparelho |
| `exportSchema = true` | `app/schemas/` | ✅ |
| `AutoMigration` | banco ainda na versão 1 | ➖ só quando o esquema mudar |
| Hilt: `@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`, `@Module`, `@Provides`, `@Binds`, `@Singleton` | `HemareApp`, `MainActivity`, `di/Modulos.kt` | ✅ |
| Testes com repositórios falsos e `runTest` | `app/src/test/.../fakes` | ✅ |
| Firestore como persistência remota | ver abaixo | 🔧 🟡 |

## Aula: Login e CRUD mestre-detalhe com Firestore

| Requisito | Onde | Situação |
|---|---|---|
| CRUD mestre-detalhe filtrado pelo usuário logado | Mutirões e Convidados | ✅ com Room |
| Criar e atualizar pelo mesmo botão | `salvar()` nos ViewModels | ✅ por teste |
| Marcar como concluído ("Já doou") | detalhe do mutirão | ✅ emulador |
| Excluir o mestre apaga os detalhes | Room em cascata; Firestore em lote | ✅ Room · 🟡 Firestore |
| `AppResult`, `AppError` e mapeamento de exceções | `core/`, `data/remote/Firebase.kt` | ✅ |
| Firebase Auth por e-mail e senha | `data/remote/Firebase.kt` | 🔧 🟡 nunca executado |
| Firestore com escuta em tempo real (`callbackFlow`) | `data/remote/FirestoreMutiraoRepository.kt` | 🔧 🟡 nunca executado |
| Regras de segurança e índices | `firestore.rules`, `firestore.indexes.json` | 🔧 publicar no console |

## Aula: Estruturas de repetição

O arquivo trata de algoritmos (`while`, `do-while`, `for` e laços aninhados) em exercícios de lógica. ➖ Não gera requisito para o aplicativo.

## De onde vêm os dados dos mutirões

O app escolhe sozinho, e mostra a fonte no topo da tela:

1. **Cloud Firestore**, se o app foi compilado com `app/google-services.json`;
2. **API REST**, se há um endereço de servidor em Configuração;
3. **Banco do aparelho (Room)**, nos demais casos.

Para testar pela API: rode `node tools/servidor-demo/servidor.js`, informe `http://10.0.2.2:3000` em Configuração,
**saia e entre de novo** com `doador@hemare.com` (é no login que o token é obtido).

## Ligar o Firebase (precisa ser feito por você)

1. Em console.firebase.google.com, crie um projeto e adicione um app Android com o pacote `com.example.hemaremobile`.
2. Baixe o `google-services.json` e coloque em `app/` (o arquivo está no `.gitignore`).
3. Em Authentication, habilite **E-mail/senha**.
4. Crie o banco **Firestore** e publique `firestore.rules` e os índices de `firestore.indexes.json`.
5. Compile de novo. Ao entrar no app, a conta é criada no Firebase Auth com o mesmo e-mail e senha; use só contas fictícias.

## O que não foi migrado

- As telas antigas (agenda, hospital, administração etc.) continuam usando o `HemareStore` diretamente, sem um ViewModel por tela.
- Os demais dados do app continuam no SQLite (`BancoHemare`); o Room foi usado nos mutirões.
- Não há teste de interface com Compose.

## Testes

```
.\gradlew.bat :app:testDebugUnitTest --rerun
.\gradlew.bat --no-configuration-cache :app:connectedDebugAndroidTest
```

146 testes na JVM e 17 no emulador. O segundo comando desinstala o app do emulador ao terminar.
