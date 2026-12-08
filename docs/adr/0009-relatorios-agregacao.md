# ADR 0009 — Agregação de consultas no banco

- **Situação:** aceita após validação experimental em H2
- **Data:** 2026-12-08
- **Autores:** equipe SaúdeCerta

## Contexto
RF17 (E3-3 do projeto-base): o ADMIN consulta totais por situação, profissional e especialidade em até um ano de calendário. O painel não possui persistência própria nem deve acessar o repositório de outro módulo. A E2 prevê consultas agregadas pela agenda, o que é compatível com o contrato do professor.

## Opções consideradas
1. Buscar todas as consultas no intervalo e somar em Java. Simples e independente de agregações JPA, mas carrega uma entidade por consulta.
2. Agrupar por profissional e situação com `GROUP BY` no banco da agenda; retornar contagens pela fachada e compor nomes e especialidades em lote via cadastro. Não cruza tabelas de módulos diferentes.

## Decisão
Opção 2, confirmada pelo experimento descrito abaixo, pelo menor número de registros transportados e pela ausência de identificadores de pacientes na projeção. O banco faz a primeira agregação; o domínio do painel consolida os três totalizadores. Nenhum SQL ou JPA no painel. A especialidade é a atual do profissional, pois o modelo original não armazena especialidade histórica na consulta. Profissionais inativos continuam incluídos quando têm consultas; se cadastro ausente, contam em "Sem especialidade".

## Custo e benefício
| Critério | Agregar em Java | GROUP BY na agenda |
|---|---|---|
| Volume transferido | Uma entidade por consulta | Uma linha por combinação profissional/situação |
| Custo inicial | Baixo | Consulta JPQL e projeção |
| Manutenção | Simples, mas consumo de memória cresce | Consulta de agregação testada em integração; contrato estável |
| Risco | Alocação, transferência e tempo maiores com base grande | Custo da agregação no banco; nomes/especialidades atuais |

## Consequências e medição
O endpoint usa o intervalo semiaberto `[de 00:00, (ate+1) 00:00)` para incluir ambas as datas. A grade, RBAC e regras clínicas permanecem como na base. Não foi criada tabela de relatório. 

### Experimento com Raio-X — 08/12/2026
O teste `RelatorioRaioXTest` foi executado com sucesso no GitHub Codespaces (Maven, banco H2 em memória). A massa de teste contém 50.000 consultas sintéticas, 20 profissionais e 10.000 identificadores de pacientes, distribuídas ao longo de 365 dias. Foram feitas três rodadas de aquecimento por estratégia e sete rodadas medidas, alternando a ordem de execução. Em cada rodada, o teste verifica a igualdade dos resultados, o total de 50.000 consultas e a presença dos passos do Raio-X.

```bash
mvn -Dtest=RelatorioRaioXTest -Dsaudecerta.benchmark=true test
```

| Rodada | Java (ms) | GROUP BY (ms) |
|---:|---:|---:|
| 1 | 148,97 | 10,18 |
| 2 | 128,56 | 4,69 |
| 3 | 139,03 | 3,75 |
| 4 | 421,51 | 9,67 |
| 5 | 176,07 | 7,17 |
| 6 | 66,73 | 4,14 |
| 7 | 145,21 | 2,89 |
| **Mediana** | **145,21** | **4,69** |

Resultado do teste: `BUILD SUCCESS` (1 teste, 0 falhas, 0 erros, 0 ignorados). Tempo total do Maven: 19,868 s; esse valor não representa a latência das estratégias.

### Conclusão
A agregação no banco apresentou menor tempo em todas as sete rodadas. A razão entre as medianas foi 145,21 / 4,69 = 30,96, equivalente a uma redução de aproximadamente 96,77% no tempo mediano medido. Os resultados confirmam a escolha de `GROUP BY` para o cenário avaliado, sem mudança nas regras de negócio ou nas fronteiras entre módulos.

### Limitações e acompanhamento
A medição cobre o caminho de consulta e agregação, não a latência HTTP completa nem a composição de nomes e especialidades. Os resultados dependem do ambiente, da massa sintética e do H2; não representam uma garantia de desempenho em PostgreSQL ou produção. A configuração de CPU e memória do Codespace não foi registrada nos resultados fornecidos. A verificação HTTP pelo Raio-X da interface (roteiro, etapa 5) não possui evidência específica anexada ao registro de validação. Não some tempos de chamadas aninhadas, pois já estão incluídos nos pais.
