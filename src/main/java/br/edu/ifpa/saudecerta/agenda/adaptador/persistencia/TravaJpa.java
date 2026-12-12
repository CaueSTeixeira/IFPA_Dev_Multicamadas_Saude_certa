package br.edu.ifpa.saudecerta.agenda.adaptador.persistencia;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Uma linha por agenda que ja foi travada alguma vez ("profissional:3",
 * "paciente:12"). A linha nao guarda dado nenhum: serve so para o
 * SELECT ... FOR UPDATE ter o que bloquear (ADR 0013).
 */
@Entity
@Table(name = "agenda_trava")
public class TravaJpa {

    @Id
    private String chave;

    protected TravaJpa() {
    }

    TravaJpa(String chave) {
        this.chave = chave;
    }

    public String getChave() {
        return chave;
    }
}
