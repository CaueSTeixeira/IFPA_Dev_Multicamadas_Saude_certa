# ADR 0012 — Validação de CPF como componente reutilizável, versionado e publicado no repositório do projeto

- **Situação:** aceita
- **Data:** 2026-12-12
- **Autores:** equipe SaúdeCerta

## Contexto

Missão PF-3 e item "componentes reutilizáveis" do Projeto Final: empacotar algo do projeto para outra aplicação usar. O aceite pede:
- um módulo Maven separado, com versão;
- o SaúdeCerta passando a depender dele;
- um segundo projeto mínimo usando o mesmo componente;
- um README com interface, dependências e versionamento.

Candidatos do `MISSOES.md`:
- o Raio-X (`compartilhado.raiox`), como *starter* do Spring Boot;
- o tratamento de erros (`compartilhado.erro`);
- a validação de CPF (`cadastro.modelo.Cpf`).

Restrição importante: o README e o roteiro prometem que o projeto roda com **um único** `mvn spring-boot:run`, sem instalar nada antes (RNF02 da E1: subir em até 30 minutos).

## Opções consideradas

**Qual componente**

1. **Validação de CPF:** Java puro, sem estado, útil a qualquer sistema brasileiro.
2. **Raio-X como starter:** depende de Spring Boot, AOP e da interface web.
3. **Tratamento de erros:** depende do Spring MVC e das exceções do projeto.

**Como distribuir a versão publicada**

1. **`mvn install` antes de compilar:** cada pessoa instala o componente no próprio `~/.m2`.
2. **Maven multi-módulo** com pom "pai": exige mover o `src/` do monólito.
3. **Repositório remoto** (GitHub Packages, Maven Central): exige conta, token e publicação na internet.
4. **Repositório Maven dentro do projeto** (`repositorio-maven/`): a versão publicada (jar, pom, fontes e checksums) fica versionada no Git e os projetos a declaram como repositório `file://`.

## Decisão

Componente **validador-cpf**, publicado no **repositório Maven do projeto**.

- Código em `componentes/validador-cpf/`, coordenadas `br.edu.ifpa.componentes:validador-cpf:1.0.0`, pacote `br.edu.ifpa.componentes.cpf`. O nome não leva "saudecerta": o componente não sabe nada da clínica.
- Interface pública: `Cpf.limpar`, `Cpf.valido`, `Cpf.formatar` e a anotação `@CpfValido`. A API `jakarta.validation` fica com escopo `provided`, então quem só usa `Cpf` não recebe dependência nenhuma.
- Publicação: `mvn deploy -DaltDeploymentRepository=projeto::file:../../repositorio-maven`.
- O monólito e o exemplo declaram `repositorio-maven/` e fixam a versão `1.0.0`. A classe `cadastro.modelo.Cpf` foi removida do monólito e o `CpfTest` foi para o componente.
- Segundo projeto: `exemplos/cadastro-minimo`, sem Spring, usando `Cpf` e `@CpfValido` com Hibernate Validator.
- Versionamento semântico. Uma versão publicada nunca é sobrescrita (README do componente).

## Custo e benefício

**Qual componente**

| | CPF | Raio-X (starter) | Tratamento de erros |
|---|---|---|---|
| Benefício principal | reuso imediato em qualquer cadastro brasileiro | mostra autoconfiguração do Spring Boot | padroniza erros HTTP entre serviços |
| Custo de implementar | baixo | alto: autoconfiguração, propriedades, front-end | médio: separar das exceções do projeto |
| Dependências impostas | nenhuma | Spring Boot, AOP | Spring MVC |
| Risco | baixo | acoplado à versão do Spring | acoplado ao formato de erro do projeto |

**Como distribuir**

| | `mvn install` | Multi-módulo | Repositório remoto | **Repositório no projeto** |
|---|---|---|---|---|
| Rodar com um comando | não (passo extra) | sim | sim, após autenticar | **sim** |
| Versão publicada e imutável | não (cada um instala a sua) | não (sempre o código atual) | sim | **sim** |
| Custo | baixo | médio (mover arquivos) | alto (conta, token, internet) | **baixo** |
| Desvantagem | "na minha máquina funciona" | componente e consumidor sempre na mesma versão | segredo para gerir | binários no Git (poucos KB) |

## Consequências

- O SaúdeCerta continua compilando com um único `mvn`, inclusive no Codespaces e no computador do professor.
- O componente evolui sem quebrar ninguém: o monólito só pega a 1.1.0 quando alguém mudar a versão no `pom.xml`, de propósito.
- Corrigir um bug no componente leva quatro passos: alterar, publicar a nova versão, atualizar quem usa e commitar o `repositorio-maven/`. O código-fonte em `componentes/` sozinho **não** afeta o monólito.
- Binários no Git: aceitável para alguns KB. Com muitos componentes ou versões, o caminho seria um repositório remoto (opção 3), mantendo as mesmas coordenadas Maven.
- O monólito continua validando o CPF na camada de aplicação (`PacienteService`, HTTP 422). A anotação `@CpfValido` não foi aplicada aos DTOs do monólito, para não mudar o código HTTP que o roteiro pede para observar (400 × 422).

## Verificação

- `componentes/validador-cpf`: `CpfTest`, 6 testes (regras e anotação).
- `exemplos/cadastro-minimo`: `NovoClienteTest`, 3 testes com Hibernate Validator, mais a execução por linha de comando.
- Monólito: com o artefato apagado do `~/.m2`, o `mvn test` baixou o componente de `repositorio-maven/` e passou: 72 testes, 0 falhas.
