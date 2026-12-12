// Portal do paciente (missao E3-4): as consultas do proprio paciente e o cancelamento de uma futura.
// A API so devolve as consultas de quem esta logado; esta tela nunca envia o id do paciente.

import { api } from '../api.js';
import { html, desenhar, dataPorExtenso, dataCurta, hora, etiqueta, avisar, abrirDialogo, mostrarErrosDeCampo } from '../util.js';

export function telaPortal(area) {
  desenhar(area, html`
    <header class="cabecalho"><div><h1>Minhas consultas</h1>
      <p class="subtitulo">Suas consultas marcadas e o histórico. Para marcar uma nova, fale com a recepção.</p></div></header>
    <div id="portal-conteudo" aria-live="polite"><p class="vazio">Carregando...</p></div>`);
  const conteudo = area.querySelector('#portal-conteudo');

  function tabela(titulo, consultas, vazio) {
    return html`<section class="quadro"><h2>${titulo}</h2>
      ${consultas.length === 0 ? html`<p class="vazio">${vazio}</p>` : html`
        <table class="tabela">
          <thead><tr><th scope="col">Data</th><th scope="col">Horário</th><th scope="col">Profissional</th>
            <th scope="col">Situação</th><th scope="col">Ações</th></tr></thead>
          <tbody>${consultas.map((c) => html`<tr>
            <td>${dataCurta(c.inicio)}</td>
            <td>${hora(c.inicio)}</td>
            <td>${c.profissional}${c.especialidade ? html` <small>(${c.especialidade})</small>` : ''}</td>
            <td>${etiqueta(c.status)}${c.motivoCancelamento ? html`<br><small>${c.motivoCancelamento}</small>` : ''}</td>
            <td>${c.podeCancelar ? html`<button type="button" class="botao botao-secundario" data-cancelar="${c.id}">Cancelar…</button>` : ''}</td>
          </tr>`)}</tbody>
        </table>`}
    </section>`;
  }

  function pedirCancelamento(c) {
    abrirDialogo(html`
      <div>
        <h2>Cancelar consulta</h2>
        <p class="dialogo-contexto">${dataPorExtenso(c.inicio)} às ${hora(c.inicio)}, com ${c.profissional}.</p>
        <form id="form-cancelar" class="cancelamento" novalidate>
          <label>Motivo do cancelamento
            <input name="motivo" maxlength="200" required>
          </label>
          <p class="erro-geral" data-erro-geral role="alert"></p>
          <div class="dialogo-acoes">
            <button type="button" class="botao botao-secundario" data-fechar>Voltar</button>
            <button type="submit" class="botao botao-perigo">Cancelar consulta</button>
          </div>
        </form>
      </div>`, (dialogo, fechar) => {
      const formulario = dialogo.querySelector('#form-cancelar');
      formulario.elements.motivo.focus();
      formulario.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        try {
          await api.cancelarMinhaConsulta(c.id, formulario.elements.motivo.value);
          fechar();
          avisar('Consulta cancelada.');
          carregar();
        } catch (e) {
          mostrarErrosDeCampo(formulario, e);
        }
      });
    });
  }

  async function carregar() {
    try {
      const consultas = await api.minhasConsultas();
      const agora = new Date();
      const futura = (c) => new Date(c.inicio) > agora && c.status !== 'CANCELADA';
      const proximas = consultas.filter(futura).reverse(); // a mais proxima primeiro
      const anteriores = consultas.filter((c) => !futura(c));
      desenhar(conteudo, html`
        ${tabela('Próximas consultas', proximas, 'Você não tem consultas marcadas.')}
        ${tabela('Histórico e cancelamentos', anteriores, 'Nenhuma consulta anterior.')}`);
      conteudo.querySelectorAll('[data-cancelar]').forEach((botao) => {
        const c = consultas.find((x) => String(x.id) === botao.dataset.cancelar);
        botao.addEventListener('click', () => pedirCancelamento(c));
      });
    } catch (erro) {
      desenhar(conteudo, html`<p class="vazio" role="alert">${erro.detalhe ?? erro.message}</p>`);
    }
  }

  carregar();
}
