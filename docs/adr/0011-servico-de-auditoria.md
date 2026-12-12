# ADR 0011 — Auditoria extraída como serviço próprio, com banco próprio e REST

- **Situação:** aceita
- **Data:** 2026-12-12
- **Autores:** equipe SaúdeCerta

## Contexto

Missão PF-1 e item "extração de pelo menos um serviço com API própria" do Projeto Final. A ADR 0001 preparou o monólito modular para isso: os módulos só se falam pelos pacotes `api`, sem chave estrangeira entre módulos, e o `ArquiteturaTest` garante essas fronteiras. A auditoria já era assíncrona por eventos (ADR 0010).

Candidatos: `auditoria` (só recebe eventos) e `agenda` (mais rica: prontuário e painel dependem dela e o controle de conflito de horário exige transação). O `MISSOES.md` aponta a auditoria como a mais simples. O enunciado do PF cita "Agendamento ou Prontuário" **como exemplo**.

## Opções consideradas

**Qual módulo extrair**

1. **Auditoria.** Só recebe eventos, já é assíncrona e ninguém depende da resposta dela para continuar.
2. **Agenda.** O prontuário depende dela de forma síncrona (iniciar e concluir atendimento), e "finalizar atendimento + concluir consulta" deixaria de ser uma transação única (ADR 0006).
3. **Prontuário.** Depende da agenda e do cadastro por chamadas síncronas, com o mesmo problema de transação.

**Como o serviço se autentica com o monólito**

1. **Chave compartilhada** no cabeçalho `X-Api-Key`, vinda de variável de ambiente.
2. **Token JWT assinado com par de chaves (RS256):** o monólito assina e o serviço só valida com a chave pública.
3. **mTLS:** certificados nos dois lados.

**Estrutura do código**

1. **Projeto Maven separado** em `servico-auditoria/`, sem mover o monólito.
2. **Maven multi-módulo** com pom "pai" (exige mover todo o `src/` do monólito).

## Decisão

Extrair a **auditoria**, autenticar com **chave compartilhada** e usar um **projeto Maven separado**.

- **Serviço** (`servico-auditoria/`, porta 8081): `POST /api/registros` (anexa um registro, 201) e `GET /api/registros?pacienteId=` (últimos 200). Não há operação de alterar ou excluir. Banco próprio: H2 em arquivo (`./dados/`) ou PostgreSQL próprio no perfil `postgres`. Recusa com 401 qualquer chamada sem a chave certa e **não sobe** sem chave configurada.
- **Monólito:** nova porta de saída `TrilhaDeAuditoria`, com duas implementações escolhidas por `saudecerta.auditoria.destino`:
  - `local` (padrão): `TrilhaLocal`, tabela no banco do monólito. Mantém o "rodar em uma linha" do README e os testes sem depender de outro processo;
  - `remoto` (perfil `servicos`): `TrilhaRemota`, cliente HTTP (`RestClient`) do serviço.
  - Os módulos de negócio continuam chamando `Auditoria.registrar(...)`, e o ouvinte assíncrono e a tela de auditoria usam a porta. **Nenhum módulo de negócio mudou.**
- **Serviço fora do ar:**
  - *Gravação*: timeouts curtos (1 s para conectar, 2 s para responder). O `OuvinteDeAuditoria` tenta 3 vezes e, depois, grava o evento no log `saudecerta.auditoria.nao-gravada`. A requisição do usuário não espera, porque a gravação já é assíncrona (ADR 0010).
  - *Consulta* (`GET /api/auditoria`, só ADMIN): falha rápida, **HTTP 503** com mensagem clara.
- **Contrato:** JSON com o instante do fato em ISO-8601 (`2026-12-12T10:15:30`), sempre enviado como texto pelo monólito, independentemente da configuração do serializador.
- O cliente fica no pacote `auditoria.cliente`, não em `persistencia`. A regra do `ArquiteturaTest` "persistência não depende de `..web..`" também casa com `org.springframework.web.client`. A equipe preferiu não afrouxar a regra.

## Custo e benefício

**Qual módulo extrair**

| | Auditoria | Agenda | Prontuário |
|---|---|---|---|
| Benefício principal | isola dados sensíveis de acesso; escala e retenção próprias | agenda escalável à parte | prontuário isolado (LGPD) |
| Custo de implementar | baixo: já assíncrona, contrato de 2 rotas | alto: bloqueio de horário, transações entre serviços | alto: duas dependências síncronas |
| Consistência | eventual (já era, ADR 0010) | quebra a transação atendimento+consulta | idem |
| Risco | perder registros se o serviço ficar fora por muito tempo | consulta marcada sem atendimento, ou o contrário | atendimento travado se a agenda cair |

**Autenticação entre serviços**

| | Chave compartilhada | JWT RS256 | mTLS |
|---|---|---|---|
| Benefício principal | simples de entender, configurar e testar | o serviço não guarda segredo; token expira | identidade forte no nível de transporte |
| Custo | trocar a chave nos dois lados à mão | emitir e renovar tokens; gerir par de chaves | autoridade certificadora e certificados |
| Risco | chave vazada vale até ser trocada | chave privada vazada | complexidade operacional |

## Consequências

- **Dois processos, dois bancos:** o monólito (8080) e o Serviço de Auditoria (8081). O monólito não acessa a tabela do serviço e o serviço não conhece nada do monólito além do contrato.
- **O que se ganha:**
  - a trilha de quem acessou cada prontuário fica fora do banco clínico, com retenção, backup e permissões próprios;
  - o serviço pode ser implantado e reiniciado sem derrubar a clínica;
  - a extração exigiu trocar só a implementação de uma porta, o que comprova as regras da ADR 0001.
- **O que se paga:**
  - mais um processo para subir e monitorar, uma chave para gerir e uma chamada de rede por registro;
  - com o serviço fora do ar por mais tempo que as 3 tentativas, os registros vão só para o log e precisam ser reprocessados à mão. A evolução natural é uma **outbox** no monólito (ADR 0010): os eventos ficam numa tabela até o serviço confirmar o recebimento;
  - a chave compartilhada viaja em texto se não houver HTTPS entre os processos. Em produção, os dois ficam na mesma rede interna da clínica ou atrás de TLS.
- No modo `remoto`, a tabela `registro_auditoria` do monólito continua sendo criada, mas fica vazia. Ela só é usada no modo `local`.
- A segurança dos usuários (JWT HS256, ADR 0005) não foi estendida ao serviço: o navegador nunca fala com ele, e o monólito continua decidindo quem é ADMIN. Se outros serviços precisarem reconhecer o usuário, vale a observação da ADR 0005: trocar para RS256.
- Docker não estava disponível no ambiente de desenvolvimento. Por isso o `docker-compose.yml` continua só com o PostgreSQL opcional, e os dois processos sobem pelo Maven (README).

## Verificação

- Serviço (`servico-auditoria`, `mvn test`):
  - `RegistroApiTest`: 401 sem chave ou com chave errada; grava e consulta por paciente; 400 para registro inválido; sem rota de exclusão;
  - `ChaveDeApiFilterTest`: o serviço não sobe sem chave.
- Monólito:
  - `TrilhaRemotaTest`, contra um servidor HTTP real do JDK: envia a chave e o contrato; serviço fora do ar, lento (timeout) ou recusando a chave → exceção na gravação e 503 na consulta;
  - `AuditoriaRemotaIntegracaoTest`: abrir um prontuário faz o registro chegar ao serviço, e a tela do ADMIN lê a trilha de lá; com erro no serviço, a operação do usuário continua 200 e a consulta da trilha vira 503.
- Execução real com os dois processos em 12/12/2026:
  - leitura de prontuário por `rafael` registrada no banco do serviço;
  - chamada sem chave ao serviço recusada (401);
  - no Raio-X, a consulta do ADMIN passa por `AuditoriaController` → `TrilhaRemota`;
  - com o serviço derrubado, a leitura de prontuário respondeu 200 em cerca de 11 ms, a consulta da trilha respondeu 503, e o log mostrou as 3 tentativas seguidas de "AUDITORIA NAO GRAVADA".
