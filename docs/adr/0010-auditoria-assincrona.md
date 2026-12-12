# ADR 0010 — Auditoria assíncrona por eventos em memória

- **Situação:** aceita (substitui a [ADR 0003](0003-auditoria-sincrona.md))
- **Data:** 2026-12-12
- **Autores:** equipe SaúdeCerta

## Contexto

Missão PF-2 e item "recurso arquitetural em funcionamento" do Projeto Final. Na ADR 0003, cada operação auditada (leitura de prontuário, prescrição, agendamento, login...) esperava a gravação da trilha antes de responder: uma escrita e uma conexão a mais no caminho de toda requisição. RNF02 continua valendo: todo acesso e alteração de prontuário fica registrado, inclusive tentativas que terminam em rollback (ex.: `PRESCRICAO_NEGADA`).

## Opções consideradas

1. **Manter síncrona** em transação própria (ADR 0003).
2. **Assíncrona com eventos em memória:** a operação publica um evento do Spring e responde; um ouvinte `@Async` grava em uma thread própria.
3. **Assíncrona após o commit** (`@TransactionalEventListener(AFTER_COMMIT)`): só registra o que foi confirmado.
4. **Outbox transacional:** gravar o evento em uma tabela na mesma transação da operação e publicá-lo depois.
5. **Fila externa** (RabbitMQ/Kafka): eventos sobrevivem à queda do processo e podem ir para outro serviço.

## Decisão

Opção 2.

- Os módulos continuam chamando a **mesma interface** `Auditoria.registrar(...)`: nenhum deles mudou. A implementação é escolhida por configuração (`saudecerta.auditoria.modo`):
  - `assincrona` (padrão): `AuditoriaAssincrona` publica `AuditoriaSolicitada` (evento + instante do fato);
  - `sincrona`: `AuditoriaSincrona`, o comportamento da ADR 0003, mantido para comparação.
- `OuvinteDeAuditoria` usa `@EventListener` + `@Async("executorDaAuditoria")`. **Não** usa `AFTER_COMMIT` (opção 3), porque tentativas desfeitas por rollback precisam continuar na trilha.
- O instante (`quando`) é carimbado na publicação, não na gravação. A consulta ordena por `quando`.
- Executor dedicado (`AuditoriaAssincronaConfig`): **1 thread** (preserva a ordem dos registros), **fila de 1000** e `CallerRunsPolicy` (fila cheia → a própria requisição grava; fica mais lenta, mas nada é descartado). Ao desligar, espera a fila esvaziar por até 10 s.
- Falha na gravação: **3 tentativas** com pausa crescente (200 ms, 400 ms). Depois disso, o evento completo vai para o log `saudecerta.auditoria.nao-gravada` (nível ERROR).

## Custo e benefício

| | Síncrona (0003) | **Eventos em memória** | Após commit | Outbox | Fila externa |
|---|---|---|---|---|---|
| Benefício principal | registro garantido antes da resposta | resposta não espera a escrita da trilha | só registra o que foi confirmado | não perde evento, mesmo com queda | durável e pronta para outro serviço |
| Custo de implementar | nenhum (já existia) | baixo: 4 classes, sem dependência nova | baixo | médio: tabela, publicador e limpeza | alto: broker para instalar e operar |
| Custo de manter | baixo | testes precisam esperar o efeito (Awaitility) | idem | médio | alto (monitorar broker e filas) |
| Risco | latência e pool de conexões sob carga | **perder eventos se o processo cair** | perde as tentativas com rollback (viola RNF02) | duplicidade se publicar duas vezes | complexidade distribuída |

## Medição (Raio-X)

Experimento em `MedicaoDaAuditoria` (`AuditoriaSincronaRaioXTest` e `AuditoriaAssincronaRaioXTest`): 50 leituras de aquecimento e 300 leituras medidas de `GET /api/pacientes/2/prontuario` como `rafael`, com H2 em memória. Cada modo roda em um processo separado, em ordem alternada, três rodadas cada (12/12/2026, notebook de desenvolvimento, JDK 21).

```
mvn test -Dsaudecerta.benchmark=true -Dtest=AuditoriaSincronaRaioXTest
mvn test -Dsaudecerta.benchmark=true -Dtest=AuditoriaAssincronaRaioXTest
```

| Mediana (3 rodadas) | Síncrona | Assíncrona | Diferença |
|---|---|---|---|
| Tempo dentro da auditoria | 0,91 – 0,94 ms | 0,10 ms | cerca de −89% |
| Requisição inteira | 6,14 – 6,31 ms | 5,14 – 5,76 ms | cerca de −0,4 a −1,0 ms (−9% a −16%) |
| p95 da requisição | 8,13 – 8,30 ms | 7,07 – 8,87 ms | sem ganho consistente |

Leitura dos números:

- O custo que sai da requisição é exatamente a escrita da trilha. Com H2 **em memória** ele é menor que 1 ms. Com um PostgreSQL de verdade, em rede, a escrita custa mais e o ganho cresce na mesma proporção.
- O p95 não melhorou: a thread da auditoria continua gravando no mesmo banco e na mesma CPU, e disputa recursos com as requisições. O trabalho não sumiu, **mudou de lugar**.
- O ganho mais importante, que este teste não mede, é sob carga: a requisição deixa de ocupar uma segunda conexão do pool para gravar a trilha (consequência da ADR 0003).

## Consequências

- **O que se perde (pergunta da missão PF-2):** se o processo cair entre a operação e a gravação, os eventos que estavam na fila (memória) se perdem. Um desligamento normal espera a fila esvaziar (até 10 s), mas um `kill -9`, falta de energia ou `OutOfMemoryError` não. A operação de negócio pode ter sido confirmada sem a trilha correspondente. Para o volume e o risco de uma clínica de médio porte em servidor único, a equipe aceita esse risco. Se a auditoria precisar de garantia de entrega (exigência legal mais rígida ou serviço de auditoria separado, missão PF-1), o caminho é a **outbox** (opção 4).
- A trilha passa a ser **eventualmente consistente**: o registro aparece alguns milissegundos depois da resposta. RNF04 da E1 pede disponibilidade ao administrador em até 1 min, folga ampla.
- A ordem de gravação pode diferir da ordem dos fatos quando a fila lota (a requisição grava sozinha). Por isso a consulta ordena por `quando`.
- O log `saudecerta.auditoria.nao-gravada` é a última linha de defesa. Em produção ele deve ir para um arquivo ou coletor de logs separado. Hoje vai para a saída padrão junto com os demais logs.
- No Raio-X, a requisição passa a mostrar só `AuditoriaAssincrona.registrar`. A gravação acontece em outra thread e não aparece mais no rastro.
- Testes de integração que leem `/api/auditoria` logo após a operação precisam **esperar** o registro (Awaitility, até 5 s).
- Como `Auditoria` continua sendo a porta, extrair a auditoria como serviço (PF-1) troca de novo só a implementação: o ouvinte passaria a enviar o evento por HTTP ou fila em vez de gravar localmente.

## Verificação

- `AuditoriaAssincronaTest`: `registrar()` responde enquanto a gravação está bloqueada, e o registro é gravado na thread `auditoria-*`.
- `OuvinteDeAuditoriaTest` (sem Spring): grava de primeira; falha passageira grava na terceira tentativa; falha persistente faz 3 tentativas e vai para o log.
- `AuditoriaSincronaTest`: o modo da ADR 0003 continua funcionando por configuração.
- `FluxoDaClinicaTest`: leitura de prontuário, remarcação e prescrição (inclusive `PRESCRICAO_NEGADA`, que sofre rollback) aparecem na trilha.
