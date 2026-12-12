# SaúdeCerta: documentação arquitetural consolidada (Projeto Final)

IFPA · Tecnologia em Análise e Desenvolvimento de Sistemas · TEADS0347, Desenvolvimento de Aplicações Multicamadas · Turma NOITE C795NL · 2026.2 · Docente: Márcio Goes do Nascimento

| Integrante | GitHub |
|---|---|
| Caue de Souza Teixeira | @CaueSTeixeira |
| Juan Pablo Mescouto da Silva | @JuanSilva078 |
| Herlei Cauã Pimentel da Silva | @hcps01 |
| Leonei Maciel Cardoso Júnior | @leoneimaciel |

Repositório: <https://github.com/CaueSTeixeira/IFPA_Dev_Multicamadas_Saude_certa> · Entrega marcada com a tag `PF`.

## 1. Como ler este documento

Este é o documento **vigente**. Ele descreve o sistema como está no código da entrega final. Os documentos da E1 (`visao.md`, `requisitos.md` e os PDFs) e os diagramas em PNG da E2 (`docs/diagramas/`) ficam no repositório como **registro histórico**. Onde eles divergem do código, vale o que está aqui, e a seção 5 lista cada divergência e o motivo.

| Parte | Arquivo de origem | Conteúdo |
|---|---|---|
| 1 a 7 | `docs/documentacao-final.md` | visão do que foi entregue, atendimento ao enunciado, divergências, lacunas, execução |
| 8 | `docs/arquitetura.md` | C4 (contexto, contêineres, componentes), camadas e hexagonal, incrementos, transversais |
| 9 | `docs/rastreabilidade.md` | requisito → decisão → componente → teste |
| 10 | `docs/adr/0001` a `0013` | as decisões, com alternativas, custo/benefício e consequências |
| 11 | `docs/raio-x.md` | a ferramenta que mede por quais camadas cada requisição passa |

Os diagramas são escritos em Mermaid dentro dos arquivos Markdown, então mudam junto com o código no mesmo commit.

## 2. O sistema entregue

O SaúdeCerta é um **monólito modular** em Spring Boot com interface web, acompanhado de um **segundo serviço**, o Serviço de Auditoria, que tem API e banco próprios. Os dois se falam por REST.

| Módulo | O que faz | Estilo interno |
|---|---|---|
| `cadastro` | pacientes (CPF validado pelo componente `validador-cpf`), profissionais, especialidades | camadas (web, aplicação, modelo, persistência) |
| `agenda` | agenda do dia, horários livres, agendar com conflito garantido sob concorrência, chegada, cancelar, remarcar, portal do paciente | hexagonal (domínio puro, portas e adaptadores) |
| `prontuario` | atendimento (queixa, evolução, conduta), finalização imutável, histórico, prescrições com checagem de alergia | hexagonal |
| `auditoria` | trilha de quem fez o quê; evento assíncrono; destino local ou remoto | porta `TrilhaDeAuditoria` com dois adaptadores |
| `seguranca` | login, token JWT, perfis ADMIN, RECEPCAO, PROFISSIONAL e PACIENTE | |
| `painel` | resumo do dia e relatórios (só leitura, compõe outros módulos pelas fachadas) | |
| `servico-auditoria/` | serviço separado: recebe e consulta registros de auditoria | camadas, banco próprio |
| `componentes/validador-cpf` | componente reutilizável, versionado (1.0.0) | Java puro |

## 3. Atendimento ao enunciado

### E3: protótipo Spring Boot

| Item pedido | Onde está |
|---|---|
| Camadas `api`/`application`/`domain`/`infra` | equivalentes em português: `web`/`aplicacao`/`dominio` ou `modelo`/`persistencia`; regras verificadas pelo `ArquiteturaTest` (ArchUnit) |
| API REST de paciente, consulta e atendimento | `PacienteController`, `AgendaController`, `PortalController`, `ProntuarioController`; exemplos em `docs/api.http` e Swagger em `/swagger-ui.html` |
| Spring Data JPA e validação | repositórios JPA por módulo; Bean Validation nos DTOs; regras no domínio |
| Teste de conflito de horário | `ConsultaTest`, `AgendaServiceTest`, `FluxoDaClinicaTest.agendaEDetectaConflito`, `ConflitoConcorrenteTest` (duas threads) |
| Teste de prontuário somente-anexação | `AtendimentoTest.finalizadoEhImutavel`, `ProntuarioServiceTest.finalizadoEhImutavel`, prescrição somente de inserção (ADR 0008) |
| README | `README.md` e `ROTEIRO.md` |
| Missões E3-1 a E3-6 | remarcação (ADR 0007), prescrição (ADR 0008), relatórios (ADR 0009), portal do paciente, concorrência (ADR 0013), casos de uso sem banco |

### PF: Projeto Final

| Item pedido | Onde está | Decisão |
|---|---|---|
| 1. Extrair pelo menos um serviço, com API própria | `servico-auditoria/`: API REST, banco próprio, chave entre serviços; o monólito usa `TrilhaRemota` com o perfil `servicos` | ADR 0011 |
| 2. Componentes reutilizáveis e injeção de dependências | componente `validador-cpf` usado pelo monólito e por `exemplos/cadastro-minimo`; injeção por construtor em todo o código, portas trocadas por configuração (`TrilhaLocal`/`TrilhaRemota`, `AuditoriaSincrona`/`AuditoriaAssincrona`) e por dublês nos testes | ADR 0012, ADR 0002 |
| 3. Recurso arquitetural em funcionamento: auditoria assíncrona | evento publicado na requisição, gravado por `@Async` em outra thread, 3 tentativas e log de falhas, medição com o Raio-X | ADR 0010 |
| 4. Documentação consolidada e coerente com o código | este documento, `arquitetura.md`, `rastreabilidade.md`, ADRs; a coerência das regras de arquitetura é verificada por teste | |
| 5. Apresentação e defesa | `docs/apresentacao/` (slides e roteiro da fala) | |

## 4. Números da entrega

| Projeto | Comando | Testes |
|---|---|---|
| Monólito | `mvn test` | 94 (91 executados e 3 medições opcionais ignoradas por padrão) |
| Serviço de Auditoria | `cd servico-auditoria; mvn test` | 5 |
| Componente validador de CPF | `cd componentes/validador-cpf; mvn test` | 6 |
| Exemplo que usa o componente | `cd exemplos/cadastro-minimo; mvn test` | 3 |

Os testes cobrem quatro níveis: domínio puro (milissegundos), casos de uso com dublês em memória (sem Spring), integração com Spring, H2 e HTTP, e regras de arquitetura (ArchUnit).

## 5. Divergências entre E1/E2 e o sistema entregue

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
| Healthcheck com Actuator e backup diário (RNF06, RNF09 da E1) | não implementados | lacunas conhecidas (seção 6) |
| Numeração RF01 a RF17 da E1 | numeração RF01 a RF18 do projeto-base | a matriz de rastreabilidade registra a correspondência |

## 6. Lacunas conhecidas

- **Desempenho (RNF06):** medido manualmente com o Raio-X, sem teste automatizado de carga.
- **Disponibilidade (RNF07):** a auditoria pode cair sem parar a clínica, mas o monólito é um processo só. O H2 em memória perde os dados ao reiniciar. O perfil `postgres` existe, mas não foi exercitado nesta entrega porque o computador da equipe não tem Docker.
- **Chave entre serviços:** uma chave compartilhada (`X-Api-Key`) por variável de ambiente. Para produção, o caminho seria um token de serviço com expiração ou mTLS (ADR 0011).
- **Auditoria em memória:** se o processo morrer com eventos na fila, eles se perdem. A ADR 0010 mede essa janela, e uma fila persistente seria a evolução.

## 7. Como executar

```powershell
mvn spring-boot:run
```

Abra <http://localhost:8080> e entre com um dos usuários de demonstração (senha `saude123`): `recepcao`, `ana`, `rafael`, `admin` ou `joana`. As instruções para rodar com o Serviço de Auditoria em outro processo, e para rodar os testes, estão no `README.md`.
