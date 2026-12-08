# ADR 0009 — Agregação de consultas no banco

- **Situação:** proposta implementada; confirmação experimental pendente
- **Data:** 2026-12-08
- **Autores:** equipe SaúdeCerta (preencher antes do commit)

## Contexto
RF17 (E3-3 do projeto-base): o ADMIN consulta totais por situação, profissional e especialidade em até um ano de calendário. O painel não possui persistência própria nem deve acessar o repositório de outro módulo. A E2 prevê consultas agregadas pela agenda, o que é compatível com o contrato do professor.

## Opções consideradas
1. Buscar todas as consultas no intervalo e somar em Java. Simples e independente de agregações JPA, mas carrega uma entidade por consulta.
2. Agrupar por profissional e situação com `GROUP BY` no banco da agenda; retornar contagens pela fachada e compor nomes e especialidades em lote via cadastro. Não cruza tabelas de módulos diferentes.

## Decisão
Opção 2, provisoriamente, pelo menor número de registros transportados e pela ausência de identificadores de pacientes na projeção. O banco faz a primeira agregação; o domínio do painel consolida os três totalizadores. Nenhum SQL ou JPA no painel. A especialidade é a atual do profissional, pois o modelo original não armazena especialidade histórica na consulta. Profissionais inativos continuam incluídos quando têm consultas; se cadastro ausente, contam em "Sem especialidade".

## Custo e benefício
| Critério | Agregar em Java | GROUP BY na agenda |
|---|---|---|
| Volume transferido | Uma entidade por consulta | Uma linha por combinação profissional/situação |
| Custo inicial | Baixo | Consulta JPQL e projeção |
| Manutenção | Simples, mas consumo de memória cresce | Consulta de agregação testada em integração; contrato estável |
| Risco | Alocação, transferência e tempo maiores com base grande | Custo da agregação no banco; nomes/especialidades atuais |

## Consequências e medição
O endpoint usa o intervalo semiaberto `[de 00:00, (ate+1) 00:00)` para incluir ambas as datas. A grade, RBAC e regras clínicas permanecem como na base. Não foi criada tabela de relatório. Não se alega ganho medido de desempenho.

O enunciado pede medição antes de decidir. A escolha permanece provisória porque Maven e dependências não estavam disponíveis no ambiente de implementação. O teste comparativo `RelatorioRaioXTest` prepara 50 mil consultas sintéticas em H2 isolado, aquece as duas estratégias, mede sete rodadas alternadas com o Raio-X real e compara resultados; imprime medianas. Ele mede o caminho de consulta e agregação, não a latência HTTP completa. Execute:

```powershell
mvn '-Dtest=RelatorioRaioXTest' '-Dsaudecerta.benchmark=true' test
```

| Dados | Java (mediana ms) | GROUP BY (mediana ms) | Conclusão |
|---|---:|---:|---|
| 50.000 consultas, 20 profissionais | Pendente | Pendente | Confirmar ou rever escolha após executar |

Verifique também a chamada HTTP no Raio-X da interface (roteiro, etapa 5). Não some tempos de chamadas aninhadas, pois já estão incluídos nos pais. Registre ambiente, resultados e conclusão nesta ADR, sem inventar números.
