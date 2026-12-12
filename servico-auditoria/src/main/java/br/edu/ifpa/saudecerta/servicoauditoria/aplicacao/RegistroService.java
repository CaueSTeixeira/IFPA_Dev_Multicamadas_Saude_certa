package br.edu.ifpa.saudecerta.servicoauditoria.aplicacao;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ifpa.saudecerta.servicoauditoria.modelo.RegistroDeAuditoria;
import br.edu.ifpa.saudecerta.servicoauditoria.persistencia.RegistroDeAuditoriaRepository;

/** Casos de uso do servico: anexar um registro e consultar a trilha. Nao ha alterar nem excluir. */
@Service
@Transactional
public class RegistroService {

    private final RegistroDeAuditoriaRepository registros;

    public RegistroService(RegistroDeAuditoriaRepository registros) {
        this.registros = registros;
    }

    public RegistroResposta registrar(NovoRegistro novo) {
        RegistroDeAuditoria salvo = registros.save(new RegistroDeAuditoria(novo.quando(),
                limitar(novo.usuario(), 60), novo.perfil(), novo.acao(), novo.recurso(), novo.recursoId(),
                novo.pacienteId(), limitar(novo.detalhe(), 300)));
        return RegistroResposta.de(salvo);
    }

    @Transactional(readOnly = true)
    public List<RegistroResposta> recentes(Long pacienteId) {
        List<RegistroDeAuditoria> lista = pacienteId == null
                ? registros.findTop200ByOrderByQuandoDescIdDesc()
                : registros.findTop200ByPacienteIdOrderByQuandoDescIdDesc(pacienteId);
        return lista.stream().map(RegistroResposta::de).toList();
    }

    /** Texto livre longo demais e cortado, nao recusado: melhor um registro parcial que nenhum. */
    private static String limitar(String texto, int tamanho) {
        return texto == null || texto.length() <= tamanho ? texto : texto.substring(0, tamanho);
    }
}
