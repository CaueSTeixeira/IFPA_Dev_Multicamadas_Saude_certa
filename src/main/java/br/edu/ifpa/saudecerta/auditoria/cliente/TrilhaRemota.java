package br.edu.ifpa.saudecerta.auditoria.cliente;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.AuditoriaSolicitada;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.RegistroAuditado;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.TrilhaDeAuditoria;
import br.edu.ifpa.saudecerta.compartilhado.erro.ServicoIndisponivelException;

/**
 * Trilha guardada no SERVICO DE AUDITORIA, outro processo com banco proprio
 * (destino "remoto", missao PF-1, ADR 0011). Cliente HTTP da mesma porta que a
 * TrilhaLocal implementa: quem usa a porta nao muda.
 *
 * Quando o servico esta fora do ar:
 *  - gravar: timeout curto e excecao; o OuvinteDeAuditoria tenta 3 vezes e,
 *    se nao der, manda o evento para o log de falhas. A requisicao do usuario
 *    nao espera nada disso, porque a gravacao ja e assincrona (ADR 0010);
 *  - recentes: falha rapida, HTTP 503 com mensagem clara na tela.
 */
@Component
@ConditionalOnProperty(name = "saudecerta.auditoria.destino", havingValue = "remoto")
public class TrilhaRemota implements TrilhaDeAuditoria {

    public static final String CABECALHO_CHAVE = "X-Api-Key";

    private static final Logger LOG = LoggerFactory.getLogger(TrilhaRemota.class);
    private static final ParameterizedTypeReference<List<RegistroAuditado>> LISTA = new ParameterizedTypeReference<>() {
    };

    private final RestClient cliente;

    public TrilhaRemota(RestClient.Builder construtor,
            @Value("${saudecerta.auditoria.servico.url}") String url,
            @Value("${saudecerta.auditoria.servico.chave-api:}") String chave,
            @Value("${saudecerta.auditoria.servico.timeout-conexao-ms:1000}") long timeoutConexaoMs,
            @Value("${saudecerta.auditoria.servico.timeout-resposta-ms:2000}") long timeoutRespostaMs) {
        if (chave == null || chave.isBlank()) {
            throw new IllegalStateException(
                    "Destino remoto da auditoria exige a chave entre servicos (variavel AUDITORIA_CHAVE_API, ADR 0011).");
        }
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(timeoutConexaoMs))
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofMillis(timeoutRespostaMs));
        this.cliente = construtor
                .baseUrl(url)
                .defaultHeader(CABECALHO_CHAVE, chave)
                .requestFactory(fabrica)
                .build();
    }

    @Override
    public void gravar(AuditoriaSolicitada solicitacao) {
        EventoDeAuditoria e = solicitacao.evento();
        // Mapa em vez de classe: o corpo e o contrato do servico (NovoRegistro), nao um objeto do monolito.
        Map<String, Object> corpo = new java.util.LinkedHashMap<>();
        corpo.put("quando", DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(solicitacao.quando()));
        corpo.put("usuario", e.usuario());
        corpo.put("perfil", e.perfil());
        corpo.put("acao", e.acao());
        corpo.put("recurso", e.recurso());
        corpo.put("recursoId", e.recursoId());
        corpo.put("pacienteId", e.pacienteId());
        corpo.put("detalhe", e.detalhe());
        cliente.post()
                .uri("/api/registros")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corpo)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public List<RegistroAuditado> recentes(Long pacienteId) {
        try {
            List<RegistroAuditado> lista = cliente.get()
                    .uri(uri -> uri.path("/api/registros").queryParamIfPresent("pacienteId",
                            java.util.Optional.ofNullable(pacienteId)).build())
                    .retrieve()
                    .body(LISTA);
            return lista == null ? List.of() : lista;
        } catch (RestClientException erro) {
            LOG.error("Servico de auditoria indisponivel na consulta: {}", erro.getMessage());
            throw new ServicoIndisponivelException(
                    "Serviço de auditoria indisponível no momento. Tente novamente em instantes.");
        }
    }
}
