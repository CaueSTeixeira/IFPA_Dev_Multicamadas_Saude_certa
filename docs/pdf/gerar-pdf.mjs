// Gera docs/SaudeCerta-Documentacao-Final.pdf a partir dos arquivos Markdown de docs/.
//
//   node docs/pdf/gerar-pdf.mjs
//
// Requisitos: Node 18+ e Microsoft Edge ou Google Chrome (para imprimir em PDF),
// e internet na primeira execucao (marked e mermaid vem do CDN jsDelivr, versoes fixas).
// O PDF e sempre gerado a partir dos .md: a documentacao tem uma fonte so.

import { readFileSync, writeFileSync, mkdirSync, existsSync, readdirSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const raiz = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');
const docs = join(raiz, 'docs');

const adrs = readdirSync(join(docs, 'adr'))
  .filter((f) => /^\d{4}-.*\.md$/.test(f) && !f.startsWith('0000'))
  .sort()
  .map((f) => `adr/${f}`);

const partes = ['documentacao-final.md', 'arquitetura.md', 'rastreabilidade.md', ...adrs, 'raio-x.md'];
const textos = partes.map((p) => ({ arquivo: `docs/${p}`, md: readFileSync(join(docs, p), 'utf8') }));

const html = `<!DOCTYPE html>
<html lang="pt-BR"><head><meta charset="utf-8">
<title>SaúdeCerta - Documentação final</title>
<script src="https://cdn.jsdelivr.net/npm/marked@15.0.12/marked.min.js"></script>
<script src="https://cdn.jsdelivr.net/npm/mermaid@11.4.1/dist/mermaid.min.js"></script>
<style>
  @page { size: A4; margin: 16mm 14mm 16mm 14mm; }
  body { font-family: "Segoe UI", Arial, sans-serif; font-size: 10pt; line-height: 1.45; color: #1d2733; }
  h1 { font-size: 18pt; color: #17406b; border-bottom: 2px solid #17406b; padding-bottom: 4px; margin-top: 0; }
  h2 { font-size: 13pt; color: #17406b; margin-top: 18px; }
  h3 { font-size: 11pt; color: #24384d; }
  .parte { break-before: page; }
  .parte:first-of-type { break-before: auto; }
  .origem { font-size: 8pt; color: #6b7785; margin: -2px 0 10px; }
  table { border-collapse: collapse; width: 100%; margin: 8px 0; font-size: 8.5pt; }
  th, td { border: 1px solid #c4ccd6; padding: 3px 6px; vertical-align: top; text-align: left; }
  th { background: #e8eef5; }
  tr { break-inside: avoid; }
  code { font-family: Consolas, monospace; font-size: 8.5pt; background: #f2f4f7; padding: 0 2px; }
  pre { background: #f2f4f7; padding: 6px 8px; font-size: 8.5pt; white-space: pre-wrap; break-inside: avoid; }
  pre code { background: none; }
  blockquote { border-left: 3px solid #c4ccd6; margin: 8px 0; padding: 2px 10px; color: #445; }
  .mermaid { text-align: center; break-inside: avoid; margin: 10px 0; }
  .mermaid svg { max-width: 100%; height: auto; max-height: 200mm; }
  a { color: #17406b; text-decoration: none; }
  #sumario ol { columns: 2; font-size: 9pt; }
</style></head>
<body>
<div id="conteudo"></div>
<script>
  const partes = ${JSON.stringify(textos).replaceAll('</', '<\\/')};
  const conteudo = document.getElementById('conteudo');
  const titulos = [];
  partes.forEach((p, i) => {
    const secao = document.createElement('section');
    secao.className = 'parte';
    secao.innerHTML = marked.parse(p.md);
    // Diagramas Mermaid: o bloco de codigo vira um <div class="mermaid">
    secao.querySelectorAll('pre > code.language-mermaid').forEach((c) => {
      const div = document.createElement('div');
      div.className = 'mermaid';
      div.textContent = c.textContent;
      c.parentElement.replaceWith(div);
    });
    // Links entre arquivos .md nao funcionam no PDF: viram texto
    secao.querySelectorAll('a[href]').forEach((a) => {
      if (!/^https?:/.test(a.getAttribute('href'))) a.replaceWith(...a.childNodes);
    });
    const h1 = secao.querySelector('h1');
    if (h1 && i > 0) {
      const origem = document.createElement('p');
      origem.className = 'origem';
      origem.textContent = 'Fonte: ' + p.arquivo;
      h1.after(origem);
      titulos.push(h1.textContent);
    }
    conteudo.append(secao);
  });
  // Sumario logo depois da secao 1 (documentacao-final)
  const sumario = document.createElement('section');
  sumario.id = 'sumario';
  sumario.innerHTML = '<h2>Partes seguintes deste documento</h2><ol start="8">' +
    titulos.map((t) => '<li>' + t.replace(/[<>&]/g, '') + '</li>').join('') + '</ol>';
  conteudo.firstElementChild.append(sumario);
  mermaid.initialize({ startOnLoad: false, theme: 'neutral', flowchart: { htmlLabels: true } });
  mermaid.run().then(() => { document.title += ' (pronto)'; });
</script>
</body></html>`;

const pastaSaida = join(raiz, 'target', 'pdf');
mkdirSync(pastaSaida, { recursive: true });
const arquivoHtml = join(pastaSaida, 'documentacao-final.html');
writeFileSync(arquivoHtml, html, 'utf8');

const navegadores = [
  process.env.NAVEGADOR,
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  '/usr/bin/google-chrome',
  '/usr/bin/chromium',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
].filter(Boolean);
const navegador = navegadores.find((n) => existsSync(n));
if (!navegador) {
  console.error('Nenhum Edge/Chrome encontrado. Abra ' + arquivoHtml + ' no navegador e use Imprimir > Salvar como PDF.');
  process.exit(1);
}

const pdf = join(docs, 'SaudeCerta-Documentacao-Final.pdf');
execFileSync(navegador, [
  '--headless=new', '--disable-gpu', '--no-pdf-header-footer', '--run-all-compositor-stages-before-draw',
  '--virtual-time-budget=30000', `--user-data-dir=${join(pastaSaida, 'perfil-navegador')}`,
  `--print-to-pdf=${pdf}`, pathToFileURL(arquivoHtml).href,
], { stdio: 'inherit' });
console.log('PDF gerado: ' + pdf);
