# Roteiro da defesa do Projeto Final

- **Slides:** [slides.html](slides.html). Abra no navegador, sem precisar de internet. As setas avançam e voltam, e a tecla **F** põe em tela cheia. Uma cópia em PDF está em [slides.pdf](slides.pdf), caso o computador da sala não abra o HTML.
- **Tempo alvo:** cerca de 15 minutos de fala, mais a demonstração (5 min) e as perguntas.
- **Divisão de falas:** é só uma **sugestão**. Troquem à vontade, mas cada um precisa saber defender qualquer slide, porque o professor pode perguntar a qualquer pessoa.

| Slides | Tema | Sugestão de quem fala | Tempo |
|---|---|---|---|
| 1 a 3 | abertura, problema, arquitetura | Caue | 3 min |
| 4 a 6 | auditoria assíncrona, serviço extraído, injeção de dependências | Juan | 4 min |
| 7 e 8 | componente reutilizável, concorrência | Herlei | 3 min |
| 9 a 11 | testes, portal, lacunas | Leonei | 3 min |
| 12 | demonstração e perguntas | todos | 5 min + perguntas |

## O que dizer em cada slide

**1. Capa.** Uma frase: "Vamos mostrar como o SaúdeCerta saiu de um monólito modular para um sistema com um serviço extraído, e quanto custou cada decisão."

**2. Problema e entrega.** Os três problemas da clínica (conflito de agenda, prontuário em papel, LGPD) e os números. Fechar com a frase do slide: toda decisão tem custo e está em uma ADR.

**3. Arquitetura.** Mostrar os dois contêineres. Explicar por que **monólito modular**: equipe pequena, um deploy só, mas com fronteiras que permitem extrair um módulo, e a prova é que extraímos um. O `ArquiteturaTest` garante as regras: importar a classe errada quebra o build.

**4. Auditoria assíncrona.** O problema: gravar a auditoria dentro da requisição deixava a resposta esperando o banco. Solução: publicar um evento e gravar em outra thread. Números do Raio-X: −89% no tempo da auditoria dentro da requisição, e na mediana da requisição o ganho é pequeno (0,4 a 1 ms). **Seja honesto:** no p95 não houve ganho consistente. O custo aceito é a janela de perda se o processo morrer.

**5. Serviço extraído.** Por que a auditoria e não a agenda: a auditoria só recebe eventos, e se ela cair a clínica continua. A agenda teria a trava de conflito distribuída e derrubaria o atendimento. Contar o teste real: com o serviço derrubado, o prontuário abriu em 11 ms e a tela de auditoria mostrou "indisponível" (503).

**6. Injeção de dependências.** A mesma porta tem implementações diferentes: local ou remota por configuração, banco em produção, dublê em memória no teste. Quem usa a porta não muda.

**7. Componente reutilizável.** O validador de CPF é Java puro, versão 1.0.0, usado pelo SaúdeCerta e por um projeto que nem usa Spring. Explicar o repositório Maven dentro do projeto: continua rodando com um comando só, e a versão publicada não muda. O custo são alguns KB de binário no Git.

**8. Concorrência.** Contar a corrida: duas recepcionistas, o mesmo horário, as duas veem a agenda vazia. Mostrar a tabela e por que a restrição única não serve (a regra é sobreposição: 9h00 e 9h10 conflitam). Escolhemos o bloqueio pessimista por agenda: quem chega depois espera e recebe 409. Os dois testes mostram o antes e o depois.

**9. Testes.** 0,01 s contra 0,46 s por teste. Cada nível tem seu papel: o teste de caso de uso aponta a regra quebrada, e o de integração prova que as peças estão ligadas. Os dublês não testam o banco.

**10. Portal do paciente.** Três ideias: o ID vem do token, a resposta é 404 (não 403) para não revelar nada, e nenhum dado clínico aparece no portal.

**11. Lacunas.** Mostrar que sabemos o que falta. Isso conta a favor na avaliação de coerência da documentação.

**12. Demonstração.** Roteiro abaixo.

## Demonstração (preparar antes da aula)

Dois terminais PowerShell abertos na raiz do projeto, com a **mesma** chave nos dois (nunca mostrar a chave na tela projetada).

Terminal 1, o Serviço de Auditoria:

```powershell
cd servico-auditoria
$env:AUDITORIA_CHAVE_API = "<chave-longa-e-aleatoria>"
mvn spring-boot:run
```

Terminal 2, o monólito com o perfil `servicos`:

```powershell
$env:AUDITORIA_CHAVE_API = "<chave-longa-e-aleatoria>"
mvn spring-boot:run "-Dspring-boot.run.profiles=servicos"
```

1. Abrir <http://localhost:8080> e entrar como `ana`. Abrir o prontuário de um paciente e mostrar o Raio-X no rodapé.
2. Sair e entrar como `admin`. Na tela Auditoria, mostrar o registro da leitura, que veio do Serviço de Auditoria.
3. Parar o terminal 1 (Ctrl+C). Entrar como `ana` de novo e abrir o prontuário: funciona. Como `admin`, a Auditoria mostra "Serviço de auditoria indisponível".
4. Se sobrar tempo: entrar como `joana` e mostrar "Minhas consultas".

**Plano B** se algo falhar na sala: rodar só `mvn spring-boot:run` (um processo, auditoria local) e mostrar os passos 1, 2 e 4. Ou mostrar os testes: `mvn -q test "-Dtest=ConflitoSemTravaTest,ConflitoConcorrenteTest"`.

## Perguntas prováveis

| Pergunta | Resposta curta | Onde está |
|---|---|---|
| Por que não microsserviços desde o início? | Equipe pequena e prazo curto: custo operacional alto sem benefício. As fronteiras do monólito modular permitiram extrair quando fez sentido. | ADR 0001 |
| E se a auditoria cair, perde registro? | A gravação tenta 3 vezes e depois vai para um log específico. A clínica não para. O que está só na fila em memória se perde se o monólito morrer: é o custo aceito. | ADR 0010, 0011 |
| Como os serviços se autenticam? | Chave compartilhada no cabeçalho `X-Api-Key`, por variável de ambiente, comparada em tempo constante. O serviço não sobe sem chave. Em produção, um token de serviço ou mTLS. | ADR 0011 |
| Por que bloqueio pessimista e não otimista? | A disputa se concentra nos horários mais procurados; no otimista, quem perde refaz tudo. A espera do pessimista é curta e só na mesma agenda. | ADR 0013 |
| Pode dar deadlock? | As duas linhas são travadas sempre na mesma ordem (paciente, depois profissional). | ADR 0013 |
| Por que o administrador não lê o prontuário? | Menor privilégio (LGPD): o ADMIN gere o sistema e audita, mas não precisa do conteúdo clínico. A E1 previa diferente, e a mudança está documentada. | ADR 0004, documentação final seção 5 |
| A documentação bate com o código? | As regras de arquitetura são testadas (ArchUnit), os diagramas são texto no mesmo repositório, e a matriz liga cada requisito a um teste. | `rastreabilidade.md` |
| O que fariam com mais tempo? | PostgreSQL de verdade em contêiner, fila persistente para a auditoria, adendo no prontuário, teste de carga. | documentação final seção 6 |
