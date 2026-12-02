# Requisitos das aulas aplicados ao Hemare Mobile

Mapa de onde cada requisito está no código e em que situação.

**Legenda:** ✅ feito e verificado por teste · 🟡 feito, mas não verificado em execução · 🔧 depende de você · ➖ não se aplica

Os exemplos das aulas (produtos, contatos, receitas, projetos e tarefas) viraram uma funcionalidade do próprio Hemare:
**Mutirões de doação** (registro mestre) e **Convidados** (registro detalhe). Entre como doador e abra
**Minha área → Meus mutirões**.

## Fluxo da arquitetura

```
Tela Compose → ViewModel (StateFlow) → Use Case → Repository (interface)
                                                    ├─ Offline-first: Room (aparelho) ⇄ RemoteDataSource (API REST)
                                                    └─ Cloud Firestore (quando o Firebase está configurado)
```

Camadas em `app/src/main/java/com/example/hemaremobile/`: `presentation/` e `ui/` (telas e ViewModels),
`domain/` (entidades, contratos e casos de uso), `data/` (implementações), `di/` (Hilt), `core/` (AppResult e AppError).

## Aula: Arquitetura MVVM + Clean Architecture e Coroutines

| Requisito | Onde | Situação |
|---|---|---|
| MVVM com estado observável | `presentation/`, `UiState` + `StateFlow` | ✅ |
| Camadas presentation, domain e data | pacotes acima | ✅ no login, nos mutirões e na API |
| Coroutines, `viewModelScope`, trabalho fora da tela | ViewModels, `ApiHemare` (`Dispatchers.IO`) | ✅ |
| Chamadas em paralelo com `async/await` | `data/StoreServidor.kt` | ✅ |
| Acompanhar threads no Logcat | filtro `HemareCoroutine` | ✅ |
| Botão de login só habilita com os campos preenchidos | `ui/telas/Entrada.kt` | ✅ teste de tela |
| Lista com `LazyColumn`, tela de detalhe e voltar | `ui/telas/Mutiroes.kt` | ✅ teste de tela |
| Tela "Sobre" com autores e e-mails | `ui/telas/Sobre.kt` (menu Lista e Início) | ✅ teste de tela |
| `@Preview` | `ui/Previas.kt`, mutirões e Sobre (todas as telas, menos Configuração) | ✅ cada uma é desenhada em um teste |
| Botão para voltar à Home na tela de configuração | `ConfiguracaoScreen.kt` | 🟡 |
| Trocar cores e tamanho de fonte | o app já tem tema claro/escuro, alto contraste e A−/A+ | ➖ identidade do Hemare mantida |

## Aula: Uso de API para persistência remota

| Requisito | Onde | Situação |
|---|---|---|
| Retrofit com `GET`, `POST`, `PUT`, `DELETE` | `data/api/HemareApiService.kt` | ✅ |
| OkHttp com log e tempos limite, fornecido pelo Hilt | `data/api/ApiHemare.kt` (`Rede`), `di/RedeModule.kt` | ✅ |
| DTOs e mappers para o domínio | `data/api/Dtos.kt` | ✅ |
| `RemoteDataSource` | `data/remote/MutiraoRemoteDataSource.kt` | ✅ |
| Repositório que usa a API | `data/repository/OfflineFirstMutiraoRepository.kt` | ✅ MockWebServer e emulador |
| Estados de carregando, erro e sucesso | ViewModels e telas | ✅ |
| Servidor para testar | `tools/servidor-demo/servidor.js` | ✅ |

## Aula: Login, auto-login, validações e testes

| Requisito | Onde | Situação |
|---|---|---|
| `LoginUseCase` e `RegisterUseCase` validam antes de chamar o repositório | `domain/usecase/AuthUseCases.kt` | ✅ |
| Token da API guardado e enviado no cabeçalho | `AuthRepositoryImpl`, `Rede` | ✅ |
| DataStore com a sessão, cifrada pelo Android Keystore | `data/session/SessaoLocal.kt` | ✅ teste no aparelho |
| Auto-login ao abrir o app | `AutoLoginUseCase`, `AuthViewModel` | ✅ |
| Sessão expira em 1 hora, mesmo com o app aberto | `SessaoUsuario.VALIDADE_MS` | ✅ com relógio de teste |
| Opção "Manter conectado": entra direto por até 30 dias, com a escolha salva | `SessaoUsuario.VALIDADE_LEMBRADA_MS`, `AutoLoginUseCase`, `Entrada.kt` | ✅ testes com relógio e teste de tela |
| Logout | `LogoutUseCase` | ✅ teste de tela |
| Cadastro leva ao login | `navigation/Navegacao.kt` | ✅ teste de tela |
| CRUD com validação no caso de uso | `domain/usecase/MutiraoUseCases.kt` | ✅ |
| `http://` só para desenvolvimento | `app/src/debug` (a versão de lançamento exige HTTPS) | ✅ |
| Testes de ViewModel e de tela com Compose | `MutiraoViewModelsTest`, `TelasNoAparelhoTest` | ✅ |

O token do servidor de demonstração é um código aleatório, e não um JWT de verdade.

## Aula: Persistência local e remota, Hilt e testes

| Requisito | Onde | Situação |
|---|---|---|
| Room com `@Entity`, `@Dao`, `@Database` e `Flow` | `data/local/room/MutiraoRoom.kt` | ✅ |
| `exportSchema = true` | `app/schemas/` | ✅ |
| `AutoMigration` (versão 1 → 2) | `BancoMutiroes` | ✅ `MigracaoRoomTest` |
| Funcionar sem conexão e sincronizar depois | `OfflineFirstMutiraoRepository` | ✅ |
| Hilt: `@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`, `@Module`, `@Provides`, `@Binds`, `@Singleton` | `HemareApp`, `MainActivity`, `di/` | ✅ |
| Testes com repositórios falsos e `runTest` | `app/src/test/.../fakes` | ✅ |
| Firestore como persistência remota | ver abaixo | 🔧 🟡 |

## Aula: Login e CRUD mestre-detalhe com Firestore

| Requisito | Onde | Situação |
|---|---|---|
| CRUD mestre-detalhe filtrado pelo usuário logado | Mutirões e Convidados | ✅ |
| Criar e atualizar pelo mesmo botão | `salvar()` nos ViewModels | ✅ |
| Marcar como concluído ("Já doou") | detalhe do mutirão | ✅ teste de tela |
| Excluir o mestre apaga os detalhes | Room em cascata; Firestore em lote | ✅ Room · 🟡 Firestore |
| `AppResult`, `AppError` e mapeamento de exceções | `core/`, `data/remote/Firebase.kt` | ✅ |
| Firebase Auth por e-mail e senha | `data/remote/Firebase.kt` | 🔧 🟡 nunca executado |
| Firestore com escuta em tempo real (`callbackFlow`) | `data/remote/FirestoreMutiraoRepository.kt` | 🔧 🟡 nunca executado |
| Regras de segurança e índices | `firestore.rules`, `firestore.indexes.json` | 🔧 publicar no console |

## Aula: Estruturas de repetição

O arquivo trata de algoritmos (`while`, `do-while`, `for` e laços aninhados) em exercícios de lógica. ➖ Não gera requisito para o aplicativo.

## De onde vêm os dados dos mutirões

O topo da tela mostra a fonte.

- **Com `app/google-services.json`:** Cloud Firestore.
- **Sem Firebase:** o aparelho (Room) é sempre quem a tela lê e grava. Se houver um servidor configurado, o app envia o que
  está pendente e depois traz a lista do servidor. Sem conexão, tudo continua funcionando e os itens aparecem como
  "⏳ Aguardando envio".

Regras da sincronização:

- acontece ao abrir as telas de mutirão e depois de cada alteração (não há sincronização com o app fechado);
- o que ainda não foi enviado nunca é sobrescrito pelo servidor;
- depois de enviado, o servidor manda: o que foi apagado nele some do aparelho;
- se duas pessoas editarem o mesmo item, vale o último envio.

Para testar pela API: rode `node tools/servidor-demo/servidor.js`, informe `http://10.0.2.2:3000` em Configuração,
**saia e entre de novo** com `doador@hemare.com` (é no login que o token é obtido). O servidor grava em
`tools/servidor-demo/dados-demo.json`; apague o arquivo para recomeçar.

## Ligar o Firebase (precisa ser feito por você)

1. Em console.firebase.google.com, crie um projeto e adicione um app Android com o pacote `com.example.hemaremobile`.
2. Baixe o `google-services.json` e coloque em `app/` (o arquivo está no `.gitignore`).
3. Em Authentication, habilite **E-mail/senha**.
4. Crie o banco **Firestore** e publique `firestore.rules` e os índices de `firestore.indexes.json`.
5. Compile de novo. Ao entrar no app, a conta é criada no Firebase Auth com o mesmo e-mail e senha; use só contas fictícias.

## O que não foi feito

- As telas antigas (agenda, hospital, administração etc.) continuam usando o `HemareStore` diretamente, sem um ViewModel por tela.
- Os demais dados do app continuam no SQLite (`BancoHemare`); o Room foi usado nos mutirões.
- O login continua sendo o do app; o Firebase Auth entra junto, e não no lugar dele.

## Testes

```
.\gradlew.bat :app:testDebugUnitTest --rerun
.\gradlew.bat --no-configuration-cache :app:connectedDebugAndroidTest
```

157 testes na JVM e 27 no emulador. O teste que envia ao servidor de demonstração é pulado se o servidor estiver
desligado. O segundo comando desinstala o app do emulador ao terminar.
