package br.edu.ifpa.saudecerta.prontuario.aplicacao;
import java.util.List;
import br.edu.ifpa.saudecerta.prontuario.dominio.Prescricao;
/** Porta somente de inserção e leitura; não há exclusão ou edição. */
public interface PrescricaoRepositorio {
    Prescricao salvar(Prescricao prescricao);
    List<Prescricao> doAtendimento(Long atendimentoId);
}
