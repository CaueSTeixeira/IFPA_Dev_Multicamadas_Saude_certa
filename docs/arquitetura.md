# Arquitetura do SaúdeCerta

Os diagramas usam Mermaid: o GitHub, o IntelliJ e o VS Code (com extensão) os desenham a partir do texto.

## 1. Contexto (C4 nível 1)

```mermaid
flowchart LR
    rec([Recepcionista]) --> sis
    pro([Profissional de saúde]) --> sis
    adm([Administrador]) --> sis
    pac([Paciente]) -.->|portal: missão E3-4| sis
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
    participant B as AuditoriaService + banco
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

## 5. Transversais

| Preocupação | Solução | Onde |
|---|---|---|
| Autenticação | token JWT assinado (HS256), sem sessão no servidor | `seguranca`, ADR 0005 |
| Autorização | perfis (RBAC) por rota + regra de "profissional responsável" no domínio | `SecurityConfig`, `Atendimento`, ADR 0004 |
| Auditoria | evento publicado na requisição e gravado de forma assíncrona (`@Async`); trilha local ou no Serviço de Auditoria (REST, banco próprio) | `auditoria`, `servico-auditoria/`, ADR 0010 (substitui a 0003) e ADR 0011 |
| Comunicação entre serviços | REST + JSON, chave compartilhada `X-Api-Key`, timeouts curtos, 3 tentativas, 503 na consulta | `TrilhaRemota`, `ChaveDeApiFilter`, ADR 0011 |
| Erros | Problem Details (RFC 9457) em um único ponto | `TratadorDeErros` |
| Tempo | `Clock` injetado | `RelogioConfig` |
| Observação das camadas | AOP + filtro HTTP | `compartilhado.raiox`, `docs/raio-x.md` |

## 6. Como a arquitetura é protegida

`ArquiteturaTest` (ArchUnit) transforma as regras acima em testes. Importar a classe errada quebra o build e a mensagem diz qual regra e em qual linha.
