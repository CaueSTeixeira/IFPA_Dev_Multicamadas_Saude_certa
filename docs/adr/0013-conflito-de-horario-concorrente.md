# ADR 0013 — Conflito de horário sob concorrência: bloqueio pessimista por agenda

- **Situação:** aceita
- **Data:** 2026-12-12
- **Autores:** equipe SaúdeCerta

## Contexto

Missão E3-5. O `AgendaService.agendar` fazia **verificar e depois gravar**:

1. lê as consultas do profissional e do paciente no dia;
2. se nenhuma se sobrepõe, grava a nova.

Duas recepcionistas marcando ao mesmo tempo podem executar o passo 1 juntas. As duas veem a agenda vazia e as duas gravam: o profissional fica com duas consultas no mesmo horário. O `ConflitoSemTravaTest` reproduz isso de forma determinística. Uma "porteira" segura as duas requisições até ambas lerem a agenda, e o resultado é `OK, OK` com duas consultas gravadas.

Fatos do código que pesam na escolha:
- a regra é de **sobreposição de intervalos**, e não de horário igual. O domínio aceita qualquer início (9h00 e 9h10 se sobrepõem), e a consulta cancelada libera o horário;
- a regra vale para duas agendas: a do **profissional** e a do **paciente**;
- o profissional e o paciente pertencem ao módulo `cadastro`, e a agenda não pode tocar nas tabelas dele (ADR 0001, verificado pelo `ArquiteturaTest`);
- a remarcação tem a mesma corrida.

## Opções consideradas

1. **Restrição única no banco**, por exemplo `UNIQUE (profissional_id, inicio)`.
2. **Bloqueio pessimista** (`SELECT ... FOR UPDATE`) de uma linha que represente a agenda, antes de verificar.
3. **Bloqueio otimista** (`@Version`) em uma linha por agenda: quem grava por último falha e repete.
4. **Fila**: um único consumidor processa os pedidos de agendamento, um por vez.
5. **`synchronized` / trava em memória no Java.**

## Decisão

**Opção 2: bloqueio pessimista por agenda, em uma tabela da própria agenda.**

- Nova porta `agenda.aplicacao.TravaDaAgenda` e adaptador `agenda.adaptador.persistencia.TravaPessimista`.
- Tabela `agenda_trava` com uma linha por agenda (`paciente:12`, `profissional:3`), criada na primeira vez. A criação ocorre em transação curta e separada, e se duas transações a criarem juntas a chave primária absorve a corrida.
- O `AgendaService` chama `trava.travar(profissional, paciente)` **dentro da transação**, antes de ler a agenda, em `agendar` e em `remarcar`. A trava dura até o commit, quando a consulta nova já está gravada.
- As duas linhas são travadas sempre na mesma ordem (paciente, depois profissional), para evitar *deadlock*.
- Se a espera estourar o tempo limite do banco, o `TratadorDeErros` responde **409** ("Outra pessoa está alterando esta agenda agora…"), e não 500.

A verificação de conflito continua no domínio (`Consulta.conflitaCom`). A trava só garante que ela rode **uma de cada vez por agenda**.

## Custo e benefício

| | Restrição única | **Pessimista por agenda** | Otimista (`@Version`) | Fila | Trava em memória |
|---|---|---|---|---|---|
| Garante sobreposição (9h00 × 9h10) | **não**: só horário idêntico | sim | sim | sim | sim |
| Consulta cancelada libera o horário | exige índice parcial (específico do banco) | sim | sim | sim | sim |
| Funciona com mais de uma instância do monólito | sim | sim | sim | sim, se a fila for externa | **não** |
| Respeita a fronteira com o `cadastro` | sim | sim (tabela própria) | sim (tabela própria) | sim | sim |
| Quem perde a corrida recebe | erro do banco (traduzir para 409) | **409 normal**, com a mensagem do domínio | erro de versão, precisa repetir | resposta assíncrona: a tela precisa esperar | 409 normal |
| Custo de implementar | baixo | baixo: 1 tabela, 1 classe | médio: repetição | alto: fila, consumidor, resposta assíncrona | baixo |
| Custo em produção | nenhum | espera curta **só** na mesma agenda | repetições sob disputa | latência e mais um componente | nenhum |

A restrição única é a mais barata, mas não expressa a regra: o domínio permite inícios quebrados, e a sobreposição é de intervalos. Ela exigiria também restringir os inícios a uma grade fixa, uma regra de negócio que ninguém pediu.

O otimista compensa quando a disputa é rara e repetir é barato. Aqui, repetir significa refazer as leituras e a validação, e a disputa se concentra justamente nos horários mais procurados.

A fila resolve, mas muda o contrato da API (o agendamento deixa de ter resposta imediata) por um problema que o banco já resolve.

A trava em memória quebra com duas instâncias e ainda precisaria cobrir o commit, que acontece fora do método.

## Consequências

- **Regra garantida sob concorrência:** o `ConflitoConcorrenteTest` repete a corrida com a trava real. Mesmo profissional, ou mesmo paciente com dois profissionais: uma requisição grava e a outra recebe `ConflitoException` (409). Agendas diferentes não esperam uma pela outra.
- O paralelismo cai só **dentro da mesma agenda**. Marcar com profissionais diferentes continua em paralelo.
- A primeira marcação de cada agenda usa uma segunda conexão por um instante (a transação curta que cria a linha). Com um pool de conexões muito pequeno e muitas agendas novas ao mesmo tempo, isso pode esgotar o pool. Para uma clínica, não é o caso.
- A trava não depende do H2: `SELECT ... FOR UPDATE` funciona igual no PostgreSQL (perfil `postgres`).
- **Limite conhecido:** se a agenda virar um serviço separado e o cadastro também, a tabela de travas vai junto com a agenda. A decisão continua válida porque a trava não usa tabela de outro módulo.
- Os testes de caso de uso em memória (`AgendaServiceTest`) recebem uma trava que só anota quem foi travado. A trava de verdade só pode ser testada com o banco.
