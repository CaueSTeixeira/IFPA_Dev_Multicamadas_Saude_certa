# validador-cpf

Componente reutilizável do SaúdeCerta (missão PF-3, [ADR 0012](../../docs/adr/0012-componente-validador-cpf.md)): limpeza, validação dos dígitos verificadores e máscara de CPF, além de uma anotação de Bean Validation.

- **Coordenadas Maven:** `br.edu.ifpa.componentes:validador-cpf:1.0.0`
- **Java:** 17 ou mais novo
- **Quem usa:** o monólito SaúdeCerta (cadastro de pacientes) e o projeto de exemplo [`exemplos/cadastro-minimo`](../../exemplos/cadastro-minimo)

## Interface pública

| Elemento | O que faz |
|---|---|
| `Cpf.limpar(String)` | mantém só os dígitos; `null` vira `""` |
| `Cpf.valido(String)` | `true` se tiver 11 dígitos, não for sequência repetida (`111.111.111-11`) e os dois dígitos verificadores conferirem; aceita com ou sem máscara |
| `Cpf.formatar(String)` | `15881399803` vira `158.813.998-03`; se não tiver 11 dígitos, devolve como veio |
| `@CpfValido` | anotação de Bean Validation para campos, parâmetros e componentes de `record`; `null` é válido (combine com `@NotBlank`) |

Tudo fora do pacote `br.edu.ifpa.componentes.cpf` ou não listado acima é detalhe interno e pode mudar sem aviso.

## Dependências

- **Nenhuma** em tempo de execução para usar `Cpf`.
- Para `@CpfValido`: um provedor de Bean Validation 3 (`jakarta.validation`). O `spring-boot-starter-validation` já traz o Hibernate Validator. Fora do Spring, adicione `hibernate-validator` e `expressly` (veja o exemplo). A API `jakarta.validation` está com escopo `provided`: o componente não a impõe a quem só usa `Cpf`.

## Como usar

```xml
<repositories>
    <repository>
        <id>repositorio-do-projeto</id>
        <url>file://${project.basedir}/repositorio-maven</url>  <!-- ajuste o caminho relativo -->
    </repository>
</repositories>

<dependency>
    <groupId>br.edu.ifpa.componentes</groupId>
    <artifactId>validador-cpf</artifactId>
    <version>1.0.0</version>
</dependency>
```

```java
if (!Cpf.valido(informado)) { ... }
String exibido = Cpf.formatar(cpf);

public record NovoCliente(@NotBlank String nome, @NotBlank @CpfValido String cpf) { }
```

## Versionamento

Versionamento semântico, `MAIOR.MENOR.CORREÇÃO`:

| Mudança | Exemplo | Nova versão |
|---|---|---|
| correção sem mudar a interface | um CPF válido era recusado | 1.0.1 |
| novidade compatível | `Cpf.mascarar("***.813.998-**")` | 1.1.0 |
| quebra de compatibilidade | renomear `valido` ou mudar o que ele aceita | 2.0.0 |

Cada projeto fixa a versão que usa. Uma versão publicada **nunca é sobrescrita**: corrigir significa publicar outra.

## Testar e publicar uma versão

```powershell
cd componentes/validador-cpf
mvn test
# 1. altere <version> no pom.xml (ex.: 1.0.1)
# 2. publique no repositório Maven do projeto:
mvn deploy "-DaltDeploymentRepository=projeto::file:../../repositorio-maven"
# 3. atualize a <version> da dependência em quem for usar a nova versão e faça commit do repositorio-maven/
```
