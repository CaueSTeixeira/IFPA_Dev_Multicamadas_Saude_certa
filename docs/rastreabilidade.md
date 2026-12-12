# Matriz de rastreabilidade

Requisito → decisão → componente/tática → como se verifica. Ao concluir uma missão, acrescente as linhas correspondentes.

## Requisitos funcionais

| ID | Requisito | Componentes | Verificação |
|---|---|---|---|
| RF01 | Entrar com usuário e senha | `AuthController`, `AutenticacaoService` | `FluxoDaClinicaTest.recusaSenhaErrada` |
| RF02 | Acesso conforme o perfil | `SecurityConfig` | `FluxoDaClinicaTest.prontuarioRestritoAProfissionais` |
| RF03 | Manter pacientes (CPF válido e único) | `PacienteController`, `PacienteService`, componente `validador-cpf` (`Cpf`, ADR 0012) | `CpfTest` (no componente); roteiro, etapa 2 |
| RF04 | Manter profissionais e especialidades | `ProfissionalController`, `ProfissionalService` | roteiro, etapa 6 |
| RF05 | Ver a agenda do dia por profissional | `AgendaController`, `AgendaService` | roteiro, etapa 3 |
| RF06 | Agendar consulta sem conflito de horário, inclusive com pedidos simultâneos (E3-5, ADR 0013) | `Consulta.agendar`, `Consulta.conflitaCom`, `AgendaService.agendar`, `TravaDaAgenda` / `TravaPessimista` | `ConsultaTest`; `AgendaServiceTest`; `FluxoDaClinicaTest.agendaEDetectaConflito`; `ConflitoSemTravaTest` (o problema); `ConflitoConcorrenteTest` (a correção) |
| RF07 | Confirmar a chegada do paciente | `Consulta.confirmarChegada` | `ConsultaTest.cicloDeVida` |
| RF08 | Cancelar consulta com motivo | `Consulta.cancelar` | `ConsultaTest.regrasDeCancelamento` |
| RF09 | Resumo do dia | `PainelService` | roteiro, etapa 1 |
| RF10 | Iniciar atendimento (só o profissional da consulta, após a chegada) | `ProntuarioService.iniciar`, `Consulta.iniciarAtendimento` | `ConsultaTest.atendimentoExigeChegada` |
| RF11 | Registrar queixa, evolução e conduta | `Atendimento.registrar` | `AtendimentoTest` |
| RF12 | Finalizar atendimento, que passa a ser imutável | `Atendimento.finalizar` | `AtendimentoTest.finalizadoEhImutavel` |
| RF13 | Consultar o histórico clínico do paciente | `ProntuarioService.doPaciente` | `FluxoDaClinicaTest.prontuarioRestritoAProfissionais` |
| RF14 | Consultar a trilha de auditoria | `AuditoriaController`, porta `TrilhaDeAuditoria` (`TrilhaLocal` ou `TrilhaRemota`) | `FluxoDaClinicaTest.leituraDeProntuarioEhAuditada` |
| RF15 | Remarcar consulta | `Consulta.remarcar`, `AgendaService.remarcar` (com `TravaDaAgenda`), `AgendaController`, tela Agenda | `RemarcacaoTest`; `FluxoDaClinicaTest.remarcacaoConflitosAuditoriaEHorarioLiberado` |
| RF16 | Prescrever medicamentos | `Prescricao`, `ProntuarioService.prescrever`, `PrescricaoRepositorioJpa`, tela Atendimento e histórico | `PrescricaoTest`, `AtendimentoTest`, `FluxoDaClinicaTest.prescricaoPersistidaComAutorizacaoAlergiaHistoricoEAuditoria` |
| RF17 | Relatórios de consultas | `PainelController`, `PainelService`, `PeriodoRelatorio`, `RelatorioConsultas`, `AgendaFachada.contarNoPeriodo`, `ConsultaRepositorioJpa`, tela Relatórios; ADR 0009 | `RelatorioConsultasTest`, `RelatorioConsultasIntegracaoTest`, `RelatorioRaioXTest` (medição opt-in), roteiro etapa 5 |
| RF18 | Portal do paciente: ver as próprias consultas e cancelar uma futura (E3-4) | `PortalDoPacienteService`, `PortalController`, `ConsultaDoPortal` (sem dado clínico), tela "Minhas consultas"; `pacienteId` só do token | `PortalDoPacienteTest` (inclui trocar o ID na URL → 404) |

## Requisitos não funcionais

| ID | Requisito | Decisão | Componente / tática | Verificação |
|---|---|---|---|---|
| RNF01 | Dados de saúde só para quem precisa (LGPD) | ADR 0004 | RBAC por rota, responsável no domínio; ADMIN, RECEPCAO e PACIENTE não leem prontuário | `prontuarioRestritoAProfissionais` |
| RNF02 | Todo acesso ao prontuário é auditável, sem atrasar a resposta | ADR 0010 (substitui a 0003), ADR 0011 | `Auditoria.registrar` em leitura e escrita; evento assíncrono (`AuditoriaAssincrona`, `OuvinteDeAuditoria`), transação própria, 3 tentativas e log de falhas | `leituraDeProntuarioEhAuditada`, `AuditoriaAssincronaTest`, `OuvinteDeAuditoriaTest`, `AuditoriaSincronaTest`; medição `Auditoria*RaioXTest` (opt-in) |
| RNF03 | Senhas nunca em claro | ADR 0005 | hash BCrypt; token assinado | revisão de `Usuario` e `SecurityConfig` |
| RNF04 | Novos módulos sem impacto no núcleo | ADR 0001 | módulos com pacote `api`; sem ciclos | `ArquiteturaTest` (regras de módulo) |
| RNF05 | Regras de negócio testáveis sem infraestrutura | ADR 0002 | domínio puro; portas e adaptadores | `ArquiteturaTest.dominio_nao_conhece_framework...`; testes de domínio |
| RNF06 | Busca de paciente e abertura de prontuário em menos de 2 s | — | consultas simples; junção de nomes em lote (`AgendaService.detalhar`) | Raio-X (medição manual). **Lacuna:** não há teste automatizado de desempenho |
| RNF07 | Agenda disponível no horário da clínica | ADR 0011 | **Parcial:** a auditoria virou serviço próprio; se ele cair, a clínica continua operando (timeouts curtos, gravação assíncrona, 503 só na consulta da trilha). O monólito ainda é processo único, e o H2 em memória perde dados ao reiniciar | `AuditoriaRemotaIntegracaoTest.servicoComFalha`, `TrilhaRemotaTest`; execução real com o serviço derrubado (ADR 0011) |
| RNF09 | Serviços se comunicam com autenticação e contrato estável | ADR 0011 | REST + JSON, `X-Api-Key` vinda de variável de ambiente; serviço não sobe sem chave | `RegistroApiTest`, `ChaveDeApiFilterTest` (em `servico-auditoria/`), `TrilhaRemotaTest` |
| RNF08 | Recepção opera com poucos cliques | — | agendar a partir da própria grade | roteiro, etapa 3 |
| RNF10 | Código reaproveitável entre sistemas, com versão | ADR 0012 | componente `validador-cpf` 1.0.0 publicado em `repositorio-maven/`; versionamento semântico | `CpfTest`; `NovoClienteTest` em `exemplos/cadastro-minimo` |
| RNF11 | Casos de uso testáveis sem banco nem Spring | ADR 0002 | injeção por construtor; dublês em memória das portas; `Clock` injetado | `AgendaServiceTest`, `ProntuarioServiceTest` (comparação de tempo em `arquitetura.md`) |

As lacunas estão registradas de propósito: uma matriz honesta mostra também o que ainda não é atendido.

## Correspondência histórica com E1 e E2

A numeração vigente é a do projeto-base. Para referência, RF15 corresponde parcialmente ao RF06/RF07 de E1/E2; RF16 corresponde ao RF14 de E1/E2; RF17 corresponde ao RF16 de E1/E2. RN02 (conflito), RN06 (imutabilidade) e RN11 (prescrição em atendimento aberto) são complementos compatíveis. RN05 (24 h) e a política de leitura clínica de E2 não são adotados nesta implementação por prioridade ao enunciado e às ADRs do professor.
