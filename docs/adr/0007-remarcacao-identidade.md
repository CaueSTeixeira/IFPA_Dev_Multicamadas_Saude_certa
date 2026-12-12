# ADR 0007 — Remarcação preserva a identidade da consulta

- **Situação:** aceita nesta implementação E3-1
- **Data:** 2026-12-04
- **Autores:** equipe SaúdeCerta

## Contexto
RF15 do projeto-base (missão E3-1): mudar horário, preservar os vínculos e liberar a vaga anterior. O domínio original declarava `inicio` como `final`.

## Opções consideradas
1. Atualizar o início da mesma consulta por comportamento de domínio.
2. Cancelar a antiga e criar outra, referenciando a consulta anterior.

## Decisão
Opção 1: tornar apenas `inicio` mutável, sem setter público. `Consulta.remarcar` valida estado e novo horário (futuro, grade de 30 minutos, 07h–19h e não domingo) e restaura AGENDADA. Não exige antecedência mínima de 24 horas, que não consta no aceite da missão. A aplicação consulta conflitos e persiste. A auditoria grava o ID, o horário anterior e o novo. CONFIRMADA é aceita explicitamente pela missão.

## Custo e benefício
| Critério | Atualizar a mesma consulta | Criar outra consulta |
|---|---|---|
| Identidade | Mantida | Nova identidade e vínculo adicional |
| Implementação | Baixo: alteração controlada e update | Maior: dois registros, relação e consultas extras |
| Auditoria | Precisa registrar antes/depois | Histórico de horários nos próprios registros |
| Risco | Perder histórico se trilha falhar | Duplicar dados e confundir contagens |

## Consequências
O código reaproveita a grade e a validação já existentes; não altera os IDs associados. A garantia contra concorrência na agenda está reservada à missão E3-5, não atribuída a esta contribuição. A auditoria ainda é síncrona no projeto-base, com transação independente; um rollback posterior pode deixar registro de uma tentativa não confirmada. Revisar na PF-2.

## Atualização (12/12/2026)

As duas pendências citadas acima foram resolvidas depois: a concorrência na agenda, inclusive na remarcação, pela [ADR 0013](0013-conflito-de-horario-concorrente.md), e a auditoria, que passou a ser assíncrona pela [ADR 0010](0010-auditoria-assincrona.md). A decisão desta ADR (a remarcação preserva o ID) não mudou.
