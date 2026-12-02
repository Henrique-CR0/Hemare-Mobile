# Contas de demonstração do Hemare Mobile

Todas as contas são **fictícias** e vêm dos dados de exemplo do app (`app/src/main/java/com/example/hemaremobile/data/Seed.kt`).
Nenhuma pertence a uma pessoa real. Use-as só para testar e apresentar.

## Contas principais

| Perfil | E-mail | Senha | O que mostra |
|---|---|---|---|
| **Doador** | `doador@hemare.com` | `doador123` | Maria Doadora: agenda, conquistas, carteirinha e mutirões |
| **Hospital aprovado** | `hospital@hemare.com` | `hospital123` | Hospital das Clínicas (exemplo): estoque, pedidos, agenda e campanhas |
| **Hospital em análise** | `pendente@hemare.com` | `hospital123` | Conta aguardando aprovação do administrador |
| **Administrador** | `admin@hemare.com` | `admin1234` | Aprova hospitais e confere a cadeia de confiança |

## Hospitais

| Nome | E-mail | Senha | Cidade | Situação |
|---|---|---|---|---|
| Hospital das Clínicas (exemplo) | `hospital@hemare.com` | `hospital123` | Recife/PE | Aprovado |
| Hemocentro Paulista (exemplo) | `hemocentro.sp@hemare.com` | `hospital123` | São Paulo/SP | Aprovado |
| Santa Casa de Belo Horizonte (exemplo) | `santacasa.bh@hemare.com` | `hospital123` | Belo Horizonte/MG | Aprovado |
| Hospital Aguardando Aprovação (exemplo) | `pendente@hemare.com` | `hospital123` | Curitiba/PR | Em análise |

## Doadores

A senha de `doador@hemare.com` é `doador123`. Todos os outros doadores usam `exemplo123`.

| Nome | E-mail | Tipo | Cidade | Visibilidade | Última doação* |
|---|---|---|---|---|---|
| Maria Doadora | `doador@hemare.com` | O+ | Recife/PE | Identificado | há 100 dias |
| Ana Paula Ferreira | `ana@exemplo.com` | A+ | Recife/PE | Identificado | há 30 dias |
| Bruno Lima | `bruno@exemplo.com` | O- | Recife/PE | Identificado | há 75 dias |
| Carla Souza | `carla@exemplo.com` | B+ | Recife/PE | **Anônimo** | há 20 dias |
| Diego Alves | `diego@exemplo.com` | AB+ | São Paulo/SP | Identificado | há 45 dias |
| Eduarda Rocha | `eduarda@exemplo.com` | O- | São Paulo/SP | Identificado | há 10 dias |
| Fábio Mendes | `fabio@exemplo.com` | B- | São Paulo/SP | **Anônimo** | há 95 dias |
| Gabriela Nunes | `gabriela@exemplo.com` | A- | Belo Horizonte/MG | Identificado | há 70 dias |
| Hugo Barros | `hugo@exemplo.com` | AB- | Belo Horizonte/MG | **Anônimo** | há 15 dias |
| Irene Castro | `irene@exemplo.com` | O+ | Belo Horizonte/MG | Identificado | há 130 dias |
| João Dourado | `joao@exemplo.com` | Rh nulo (sangue raro) | Recife/PE | Identificado | há 300 dias |

\* Contada a partir do dia em que o banco do app é criado. Os intervalos mínimos são de 60 dias para homens e 90 para mulheres.

## Códigos usados nas telas

| Código | Para quê |
|---|---|
| `HEMARE26` | Convite da Maria (campo "Código de convite" no cadastro) |
| `DEMO2026` | Campanha de reposição do Hospital das Clínicas |
| `RAROJOAO` | Código do doador de sangue raro (João) |

## Servidor de demonstração

Só para `tools/servidor-demo/servidor.js` (`node tools/servidor-demo/servidor.js`, no emulador `http://10.0.2.2:3000`):

| E-mail | Senha |
|---|---|
| `doador@hemare.com` | `doador123` |
| `demo@hemare.com` | `demo12345` (existe só no servidor, para testar a conexão) |

A sincronização dos mutirões com o servidor só funciona com `doador@hemare.com`.

## Dicas

- **Voltar aos dados originais:** nas configurações do aparelho, Apps → Hemare Mobile → Armazenamento → Limpar dados.
  Isso apaga contas criadas, agendamentos e mutirões.
- **Sessão:** na tela de login, a opção **Manter conectado neste aparelho** vem marcada. Com ela, o app entra direto nas próximas
  aberturas por até 30 dias (a validade é renovada a cada abertura). Sem ela, o login vale por 1 hora. A escolha fica salva no
  aparelho, e **Sair** encerra a sessão. Em celular de outra pessoa, desmarque a opção.
- **Senha errada várias vezes:** o app faz esperar um pouco antes de aceitar nova tentativa.
- **Nunca use senhas suas** nestas contas, e não cadastre dados pessoais reais durante os testes.
