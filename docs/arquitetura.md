# Arquitetura do SaúdeCerta

Os diagramas usam Mermaid: o GitHub, o IntelliJ e o VS Code (com extensão) os desenham a partir do texto.

## 1. Contexto (C4 nível 1)

```mermaid
flowchart LR
    rec([Recepcionista]) --> sis
    pro([Profissional de saúde]) --> sis
    adm([Administrador]) --> sis
    pac([Paciente]) -->|vê e cancela as próprias consultas| sis
    sis[[SaúdeCerta<br/>agenda, atendimento, prontuário, prescrições e relatórios]]
```

Não há sistemas externos nesta versão. Faturamento, laboratórios e telemedicina estão fora do escopo e são pontos de extensão.

## 2. Contêineres (C4 nível 2)

```mermaid
flowchart LR
    nav[Navegador<br/>HTML, CSS, JavaScript] -->|HTTPS + JSON<br/>token JWT| api[Monólito SaúdeCerta<br/>Spring Boot, porta 8080<br/>API REST + interface]
    api -->|JDBC| bd[(Banco do monólito<br/>H2 em memória ou PostgreSQL)]
    api -->|REST + JSON<br/>X-Api-Key<br/>POST e GET /api/registros| aud[Serviço de Auditoria<br/>Spring Boot, porta 8081]
    aud -->|JDBC| bdaud[(Banco da auditoria<br/>H2 em arquivo ou PostgreSQL)]
```

O monólito serve a interface e a API de negócio. A interface é um cliente da API como qualquer outro: tudo o que ela faz pode ser feito pelo Swagger ou pelo arquivo `docs/api.http`.

Desde a PF-1, a trilha de auditoria pode morar em um **segundo contêiner**, o Serviço de Auditoria (`servico-auditoria/`), com banco próprio ([ADR 0011](adr/0011-servico-de-auditoria.md)). O navegador nunca fala com ele: o monólito envia os registros e repassa as consultas do ADMIN. Com o perfil `servicos` são dois processos e dois bancos. Sem o perfil (padrão), a trilha fica numa tabela do próprio monólito e tudo roda em um processo, como antes.

## 3. Componentes: os módulos (C4 nível 3)

```mermaid
flowchart TB
    painel --> agenda
    painel --> cadastro
    prontuario --> agenda
    prontuario --> cadastro
    prontuario --> auditoria
    agenda --> cadastro
    agenda --> auditoria
    cadastro --> auditoria
    seguranca --> auditoria
```

Regras do **monólito modular** (ADR 0001):

- cada pacote de primeiro nível é um módulo;
- um módulo só usa o pacote `api` do outro (`CadastroFachada`, `AgendaFachada`, `Auditoria`, `UsuarioLogado`);
- não há chave estrangeira JPA entre módulos — a agenda guarda `pacienteId`, não um `Paciente`;
- não há dependência circular.

Essas regras existem para que um módulo possa virar serviço sem reescrever os outros (missão PF-1).

## 4. Dentro de um módulo: dois estilos

### Camadas (módulo `cadastro`)

```mermaid
flowchart TB
    web[web<br/>PacienteController, DTOs] --> aplicacao[aplicacao<br/>PacienteService] --> persistencia[persistencia<br/>PacienteRepository] --> bd[(banco)]
    aplicacao --> modelo[modelo<br/>Paciente - entidade JPA]
    persistencia --> modelo
```

A entidade JPA é o próprio modelo. Simples e suficiente para cadastro.

### Hexagonal (módulos `agenda` e `prontuario`)

```mermaid
flowchart LR
    subgraph entrada [adaptador de entrada]
        ctl[AgendaController]
    end
    subgraph nucleo [núcleo]
        svc[AgendaService<br/>casos de uso]
        dom[Consulta<br/>domínio puro]
        porta{{ConsultaRepositorio<br/>porta de saída}}
        svc --> dom
        svc --> porta
    end
    subgraph saida [adaptador de saída]
        jpa[ConsultaRepositorioJpa<br/>+ ConsultaJpa]
    end
    ctl --> svc
    jpa -. implementa .-> porta
    jpa --> bd[(banco)]
```

As setas de dependência apontam para dentro. `Consulta` não importa Spring nem JPA, por isso seus testes rodam em milissegundos. O custo é o mapeamento `Consulta ⇄ ConsultaJpa`. A comparação entre os dois estilos está na ADR 0002.

**Casos de uso testados sem banco (E3-6).** Como os serviços recebem tudo pelo construtor (injeção de dependências), o teste pode trocar cada adaptador de saída por um **dublê em memória** que implementa a mesma porta: `ConsultaRepositorioEmMemoria`, `AtendimentosEmMemoria`, `AgendaEmMemoria` (no lugar da `AgendaFachada`), `CadastroEmMemoria` e `AuditoriaEmMemoria`, além de um `Clock` fixo. `AgendaServiceTest` (7 testes) e `ProntuarioServiceTest` (5 testes) criam o serviço com `new`, sem Spring, sem JPA e sem H2.

| Medição (`mvn test`, 12/12/2026) | Testes | Tempo da classe | Por teste |
|---|---|---|---|
| `AgendaServiceTest` + `ProntuarioServiceTest` (sem Spring) | 12 | 0,16 s | ~0,01 s |
| `FluxoDaClinicaTest` (Spring + H2 + HTTP) | 8 | 3,7 s | ~0,46 s |

O tempo do `FluxoDaClinicaTest` ainda **não inclui** subir o contexto do Spring, que os testes de integração dividem entre si e que responde pela maior parte dos ~29 s do `mvn test`. A diferença vem do que cada teste atravessa: o teste de caso de uso exercita só o núcleo hexagonal (aplicação + domínio) e fica na base da pirâmide de testes, rápido e preciso para apontar a regra quebrada. O teste de ponta a ponta passa por todas as camadas (filtro de segurança, controller, JSON, transação, JPA, banco) e prova que os adaptadores reais estão ligados, mas é lento e, quando falha, não diz em qual camada. Os dois são necessários: os dublês não testam o SQL nem o bloqueio do banco, e por isso o conflito sob concorrência é testado com o banco real (ADR 0013).

### Incrementos E3-1, E3-2 e E3-3

A remarcação usa o mesmo agregado `Consulta` e o adaptador de persistência existente (ADR 0007). A prescrição fica em `prontuario/dominio/Prescricao`, com porta `PrescricaoRepositorio` e adaptador `PrescricaoRepositorioJpa` (ADR 0008). `ProntuarioService` orquestra emissão, leitura, histórico e auditoria; não há acesso direto à persistência de outros módulos.

O painel de relatórios usa `AgendaFachada.contarNoPeriodo` e `CadastroFachada.profissionais`. A agenda agrega por profissional e situação com JPQL `GROUP BY`, através de sua porta de saída. O domínio do painel valida o período e consolida os totais por situação, profissional e especialidade. Não há tabela de relatórios nem acesso direto à persistência da agenda pelo painel (ADR 0009, escolha confirmada por benchmark em H2).

### Incremento PF-2: auditoria assíncrona

Os módulos continuam chamando a porta `Auditoria`. A implementação padrão (`AuditoriaAssincrona`) só publica um evento interno, `AuditoriaSolicitada`, e a requisição segue. O `OuvinteDeAuditoria` (`@Async`) grava o registro em uma thread própria, com fila limitada, 3 tentativas e log de falhas (ADR 0010).

```mermaid
sequenceDiagram
    participant R as Requisição (ex.: ProntuarioService)
    participant A as AuditoriaAssincrona
    participant F as Fila "auditoria-"
    participant O as OuvinteDeAuditoria
    participant B as TrilhaDeAuditoria (local ou remota)
    R->>A: registrar(evento)
    A->>F: publica AuditoriaSolicitada (evento + instante)
    A-->>R: retorna na hora
    Note over R: a resposta HTTP não espera a gravação
    F->>O: entrega o evento (outra thread)
    O->>B: gravar (até 3 tentativas)
    alt falhou 3 vezes
        O->>O: log saudecerta.auditoria.nao-gravada
    end
```

O modo antigo continua disponível com `saudecerta.auditoria.modo=sincrona` (`AuditoriaSincrona`), para comparar no Raio-X.

### Incremento PF-1: serviço de auditoria

Onde a trilha fica é uma **porta de saída**, `TrilhaDeAuditoria`, com dois adaptadores escolhidos por `saudecerta.auditoria.destino` (ADR 0011):

```mermaid
flowchart LR
    ouv[OuvinteDeAuditoria<br/>AuditoriaSincrona] --> porta{{TrilhaDeAuditoria<br/>porta de saída}}
    ctl[AuditoriaController<br/>GET /api/auditoria] --> porta
    local[TrilhaLocal<br/>destino=local, padrão] -. implementa .-> porta
    remota[TrilhaRemota<br/>destino=remoto, perfil servicos] -. implementa .-> porta
    local --> bd[(tabela no banco do monólito)]
    remota -->|HTTP, timeout 1 s / 2 s, X-Api-Key| svc[Serviço de Auditoria]
```

Serviço fora do ar: a gravação falha rápido, e o ouvinte tenta 3 vezes antes de mandar o evento para o log `saudecerta.auditoria.nao-gravada`. A consulta da trilha responde 503. A requisição do usuário não é afetada, porque a gravação é assíncrona.

### Incremento PF-3: componente reutilizável

A validação de CPF saiu do módulo `cadastro` e virou um componente com versão própria, publicado em um repositório Maven dentro do projeto (ADR 0012). Dois projetos dependem da mesma versão publicada:

```mermaid
flowchart LR
    comp[componentes/validador-cpf<br/>Cpf + @CpfValido<br/>Java puro] -->|mvn deploy| repo[(repositorio-maven/<br/>validador-cpf 1.0.0)]
    repo -->|dependência 1.0.0| mono[Monólito SaúdeCerta<br/>PacienteService, PacienteResposta]
    repo -->|dependência 1.0.0| ex[exemplos/cadastro-minimo<br/>sem Spring]
```

### Incremento E3-4: portal do paciente

`PortalController` e `PortalDoPacienteService` ficam no módulo `agenda`, dono das consultas. Nenhuma rota do portal recebe o número do paciente: ele vem do token (`UsuarioLogado.pacienteId()`). Consulta de outro paciente responde 404, a mesma resposta de uma consulta que não existe. A resposta (`ConsultaDoPortal`) não tem campos clínicos.

### Incremento E3-5: conflito de horário sob concorrência

`AgendaService` passou a chamar uma nova porta de saída, `TravaDaAgenda`, antes de verificar o conflito. O adaptador `TravaPessimista` faz `SELECT ... FOR UPDATE` em uma linha por agenda (profissional e paciente) da tabela `agenda_trava`, que pertence ao próprio módulo (ADR 0013):

```mermaid
sequenceDiagram
    participant A as Recepção A
    participant B as Recepção B
    participant S as AgendaService
    participant T as agenda_trava
    A->>S: agendar Dra. Ana 09:00
    S->>T: FOR UPDATE profissional:1
    B->>S: agendar Dra. Ana 09:00
    S->>T: FOR UPDATE profissional:1 (espera)
    S-->>A: 201 (grava e faz commit, libera a trava)
    T-->>S: trava liberada para B
    S-->>B: 409 "já tem consulta nesse horário"
```

## 5. Transversais

| Preocupação | Solução | Onde |
|---|---|---|
| Autenticação | token JWT assinado (HS256), sem sessão no servidor | `seguranca`, ADR 0005 |
| Autorização | perfis (RBAC) por rota + regra de "profissional responsável" no domínio | `SecurityConfig`, `Atendimento`, ADR 0004 |
| Auditoria | evento publicado na requisição e gravado de forma assíncrona (`@Async`); trilha local ou no Serviço de Auditoria (REST, banco próprio) | `auditoria`, `servico-auditoria/`, ADR 0010 (substitui a 0003) e ADR 0011 |
| Comunicação entre serviços | REST + JSON, chave compartilhada `X-Api-Key`, timeouts curtos, 3 tentativas, 503 na consulta | `TrilhaRemota`, `ChaveDeApiFilter`, ADR 0011 |
| Concorrência na agenda | bloqueio pessimista (`SELECT ... FOR UPDATE`) por agenda de profissional e de paciente, em tabela própria; espera longa vira 409 | `TravaPessimista`, ADR 0013 |
| Erros | Problem Details (RFC 9457) em um único ponto | `TratadorDeErros` |
| Tempo | `Clock` injetado | `RelogioConfig` |
| Observação das camadas | AOP + filtro HTTP | `compartilhado.raiox`, `docs/raio-x.md` |

## 6. Como a arquitetura é protegida

`ArquiteturaTest` (ArchUnit) transforma as regras acima em testes. Importar a classe errada quebra o build e a mensagem diz qual regra e em qual linha.

## 7. Divergências entre E1/E2 e o sistema entregue

A partir da E3 a referência passou a ser o projeto-base do professor (`MISSOES.md` e suas ADRs). Itens da E1/E2 que não cabiam nele ou no prazo foram ajustados ou deixados de fora, e cada caso fica registrado aqui.

| E1/E2 dizia | O sistema entregue | Por quê |
|---|---|---|
| Interface em React (SPA) | SPA em JavaScript puro (módulos ES), servida pelo próprio Spring | vem do projeto-base; dispensa build de front-end e mantém o "rodar em uma linha" (RNF02) |
| Perfil `MEDICO` | perfil `PROFISSIONAL` | o projeto-base atende profissionais de saúde em geral |
| Sessão no servidor | token JWT, sem estado | ADR 0005 |
| ADMIN lê prontuário; médico com vínculo (RN10) | só o profissional lê e altera o prontuário; alterar exige ser o responsável pelo atendimento | ADR 0004: menor privilégio (LGPD); ADMIN fica com auditoria e relatórios |
| Paciente lê o próprio prontuário (RN12) | o portal mostra as **consultas** do paciente, sem conteúdo clínico | escopo da missão E3-4; ler o prontuário pelo portal exigiria auditar e filtrar o conteúdo, o que fica como evolução |
| CPF não é chave; alerta de duplicidade liberável (RN01) | CPF único, recusado se repetido (409) | regra do projeto-base; mais simples e evita duplicidade de cadastro |
| Convênio obrigatório (RN09) | não há campo convênio; e-mail opcional e alertas clínicos | faturamento e convênios estavam fora do escopo da E1, e o projeto-base não tem esse campo |
| Tipos de consulta de 40 e 20 min (RN03) e disponibilidade por profissional (RF04) | duração única de 30 min e grade da clínica (07h às 19h, sem domingo) | regra do projeto-base; a verificação de conflito é por intervalo e já suportaria durações diferentes |
| Antecedência mínima de 24 h para cancelar e remarcar (RN05) | cancelar e remarcar exigem consulta ainda não iniciada (agendada ou aguardando); o novo horário precisa ser futuro; no portal, o paciente só cancela consulta futura | prioridade ao enunciado das missões; registrado na rastreabilidade |
| Adendo em atendimento finalizado (RF09) | não implementado; o atendimento finalizado é imutável | o somente-anexação (RN06) está garantido; o adendo fica como evolução |
| Solicitação de exames (RF15) | não implementada | opcional na missão E3-2 |
| Auditoria de tentativas negadas (RF12) | prescrições negadas são auditadas; o 403 das rotas não é | escolha da equipe no PF-2 (ADR 0010) |
| Gerência de usuários pelo ADMIN (RF13) | usuários de demonstração criados na inicialização | fora das missões |
| Healthcheck com Actuator e backup diário (RNF06, RNF09 da E1) | não implementados | lacunas conhecidas (seção 8) |
| Numeração RF01 a RF17 da E1 | numeração RF01 a RF18 do projeto-base | a matriz de rastreabilidade registra a correspondência |


## 8. Lacunas conhecidas

- **Desempenho (RNF06):** medido manualmente com o Raio-X, sem teste automatizado de carga.
- **Disponibilidade (RNF07):** a auditoria pode cair sem parar a clínica, mas o monólito é um processo só. O H2 em memória perde os dados ao reiniciar. O perfil `postgres` existe, mas não foi exercitado nesta entrega porque o computador da equipe não tem Docker.
- **Chave entre serviços:** uma chave compartilhada (`X-Api-Key`) por variável de ambiente. Para produção, o caminho seria um token de serviço com expiração ou mTLS (ADR 0011).
- **Auditoria em memória:** se o processo morrer com eventos na fila, eles se perdem. A ADR 0010 mede essa janela, e uma fila persistente seria a evolução.


## 9. Roteiro de demonstração para a defesa

Dois terminais PowerShell na raiz do projeto, com a **mesma** chave entre serviços nos dois (a chave não aparece na tela projetada).

Terminal 1, o Serviço de Auditoria:

```powershell
cd servico-auditoria
$env:AUDITORIA_CHAVE_API = "<chave-longa-e-aleatoria>"
mvn spring-boot:run
```

Terminal 2, o monólito com o perfil `servicos`:

```powershell
$env:AUDITORIA_CHAVE_API = "<chave-longa-e-aleatoria>"
mvn spring-boot:run "-Dspring-boot.run.profiles=servicos"
```

1. **Camadas e auditoria assíncrona (PF-2):** em <http://localhost:8080>, entrar como `ana` e abrir o prontuário de um paciente. O Raio-X no rodapé mostra as camadas percorridas.
2. **Serviço extraído (PF-1):** entrar como `admin`. A tela Auditoria mostra o registro da leitura, vindo do Serviço de Auditoria.
3. **Falha controlada (ADR 0011):** parar o terminal 1. Como `ana`, o prontuário continua abrindo; como `admin`, a Auditoria mostra "Serviço de auditoria indisponível" (503).
4. **Portal do paciente (E3-4):** entrar como `joana` e mostrar "Minhas consultas" com o cancelamento de uma consulta futura.
5. **Concorrência (E3-5) e componente (PF-3):** `mvn -q test "-Dtest=ConflitoSemTravaTest,ConflitoConcorrenteTest"` e `cd exemplos/cadastro-minimo; mvn test`.

Plano B, se o segundo processo falhar na sala: `mvn spring-boot:run` (um processo, auditoria local) e os passos 1, 2, 4 e 5.
