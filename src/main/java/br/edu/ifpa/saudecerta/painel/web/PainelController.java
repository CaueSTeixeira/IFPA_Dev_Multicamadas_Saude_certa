package br.edu.ifpa.saudecerta.painel.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.edu.ifpa.saudecerta.painel.aplicacao.PainelDoDia;
import br.edu.ifpa.saudecerta.painel.aplicacao.PainelService;
import br.edu.ifpa.saudecerta.painel.dominio.RelatorioConsultas;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioAtual;

@RestController
public class PainelController {

    private final PainelService painel;

    public PainelController(PainelService painel) {
        this.painel = painel;
    }

    @GetMapping("/api/painel")
    public PainelDoDia hoje(@AuthenticationPrincipal Jwt token) {
        return painel.hoje(UsuarioAtual.de(token));
    }

    /** E3-3: acesso ADMIN garantido pelo SecurityConfig. */
    @GetMapping("/api/relatorios/consultas")
    public RelatorioConsultas relatorio(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return painel.relatorioDeConsultas(de, ate);
    }
}
