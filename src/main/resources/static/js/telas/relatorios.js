import { api } from '../api.js';
import { html, desenhar, hojeISO, somarDias, dataCurta, SITUACOES } from '../util.js';

export function telaRelatorios(area) {
  const hoje = hojeISO();
  desenhar(area, html`
    <header class="cabecalho"><div><h1>Relatórios</h1>
      <p class="subtitulo">Totais de consultas por período, situação, profissional e especialidade.</p></div></header>
    <section class="quadro">
      <h2>Período</h2>
      <form id="filtro-relatorio">
        <div class="par">
          <label>De <input type="date" name="de" value="${somarDias(hoje, -29)}" required></label>
          <label>Até <input type="date" name="ate" value="${hoje}" required></label>
          <button type="submit" class="botao">Gerar relatório</button>
        </div>
        <p class="subtitulo">Datas inclusivas. Período máximo de um ano.</p>
      </form>
    </section>
    <div id="resultado-relatorio" aria-live="polite"></div>`);
  const formulario = area.querySelector('#filtro-relatorio');
  const resultado = area.querySelector('#resultado-relatorio');
  const botao = formulario.querySelector('button');

  function tabela(titulo, coluna, linhas) {
    return html`<section class="quadro"><h2>${titulo}</h2>
      ${linhas.length === 0 ? html`<p class="vazio">Nenhum registro no período.</p>` : html`
        <table class="tabela"><thead><tr><th scope="col">${coluna}</th><th scope="col">Total</th></tr></thead>
        <tbody>${linhas.map(([nome, total]) => html`<tr><td>${nome}</td><td>${total}</td></tr>`)}</tbody></table>`}
    </section>`;
  }

  async function gerar() {
    botao.disabled = true;
    desenhar(resultado, html`<p class="vazio">Consultando...</p>`);
    try {
      const r = await api.relatorioDeConsultas(formulario.elements.de.value, formulario.elements.ate.value);
      desenhar(resultado, html`
        <p class="subtitulo">${dataCurta(r.de)} a ${dataCurta(r.ate)}</p>
        <div class="indicadores"><div class="indicador"><b>${r.total}</b><span>Total de consultas</span></div></div>
        ${r.total === 0 ? html`<p class="vazio">Nenhuma consulta encontrada no período.</p>` : ''}
        ${tabela('Por situação', 'Situação', Object.entries(r.porSituacao).map(([s, total]) => [SITUACOES[s] ?? s, total]))}
        ${tabela('Por profissional', 'Profissional', r.porProfissional.map(p => [`${p.profissional} (#${p.profissionalId})`, p.total]))}
        ${tabela('Por especialidade', 'Especialidade', r.porEspecialidade.map(e => [e.especialidade, e.total]))}`);
    } catch (erro) {
      desenhar(resultado, html`<p class="vazio" role="alert">${erro.detalhe ?? erro.message}</p>`);
    } finally {
      botao.disabled = false;
    }
  }
  formulario.addEventListener('submit', (evento) => { evento.preventDefault(); gerar(); });
  gerar();
}
