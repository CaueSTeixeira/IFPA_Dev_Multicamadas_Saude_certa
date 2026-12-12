# SaúdeCerta

Sistema de gestão de clínica usado como estudo de caso da disciplina **Desenvolvimento de Aplicações Multicamadas** (IFPA, 2026.2, turma da noite).

É uma aplicação completa e pequena: API REST em Java/Spring Boot, banco relacional e interface web, mais um Serviço de Auditoria separado e um componente reutilizável. Todas as missões da E3 (E3-1 a E3-6) e do Projeto Final (PF-1 a PF-3) estão implementadas nesta versão.

> Todas as pessoas, CPFs e registros clínicos dos dados de demonstração são fictícios. O projeto é material de aula e não deve ser usado com dados reais.

## Equipe

| Integrante | GitHub |
|---|---|
| Caue de Souza Teixeira | @CaueSTeixeira |
| Juan Pablo Mescouto da Silva | @JuanSilva078 |
| Herlei Cauã Pimentel da Silva | @hcps01 |
| Leonei Maciel Cardoso Júnior | @leoneimaciel |

## Por onde começar

1. **[docs/documentacao-final.md](docs/documentacao-final.md)** — documentação consolidada do Projeto Final: o que foi entregue, onde cada item do enunciado está, divergências com E1/E2 e lacunas.
2. **[ROTEIRO.md](ROTEIRO.md)** — como rodar no seu computador e o que explorar, passo a passo.
3. **[docs/arquitetura.md](docs/arquitetura.md)** — o mapa do sistema (C4, camadas, módulos).
4. **[MISSOES.md](MISSOES.md)** — enunciado original das missões.
5. **[docs/e3/entrega-e3-1-e3-2.md](docs/e3/entrega-e3-1-e3-2.md)** — registro da entrega das missões E3-1 a E3-3.

## Entregas e documentação

A E1 e a E2 já entregues são registros históricos no repositório do grupo (arquivos `docs/visao.md`, `docs/requisitos.md`, PDFs originais e diagramas de E2); o que mudou desde então está na seção 5 de `docs/documentacao-final.md`. A arquitetura, ADRs e matriz de rastreabilidade vigentes a partir da E3 são as versões únicas em `docs/`, baseadas no projeto do professor. Consulte a tag da E2 para a versão anterior desses documentos. Os diagramas vigentes estão em Mermaid em `docs/arquitetura.md`.

E3-1, E3-2 e E3-3: implementadas e validadas em GitHub Codespaces (suíte Maven aprovada e testes manuais sem erros, conforme confirmação do integrante responsável em 08/12/2026). Benchmark comparativo da E3-3 aprovado: ver [ADR 0009](docs/adr/0009-relatorios-agregacao.md). Registro da validação: [validacao-local.txt](docs/e3/validacao-local.txt).

**PF-2 (auditoria assíncrona):** implementada. A trilha de auditoria é gravada em outra thread, fora do caminho da requisição, com 3 tentativas e log de falhas. Decisão, medição com o Raio-X e riscos em [ADR 0010](docs/adr/0010-auditoria-assincrona.md). O modo síncrono antigo continua disponível com `saudecerta.auditoria.modo=sincrona`.

**PF-1 (serviço extraído):** implementada. A auditoria virou o **Serviço de Auditoria** ([`servico-auditoria/`](servico-auditoria/README.md)), com API REST e banco próprios. O monólito fala com ele por HTTP, com chave entre serviços. Decisão, custo/benefício e comportamento com o serviço fora do ar em [ADR 0011](docs/adr/0011-servico-de-auditoria.md).

**PF-3 (componente reutilizável):** implementada. A validação de CPF virou o componente versionado [`componentes/validador-cpf`](componentes/validador-cpf/README.md) (`br.edu.ifpa.componentes:validador-cpf:1.0.0`), publicado em `repositorio-maven/` dentro do projeto. O SaúdeCerta e o exemplo [`exemplos/cadastro-minimo`](exemplos/cadastro-minimo/README.md) dependem dele. Decisão em [ADR 0012](docs/adr/0012-componente-validador-cpf.md).

**E3-4 (portal do paciente):** implementada. O paciente vê as próprias consultas (futuras e passadas) e cancela uma futura com motivo, em "Minhas consultas". O `pacienteId` vem só do token: consulta de outro paciente responde 404, e o portal não traz dado clínico. Prova em `PortalDoPacienteTest`.

**E3-5 (conflito sob concorrência):** implementada. A agenda do profissional e a do paciente são travadas no banco (`SELECT ... FOR UPDATE`) antes da verificação de conflito. `ConflitoSemTravaTest` mostra o problema com duas threads e `ConflitoConcorrenteTest` mostra a correção. Comparação de soluções em [ADR 0013](docs/adr/0013-conflito-de-horario-concorrente.md).

**E3-6 (casos de uso sem banco):** implementada. `AgendaServiceTest` e `ProntuarioServiceTest` usam dublês em memória das portas e um `Clock` fixo, sem subir o Spring. A comparação de tempo com o `FluxoDaClinicaTest` está em [arquitetura.md](docs/arquitetura.md#hexagonal-módulos-agenda-e-prontuario).

## Rodar em uma linha

```
mvn spring-boot:run
```

Depois abra <http://localhost:8080>. Requisitos: JDK 17 ou mais novo e Maven (ou uma IDE que já traga o Maven). Detalhes e solução de problemas no roteiro.

Assim tudo roda em um processo, com a trilha de auditoria no banco do monólito.

## Rodar com o serviço de auditoria (dois processos)

Os dois processos precisam da **mesma** chave entre serviços, só por variável de ambiente (nunca no código). Use dois terminais PowerShell.

Terminal 1, o Serviço de Auditoria (porta 8081, banco próprio em `servico-auditoria/dados/`):

```powershell
cd servico-auditoria
$env:AUDITORIA_CHAVE_API = "troque-por-uma-chave-longa-e-aleatoria"
mvn spring-boot:run
```

Terminal 2, o monólito com o perfil `servicos` (porta 8080):

```powershell
$env:AUDITORIA_CHAVE_API = "troque-por-uma-chave-longa-e-aleatoria"
mvn spring-boot:run "-Dspring-boot.run.profiles=servicos"
```

Abra a tela "Auditoria" como `admin`: os registros vêm do serviço. Para ver a falha controlada, pare o terminal 1. As telas da clínica continuam funcionando, e a auditoria mostra "Serviço de auditoria indisponível".

Testes: `mvn test` na raiz (monólito, sem precisar do serviço) e `mvn test` em `servico-auditoria/`.

| Usuário | Perfil | O que enxerga |
|---|---|---|
| `recepcao` | Recepção | agenda, pacientes |
| `ana`, `rafael` | Profissional de saúde | atendimentos do dia, prontuário |
| `admin` | Administração | profissionais, auditoria e relatórios (sem acesso ao prontuário) |
| `joana` | Paciente | as próprias consultas (portal), com cancelamento das futuras |

Senha de todos: `saude123`.

## Tecnologias

Java 17+, Spring Boot 3.5 (Web, Data JPA, Validation, Security com JWT, AOP), H2 em memória (PostgreSQL opcional), springdoc-openapi, JUnit 5, AssertJ e ArchUnit. A interface é HTML, CSS e JavaScript puros, servidos pela própria aplicação, sem etapa de build.

## Onde está cada assunto da disciplina

| Assunto | Onde olhar |
|---|---|
| Camadas (apresentação, aplicação, persistência) | módulo `cadastro`; Raio-X no rodapé da interface |
| Arquitetura hexagonal (portas e adaptadores) | módulos `agenda` e `prontuario` |
| Padrões: Repository, Service, DTO, Facade, injeção de dependência | `*Repository`, `*Service`, `*Resposta`/`*Info`, `*Fachada` |
| API REST (recursos, verbos, códigos de status, Problem Details) | controllers, `TratadorDeErros`, `docs/api.http`, `/swagger-ui.html` |
| Atributos de qualidade: segurança, auditabilidade, testabilidade | `SecurityConfig`, módulo `auditoria`, `src/test` |
| Processamento assíncrono por eventos (`@Async`, `@EventListener`) | `auditoria.aplicacao.AuditoriaAssincrona`, `OuvinteDeAuditoria`, ADR 0010 |
| Arquitetura baseada em serviços (serviço extraído, REST entre serviços) | `servico-auditoria/`, `auditoria.cliente.TrilhaRemota`, ADR 0011 |
| Componente reutilizável, versionado e usado por dois projetos | `componentes/validador-cpf`, `exemplos/cadastro-minimo`, ADR 0012 |
| Casos de uso testados sem banco, com dublês das portas | `AgendaServiceTest`, `ProntuarioServiceTest` |
| Concorrência e bloqueio pessimista | `TravaPessimista`, `ConflitoConcorrenteTest`, ADR 0013 |
| Decisões e tradeoffs | `docs/adr/` |
| Documentação final em PDF (gerada dos `.md`: `node docs/pdf/gerar-pdf.mjs`) | `docs/SaudeCerta-Documentacao-Final.pdf` |
| Rastreabilidade requisito → decisão → componente → teste | `docs/rastreabilidade.md` |
| Arquitetura verificada por teste | `ArquiteturaTest` (ArchUnit) |
| Base para serviços e reutilização (Projeto Final) | pacotes `api` de cada módulo; missões PF |

## Estrutura

```
src/main/java/br/edu/ifpa/saudecerta/
  cadastro/      pacientes, profissionais, especialidades   (camadas)
  agenda/        consultas                                  (hexagonal)
  prontuario/    atendimentos, prescrições e histórico clínico           (hexagonal)
  auditoria/     trilha de quem fez o quê
  seguranca/     login, token JWT, perfis de acesso
  painel/        resumo do dia e relatórios (só leitura, compõe outros módulos)
  compartilhado/ erros da API, relógio e Raio-X
  demo/          dados de demonstração
src/main/resources/static/   interface web
servico-auditoria/           Serviço de Auditoria: projeto Maven separado, API e banco próprios (PF-1)
componentes/validador-cpf/   componente reutilizável de CPF (PF-3)
exemplos/cadastro-minimo/    segundo projeto que usa o componente
repositorio-maven/           versões publicadas dos componentes (ADR 0012)
src/test/java/               testes de domínio, de casos de uso (dublês em memória), de arquitetura e de integração
docs/                        arquitetura, ADRs, rastreabilidade, requisições prontas
```
