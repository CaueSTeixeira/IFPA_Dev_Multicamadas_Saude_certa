# Exemplo: cadastro mínimo

Segundo projeto que usa o componente [`validador-cpf`](../../componentes/validador-cpf) (missão PF-3). Não tem Spring nem nada do SaúdeCerta: é o cadastro de clientes de uma loja qualquer. Ele prova que o componente funciona sozinho.

Usa o componente de duas formas: chamando `Cpf` diretamente e com a anotação `@CpfValido` (Bean Validation, com Hibernate Validator).

```powershell
mvn test
mvn -q compile exec:java "-Dexec.args=Maria 158.813.998-03"
mvn -q compile exec:java "-Dexec.args=Joao 123.456.789-00"
```
