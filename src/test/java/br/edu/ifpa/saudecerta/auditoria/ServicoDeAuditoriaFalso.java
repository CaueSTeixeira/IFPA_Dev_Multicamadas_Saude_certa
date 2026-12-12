package br.edu.ifpa.saudecerta.auditoria;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Duble do Servico de Auditoria para os testes do monolito: um servidor HTTP
 * de verdade (o embutido no JDK), numa porta livre, que guarda o que recebeu e
 * responde o que o teste mandar. Assim o cliente HTTP e testado com rede real
 * (timeouts, conexao recusada) sem precisar subir o outro processo.
 */
public class ServicoDeAuditoriaFalso implements AutoCloseable {

    /** O que chegou ao servico: metodo, caminho com consulta, chave e corpo. */
    public record Chamada(String metodo, String caminho, String chave, String corpo) {
    }

    private final HttpServer servidor;
    private final List<Chamada> chamadas = new CopyOnWriteArrayList<>();
    private volatile int statusDaResposta = 201;
    private volatile String corpoDaConsulta = "[]";
    private volatile long atrasoMs;

    public ServicoDeAuditoriaFalso() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/registros", this::atender);
        servidor.start();
    }

    public String url() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    public List<Chamada> chamadas() {
        return chamadas;
    }

    public ServicoDeAuditoriaFalso responderStatus(int status) {
        this.statusDaResposta = status;
        return this;
    }

    public ServicoDeAuditoriaFalso responderConsulta(String json) {
        this.corpoDaConsulta = json;
        return this;
    }

    public ServicoDeAuditoriaFalso atrasar(long ms) {
        this.atrasoMs = ms;
        return this;
    }

    private void atender(HttpExchange troca) throws IOException {
        String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        chamadas.add(new Chamada(troca.getRequestMethod(), troca.getRequestURI().toString(),
                troca.getRequestHeaders().getFirst("X-Api-Key"), corpo));
        if (atrasoMs > 0) {
            try {
                Thread.sleep(atrasoMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        boolean consulta = "GET".equals(troca.getRequestMethod());
        int status = consulta && statusDaResposta == 201 ? 200 : statusDaResposta;
        byte[] resposta = (consulta && status == 200 ? corpoDaConsulta : "{}").getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().set("Content-Type", "application/json");
        troca.sendResponseHeaders(status, resposta.length);
        try (OutputStream saida = troca.getResponseBody()) {
            saida.write(resposta);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
