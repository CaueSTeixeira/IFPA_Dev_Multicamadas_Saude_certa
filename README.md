# SaúdeCerta

Sistema web de gestão de clínica: cadastro de pacientes e profissionais, agenda sem conflito de horário, prontuário eletrônico somente-anexação, prescrições, relatórios, portal do paciente e trilha de auditoria de todo acesso a dados clínicos.

É o estudo de caso da disciplina **TEADS0347, Desenvolvimento de Aplicações Multicamadas** (IFPA, Tecnologia em Análise e Desenvolvimento de Sistemas, 2026.2, turma da noite, prof. Márcio Goes do Nascimento).

> Todas as pessoas, CPFs e registros clínicos dos dados de demonstração são fictícios. O projeto é material de aula e não deve ser usado com dados reais.

## Equipe

| Integrante | GitHub |
|---|---|
| Caue de Souza Teixeira | @CaueSTeixeira |
| Juan Pablo Mescouto da Silva | @JuanSilva078 |
| Herlei Cauã Pimentel da Silva | @hcps01 |
| Leonei Maciel Cardoso Júnior | @leoneimaciel |

## Situação das entregas

| Entrega | Situação | Onde ver |
|---|---|---|
| E1: visão e requisitos | entregue (registro histórico) | `docs/visao.md`, `docs/requisitos.md`, `docs/E1_Visao_e_Requisitos.pdf` |
| E2: projeto arquitetural | entregue (registro histórico) | `docs/E2_Projeto_Arquitetural.pdf`, `docs/diagramas/` |
| E3-1: remarcação de consulta | implementada | [ADR 0007](docs/adr/0007-remarcacao-identidade.md) |
| E3-2: prescrições | implementada | [ADR 0008](docs/adr/0008-prescricao-persistencia.md) |
| E3-3: relatórios | implementada | [ADR 0009](docs/adr/0009-relatorios-agregacao.md) |
| E3-4: portal do paciente | implementada | `PortalDoPacienteTest` |
| E3-5: conflito de horário sob concorrência | implementada | [ADR 0013](docs/adr/0013-conflito-de-horario-concorrente.md) |
| E3-6: casos de uso testados sem banco | implementada | `AgendaServiceTest`, `ProntuarioServiceTest` |
| PF-1: serviço extraído com API própria | implementada | [`servico-auditoria/`](servico-auditoria/README.md), [ADR 0011](docs/adr/0011-servico-de-auditoria.md) |
| PF-2: auditoria assíncrona | implementada | [ADR 0010](docs/adr/0010-auditoria-assincrona.md) |
| PF-3: componente reutilizável | implementada | [`componentes/validador-cpf`](componentes/validador-cpf/README.md), [ADR 0012](docs/adr/0012-componente-validador-cpf.md) |
| PF: documentação consolidada | pronta | [documentacao-final.md](docs/documentacao-final.md) e o [PDF](docs/SaudeCerta-Documentacao-Final.pdf) |
| PF: apresentação e defesa | pronta | [slides](docs/apresentacao/slides.html) e [roteiro da defesa](docs/apresentacao/roteiro-da-defesa.md) |

Os documentos da E1 e da E2 ficam como foram entregues. O que mudou desde então, e por quê, está na seção 5 da [documentação final](docs/documentacao-final.md).

## Como rodar

Requisitos: **JDK 17 ou mais novo** e **Maven** (ou uma IDE que já traga o Maven). Não precisa instalar banco nem Node.

```powershell
mvn spring-boot:run
```

Abra <http://localhost:8080> e entre com um usuário de demonstração. A senha de todos é `saude123`.

| Usuário | Perfil | O que enxerga |
|---|---|---|
| `recepcao` | Recepção | agenda e pacientes |
| `ana`, `rafael` | Profissional de saúde | atendimentos do dia e prontuário |
| `admin` | Administração | profissionais, auditoria e relatórios (sem acesso ao prontuário) |
| `joana` | Paciente | as próprias consultas, com cancelamento das futuras |

Assim tudo roda em um processo só: o banco H2 fica em memória (os dados voltam ao estado inicial a cada reinício) e a trilha de auditoria fica numa tabela do próprio monólito. Outras formas de explorar o sistema:
- `/swagger-ui.html`: a documentação interativa da API;
- `docs/api.http`: requisições prontas para o IntelliJ ou o VS Code;
- [ROTEIRO.md](ROTEIRO.md): o passo a passo de exploração e a solução de problemas.

### Com o Serviço de Auditoria (dois processos)

Os dois processos precisam da **mesma** chave entre serviços. Ela é passada só por variável de ambiente e nunca entra no código. Use dois terminais PowerShell abertos na raiz do projeto.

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

Na tela "Auditoria", como `admin`, os registros vêm do serviço. Para ver a falha controlada, pare o terminal 1: as telas da clínica continuam funcionando, e a auditoria mostra "Serviço de auditoria indisponível".

## Testes

São quatro projetos Maven, cada um com seus testes:

| Projeto | Comando | Testes |
|---|---|---|
| Monólito | `mvn test` | 94 (3 são medições opcionais, ligadas com `-Dsaudecerta.benchmark=true`) |
| Serviço de Auditoria | `cd servico-auditoria; mvn test` | 5 |
| Componente validador de CPF | `cd componentes/validador-cpf; mvn test` | 6 |
| Exemplo que usa o componente | `cd exemplos/cadastro-minimo; mvn test` | 3 |

Os testes do monólito cobrem quatro níveis:
- **domínio puro**, que roda em milissegundos;
- **casos de uso** com dublês em memória e relógio fixo, sem subir o Spring;
- **integração** de ponta a ponta (Spring, H2 e HTTP), incluindo duas threads disputando o mesmo horário;
- **regras de arquitetura** com ArchUnit: importar a classe errada quebra o build.

## Arquitetura em resumo

```mermaid
flowchart LR
    nav[Navegador] -->|HTTPS + JSON, token JWT| mono[Monólito SaúdeCerta<br/>porta 8080]
    mono --> bd[(Banco do monólito)]
    mono -->|REST + X-Api-Key| aud[Serviço de Auditoria<br/>porta 8081]
    aud --> bdaud[(Banco da auditoria)]
```

- **Monólito modular** (ADR 0001): cada módulo só usa o pacote `api` do outro, e não há chave estrangeira entre módulos.
- **Hexagonal onde há regra** (ADR 0002): agenda e prontuário têm domínio puro, portas e adaptadores. O cadastro usa camadas simples.
- **Auditoria assíncrona** (ADR 0010): a requisição publica um evento, e outra thread grava a trilha, com 3 tentativas.
- **Serviço extraído** (ADR 0011): a trilha pode morar no Serviço de Auditoria, que tem API e banco próprios.
- **Bloqueio pessimista por agenda** (ADR 0013): garante a regra de conflito mesmo com pedidos simultâneos.
- **Segurança** (ADRs 0004 e 0005): token JWT, perfis por rota e a regra de "profissional responsável" no domínio.

O mapa completo (C4, sequências e transversais) está em [docs/arquitetura.md](docs/arquitetura.md).

## Estrutura do repositório

```
src/main/java/br/edu/ifpa/saudecerta/
  cadastro/      pacientes, profissionais, especialidades             (camadas)
  agenda/        consultas, conflito de horário, portal do paciente   (hexagonal)
  prontuario/    atendimentos, prescrições e histórico clínico        (hexagonal)
  auditoria/     trilha de quem fez o quê (local ou no serviço)
  seguranca/     login, token JWT, perfis de acesso
  painel/        resumo do dia e relatórios (só leitura)
  compartilhado/ erros da API, relógio e Raio-X
  demo/          dados de demonstração
src/main/resources/static/   interface web (HTML, CSS e JavaScript, sem build)
src/test/java/               testes de domínio, de casos de uso, de integração e de arquitetura
servico-auditoria/           Serviço de Auditoria: projeto Maven separado, API e banco próprios
componentes/validador-cpf/   componente reutilizável de CPF, versão 1.0.0
exemplos/cadastro-minimo/    segundo projeto que usa o componente (sem Spring)
repositorio-maven/           versões publicadas dos componentes
docs/                        documentação, ADRs, rastreabilidade, PDF e apresentação
```

## Documentação

| Documento | Conteúdo |
|---|---|
| [docs/documentacao-final.md](docs/documentacao-final.md) | documento vigente do Projeto Final: o que foi entregue, atendimento ao enunciado, divergências com E1/E2 e lacunas |
| [docs/SaudeCerta-Documentacao-Final.pdf](docs/SaudeCerta-Documentacao-Final.pdf) | o mesmo conteúdo em PDF, com arquitetura, rastreabilidade e ADRs; gerado com `node docs/pdf/gerar-pdf.mjs` |
| [docs/arquitetura.md](docs/arquitetura.md) | C4 (contexto, contêineres, componentes), estilos internos e incrementos |
| [docs/rastreabilidade.md](docs/rastreabilidade.md) | requisito → decisão → componente → teste |
| [docs/adr/](docs/adr/) | as 13 decisões de arquitetura, com alternativas e custo/benefício |
| [docs/raio-x.md](docs/raio-x.md) | a ferramenta que mostra por quais camadas cada requisição passa |
| [docs/apresentacao/](docs/apresentacao/) | slides e roteiro da defesa |
| [ROTEIRO.md](ROTEIRO.md) | passo a passo para rodar e explorar |
| [MISSOES.md](MISSOES.md) | enunciado original das missões |

Os diagramas são escritos em Mermaid dentro dos próprios arquivos Markdown, então mudam junto com o código no mesmo commit.

## Onde está cada assunto da disciplina

| Assunto | Onde olhar |
|---|---|
| Camadas (apresentação, aplicação, persistência) | módulo `cadastro`; Raio-X no rodapé da interface |
| Arquitetura hexagonal (portas e adaptadores) | módulos `agenda` e `prontuario` |
| Padrões: Repository, Service, DTO, Facade | `*Repository` (cadastro) e `*Repositorio` (portas), `*Service`, `*Resposta`/`*Info`, `*Fachada` |
| Injeção de dependências | construtores em todo o código; `TrilhaLocal`/`TrilhaRemota` trocadas por configuração; dublês nos testes |
| API REST (recursos, verbos, códigos de status, Problem Details) | controllers, `TratadorDeErros`, `docs/api.http`, `/swagger-ui.html` |
| Segurança e controle de acesso | `SecurityConfig`, `Atendimento.exigirResponsavel`, portal com ID vindo do token |
| Processamento assíncrono por eventos | `AuditoriaAssincrona`, `OuvinteDeAuditoria`, ADR 0010 |
| Arquitetura baseada em serviços | `servico-auditoria/`, `TrilhaRemota`, ADR 0011 |
| Componente reutilizável e versionado | `componentes/validador-cpf`, `exemplos/cadastro-minimo`, ADR 0012 |
| Concorrência e bloqueio pessimista | `TravaPessimista`, `ConflitoConcorrenteTest`, ADR 0013 |
| Testabilidade e pirâmide de testes | `AgendaServiceTest`, `ProntuarioServiceTest`, `FluxoDaClinicaTest` |
| Arquitetura verificada por teste | `ArquiteturaTest` (ArchUnit) |
| Decisões e tradeoffs | `docs/adr/` |

## Tecnologias

Java 17+, Spring Boot 3.5 (Web, Data JPA, Validation, Security com JWT, AOP), H2 (PostgreSQL opcional pelo perfil `postgres`), springdoc-openapi, JUnit 5, AssertJ, Mockito, Awaitility e ArchUnit. A interface é HTML, CSS e JavaScript puros, servidos pela própria aplicação.
