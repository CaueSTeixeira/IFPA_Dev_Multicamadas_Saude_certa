package br.edu.ifpa.saudecerta.servicoauditoria.web;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.edu.ifpa.saudecerta.servicoauditoria.aplicacao.NovoRegistro;
import br.edu.ifpa.saudecerta.servicoauditoria.aplicacao.RegistroResposta;
import br.edu.ifpa.saudecerta.servicoauditoria.aplicacao.RegistroService;
import jakarta.validation.Valid;

/** API propria do servico. Quem chama e o monolito, nunca o navegador. */
@RestController
@RequestMapping("/api/registros")
public class RegistroController {

    private final RegistroService registros;

    public RegistroController(RegistroService registros) {
        this.registros = registros;
    }

    @PostMapping
    public ResponseEntity<RegistroResposta> registrar(@Valid @RequestBody NovoRegistro novo) {
        RegistroResposta criado = registros.registrar(novo);
        return ResponseEntity.created(URI.create("/api/registros/" + criado.id())).body(criado);
    }

    /** Ultimos 200 registros; com pacienteId, apenas os que tocam aquele paciente. */
    @GetMapping
    public List<RegistroResposta> recentes(@RequestParam(required = false) Long pacienteId) {
        return registros.recentes(pacienteId);
    }
}
