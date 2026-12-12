# Serviço de Auditoria do SaúdeCerta

Serviço extraído do monólito na missão PF-1 ([ADR 0011](../docs/adr/0011-servico-de-auditoria.md)). Guarda e consulta a trilha de auditoria: quem fez o quê, quando e em qual paciente. Roda em processo próprio, com banco próprio.

## API

Toda chamada exige o cabeçalho `X-Api-Key` com a chave compartilhada com o monólito. Sem ela, a resposta é 401.

| Método e rota | O que faz | Respostas |
|---|---|---|
| `POST /api/registros` | anexa um registro | 201; 400 se faltar `acao` ou `quando` |
| `GET /api/registros?pacienteId=` | últimos 200 registros, opcionalmente de um paciente | 200 |

Corpo do `POST`:

```json
{"quando":"2026-12-12T10:15:30","usuario":"rafael","perfil":"PROFISSIONAL","acao":"PRONTUARIO_LIDO",
 "recurso":"Prontuário","recursoId":2,"pacienteId":2,"detalhe":"Leitura do histórico"}
```

Não existe alterar nem excluir: a trilha é somente de anexação.

## Rodar

A chave vem **só** da variável de ambiente `AUDITORIA_CHAVE_API`. Sem ela, o serviço não sobe. Use a mesma chave no monólito. No PowerShell:

```powershell
$env:AUDITORIA_CHAVE_API = "troque-por-uma-chave-longa-e-aleatoria"
mvn spring-boot:run
```

O serviço sobe na porta 8081 (troque com a variável `PORTA`). Os dados ficam em `./dados/` (H2 em arquivo). Para usar PostgreSQL, ative o perfil `postgres` e defina `AUDITORIA_BANCO_URL`, `AUDITORIA_BANCO_USUARIO` e `AUDITORIA_BANCO_SENHA`.

## Testes

```powershell
mvn test
```
