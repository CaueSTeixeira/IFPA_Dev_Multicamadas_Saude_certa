package br.edu.ifpa.saudecerta.agenda.adaptador.web;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import br.edu.ifpa.saudecerta.agenda.adaptador.web.AgendaController.Cancelamento;
import br.edu.ifpa.saudecerta.agenda.aplicacao.ConsultaDoPortal;
import br.edu.ifpa.saudecerta.agenda.aplicacao.PortalDoPacienteService;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioAtual;
import jakarta.validation.Valid;

/**
 * Portal do paciente (missao E3-4). Acesso so do perfil PACIENTE (SecurityConfig).
 * Nenhuma rota recebe o pacienteId: ele vem sempre do token.
 */
@RestController
public class PortalController {

    private final PortalDoPacienteService portal;

    public PortalController(PortalDoPacienteService portal) {
        this.portal = portal;
    }

    @GetMapping("/api/portal/consultas")
    public List<ConsultaDoPortal> minhasConsultas(@AuthenticationPrincipal Jwt token) {
        return portal.minhasConsultas(UsuarioAtual.de(token));
    }

    @PostMapping("/api/portal/consultas/{id}/cancelamento")
    public ConsultaDoPortal cancelar(@PathVariable Long id, @Valid @RequestBody Cancelamento dados,
            @AuthenticationPrincipal Jwt token) {
        return portal.cancelar(id, dados.motivo(), UsuarioAtual.de(token));
    }
}
