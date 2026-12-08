# SaúdeCerta — Entrega 3: E3-1, E3-2 e E3-3

IFPA · Desenvolvimento de Aplicações Multicamadas · Turma NOITE C795NL · 2026.2

## Escopo

O projeto-base do professor e o [MISSOES.md](../../MISSOES.md) são a referência prioritária; E2 e E1 complementam apenas quando compatíveis. Esta contribuição implementa RF15 (remarcação), RF16 (prescrições) e RF17 (relatórios) da base. E3-4 a E3-6 e PF permanecem pendentes. Exames são opcionais na E3-2 e não foram incluídos.

## Critérios de aceite e verificações

| Missão | Implementação | Verificação |
|---|---|---|
| E3-1 | Mesmo ID; AGENDADA ou CONFIRMADA; novo horário futuro na grade 30 min, 07h–19h, segunda a sábado; sem conflito de profissional ou paciente; volta a AGENDADA; auditoria antes/depois; horários livres na tela | `RemarcacaoTest`, `FluxoDaClinicaTest.remarcacaoConflitosAuditoriaEHorarioLiberado`, roteiro etapa 3 |
| E3-2 | Itens completos, não duplicados; recusa de medicamento mencionado nos alertas (422); somente responsável em atendimento ABERTO; persistência JPA; auditoria de emissão e leitura; histórico | `PrescricaoTest` (cinco originais reativados e um adicional), `AtendimentoTest`, `FluxoDaClinicaTest.prescricaoPersistidaComAutorizacaoAlergiaHistoricoEAuditoria`, roteiro etapa 4 |
| E3-3 | ADMIN consulta total geral e totais por situação, profissional e especialidade; datas inclusivas de até um ano de calendário; erros 400/422; fachada pública da agenda; sem dados de pacientes | `RelatorioConsultasTest`, `RelatorioConsultasIntegracaoTest`, roteiro etapa 5; `RelatorioRaioXTest` aprovado |

## Decisões e diferenças em relação à E2

- Remarcação: sem antecedência mínima de 24 h, conforme o aceite de E3-1; os estados CONFIRMADA e EM_ATENDIMENTO são mantidos. A grade é fixa de 30 minutos, sem tipos de consulta ou disponibilidade individual nesta versão. Ver [ADR 0007](../adr/0007-remarcacao-identidade.md).
- Prescrição: dentro de `prontuario`, não em módulo separado. A emissão é imutável e restrita ao responsável, complementando E1/E2 de forma compatível. Ver [ADR 0008](../adr/0008-prescricao-persistencia.md).
- Relatórios: módulo `painel` da base (RF17), não módulo separado; agregação via agenda e nomes/especialidades via cadastro. Usa especialidade atual, ao contrário do modelo histórico projetado na E2. [ADR 0009](../adr/0009-relatorios-agregacao.md) registra a escolha confirmada pelo experimento Raio-X.
- Segurança: mantida a [ADR 0004](../adr/0004-controle-de-acesso-rbac.md) original. Profissionais podem ler o prontuário; ADMIN, RECEPCAO e PACIENTE não têm esse acesso. Só o responsável emite. O acesso por vínculo/propriedade da E2 não foi aplicado. A leitura ampla é uma limitação de privacidade reconhecida pelo projeto-base; não usar com dados reais. As recusas de emissão por profissional não responsável ou regra de negócio são auditadas; não se afirma que todos os 403 do filtro de segurança sejam auditados.
- HTML/CSS/JS, JWT, H2/PostgreSQL e auditoria síncrona permanecem como no projeto-base. A evolução para auditoria assíncrona é PF-2.
- A remarcação detecta conflitos sequenciais. A garantia sob concorrência é E3-5. A emissão e finalização bloqueiam a mesma linha de atendimento; a auditoria tem transação independente (pode sobreviver a rollback posterior).
- Alertas usam comparação textual normalizada, não uma base farmacológica; não identificam todas as marcas, sinônimos, interações ou alergias cruzadas. Material exclusivamente didático.

## Referências vigentes

- [Arquitetura](../arquitetura.md), [ADRs](../adr/), [matriz de rastreabilidade](../rastreabilidade.md), [requisições de exemplo](../api.http) e [roteiro de execução e demonstração](../../ROTEIRO.md). Não há cópias concorrentes destes arquivos nesta pasta.
- Os documentos entregues de E1/E2 permanecem como registros históricos no repositório do grupo; consulte a tag da E2 antes da integração e os PDFs originais.

## Validação

Em 08/12/2026, o integrante responsável confirmou a aprovação da suíte `mvn clean test` no GitHub Codespaces após corrigir a anotação de tipo de `PedidoPrescricao` e atualizar a expectativa do teste `FluxoDaClinicaTest` para o relatório implementado (HTTP 200). O resumo numérico da última execução completa não foi anexado ao registro; o benchmark opcional foi executado separadamente com 1 teste aprovado, sem falhas, erros ou testes ignorados.

Os fluxos manuais de remarcação, prescrição e relatórios foram concluídos sem erros, conforme relato do integrante. Não há capturas individuais de cada verificação manual anexadas. O benchmark com 50 mil consultas sintéticas em H2 apresentou medianas de 4,69 ms (`GROUP BY`) e 145,21 ms (Java), confirmando a decisão para o cenário avaliado (ver [ADR 0009](../adr/0009-relatorios-agregacao.md)). Isso não equivale à medição de latência HTTP nem à validação em produção.

Consulte [validacao-local.txt](validacao-local.txt), [verificador de domínio E3-1/E3-2](ValidacaoDominio.java.txt) e [verificador de domínio E3-3](ValidarE33.java.txt) para o histórico das verificações. As missões E3-4 a E3-6 e PF não fazem parte desta contribuição.
