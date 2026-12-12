package br.edu.ifpa.saudecerta.compartilhado.erro;

/** Um servico externo do qual a operacao depende nao respondeu (HTTP 503). */
public class ServicoIndisponivelException extends RuntimeException {

    public ServicoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
