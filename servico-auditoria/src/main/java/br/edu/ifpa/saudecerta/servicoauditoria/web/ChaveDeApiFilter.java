package br.edu.ifpa.saudecerta.servicoauditoria.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Autenticacao entre servicos (ADR 0011): toda chamada a /api precisa do
 * cabecalho X-Api-Key com a chave compartilhada com o monolito.
 *
 * A chave vem de configuracao (variavel de ambiente AUDITORIA_CHAVE_API) e
 * nunca do codigo. Sem chave configurada o servico nem sobe: e melhor falhar
 * na inicializacao do que aceitar chamadas de qualquer um.
 */
@Component
public class ChaveDeApiFilter extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Api-Key";

    private final byte[] chaveEsperada;

    public ChaveDeApiFilter(@Value("${auditoria.chave-api:}") String chave) {
        if (chave == null || chave.isBlank()) {
            throw new IllegalStateException(
                    "Defina a chave entre servicos na variavel de ambiente AUDITORIA_CHAVE_API (ADR 0011).");
        }
        this.chaveEsperada = chave.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recebida = request.getHeader(CABECALHO);
        // Comparacao em tempo constante: nao revela quantos caracteres acertou.
        if (recebida == null
                || !MessageDigest.isEqual(chaveEsperada, recebida.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"title\":\"Chave de API ausente ou inválida\",\"status\":401}");
            return;
        }
        chain.doFilter(request, response);
    }
}
