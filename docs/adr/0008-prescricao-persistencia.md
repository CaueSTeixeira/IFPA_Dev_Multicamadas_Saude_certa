# ADR 0008 — Prescrição como agregado somente de inserção

- **Situação:** aceita nesta implementação E3-2
- **Data:** 2026-12-04
- **Autores:** equipe SaúdeCerta (preencher nomes antes do commit)

## Contexto
RF16 do projeto-base (missão E3-2): prescrição tem itens e vínculo a atendimento aberto, sem edição ou exclusão posterior. O professor deixou o agregado no módulo `prontuario`.

## Opções consideradas
1. Agregado próprio com porta `PrescricaoRepositorio`, tabela `prescricao` e coleção de valores `item_prescricao`.
2. Armazenar texto de prescrição no campo conduta do atendimento ou como JSON em uma coluna.

## Decisão
Opção 1: persistência relacional de itens dependentes via `@ElementCollection`, com mapeamento manual para o domínio. O caso de uso insere uma nova prescrição com data de emissão; bloqueia a linha do atendimento durante a emissão e a finalização para assegurar que a emissão ocorra apenas em atendimento aberto. Reaproveita o módulo clínico e sua API; não cria serviço distribuído. O domínio rejeita item incompleto, duplicidade e menção textual de medicamento nos alertas.

## Custo e benefício
| Critério | Agregado relacional | Texto/JSON |
|---|---|---|
| Benefício | Itens estruturados, dados consultáveis | Menos classes/tabelas |
| Custo inicial | Moderado: porta, mappers, entidades | Baixo |
| Manutenção | Regras isoladas e testáveis | Validação e consultas mais frágeis |
| Risco | Junções adicionais; bloqueio curto | Perda de estrutura e alterações acidentais |

## Consequências
As prescrições são apresentadas no histórico e auditadas sem conteúdo clínico na trilha. A prescrição permanece no módulo prontuário, como indicado na missão. A leitura segue a ADR 0004: profissionais podem ler, somente o responsável pode emitir. O alerta textual normaliza acentos e caixa e desconsidera concentração numérica; não é uma base farmacológica nem identifica marcas, interações ou alergias cruzadas. Não usar com dados reais.
