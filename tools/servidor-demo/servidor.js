// Servidor de DEMONSTRAÇÃO do Hemare Mobile.
// NÃO é o backend do site: só devolve, no mesmo formato do docs/API.md, as rotas públicas que o app usa
// (/saude, /locais, /hospital/estoque-publico, /noticias/feed, /auth/login) e um CRUD de mutirões protegido
// por token (GET, POST, PUT e DELETE), guardado em dados-demo.json (apague o arquivo para recomeçar). Serve para mostrar a integração
// do app com uma API HTTP/JSON sem precisar de PostgreSQL. Sem dependências: node servidor.js [porta]
const http = require('http');
const fs = require('fs');
const path = require('path');
const ARQUIVO = path.join(__dirname, 'dados-demo.json');

const PORTA = Number(process.argv[2] || process.env.PORT || 3000);
const agora = Date.now();
const h = (n) => new Date(agora - n * 3600 * 1000).toISOString();

const LOCAIS = [
    { id: 9001, nome: '[DEMO] Hemocentro Central do Servidor', cidade: 'Recife', estado: 'PE', endereco: 'Rua da Demonstração, 100', telefone: '(81) 3000-0001', tipo: 'hemocentro' },
    { id: 9002, nome: '[DEMO] Banco de Sangue Norte', cidade: 'Natal', estado: 'RN', endereco: 'Av. Exemplo, 200', telefone: '(84) 3000-0002', tipo: 'hemocentro' },
    { id: 9003, nome: '[DEMO] Hospital Escola Sul', cidade: 'Porto Alegre', estado: 'RS', endereco: 'Rua Teste, 300', telefone: null, tipo: 'hospital' }
];

const ESTOQUE = [
    { hospital: '[DEMO] Hospital Escola Sul', cidade: 'Porto Alegre', estado: 'RS', tipo_sanguineo: 'O-', nivel: 'emergencia', atualizado_em: h(2) },
    { hospital: '[DEMO] Hospital Escola Sul', cidade: 'Porto Alegre', estado: 'RS', tipo_sanguineo: 'A+', nivel: 'estavel', atualizado_em: h(2) },
    { hospital: '[DEMO] Banco de Sangue Norte', cidade: 'Natal', estado: 'RN', tipo_sanguineo: 'B-', nivel: 'critico', atualizado_em: h(5) },
    { hospital: '[DEMO] Banco de Sangue Norte', cidade: 'Natal', estado: 'RN', tipo_sanguineo: 'O+', nivel: 'alerta', atualizado_em: h(5) }
];

const NOTICIAS = [
    { id: 1, titulo: 'Servidor de demonstração: estoque de sangue O- em emergência no Sul', resumo: 'Notícia de teste enviada pela API de demonstração para provar a integração do app.', fonte: 'Servidor demo', url: 'https://www.gov.br/saude/pt-br', imagem: null, categoria: 'estoque', uf: 'RS', publicadaEm: h(1) },
    { id: 2, titulo: 'Servidor de demonstração: campanha de doação de sangue começa na semana que vem', resumo: 'Segunda notícia de teste, vinda do JSON da rota /noticias/feed.', fonte: 'Servidor demo', url: 'https://www.gov.br/saude/pt-br', imagem: null, categoria: 'campanhas', uf: 'RN', publicadaEm: h(6) },
    { id: 3, titulo: 'Servidor de demonstração: o que fazer antes de doar sangue pela primeira vez', resumo: 'Terceira notícia de teste.', fonte: 'Servidor demo', url: 'https://www.gov.br/saude/pt-br', imagem: null, categoria: 'doacao', uf: null, publicadaEm: h(30) }
];

const CATEGORIAS = [
    { id: 'doacao', rotulo: 'Doação de sangue' }, { id: 'estoque', rotulo: 'Estoques e urgência' },
    { id: 'campanhas', rotulo: 'Campanhas' }, { id: 'orgaos', rotulo: 'Órgãos, medula e leite' }, { id: 'saude', rotulo: 'Saúde' }
];

// Contas fictícias do app (as mesmas dos dados de exemplo), mais a conta de teste do servidor.
const CONTAS = {
    'demo@hemare.com': { senha: 'demo12345', nome: 'Conta de Demonstração', tipo: 'doador' },
    'doador@hemare.com': { senha: 'doador123', nome: 'Maria (demonstração)', tipo: 'doador' }
};
let salvos = {};
try { salvos = JSON.parse(fs.readFileSync(ARQUIVO, 'utf8')); } catch (e) { /* primeira execução */ }
const TOKENS = new Map(salvos.tokens || []);        // token -> e-mail
const mutiroes = salvos.mutiroes || [];             // { id, dono, nome, descricao, criadoEm }
const convidados = salvos.convidados || [];         // { id, dono, mutiraoId, nome, observacao, doou, criadoEm }
let proximoId = salvos.proximoId || 1;

/** Grava tudo para o servidor poder ser reiniciado sem perder os mutirões. */
function guardar() {
    fs.writeFileSync(ARQUIVO, JSON.stringify({ tokens: [...TOKENS], mutiroes, convidados, proximoId }));
}

function lerCorpo(req, pronto) {
    let corpo = '';
    req.on('data', (d) => { corpo += d; if (corpo.length > 10000) req.destroy(); });
    req.on('end', () => {
        let dados = {};
        try { dados = JSON.parse(corpo || '{}'); } catch (e) { /* corpo inválido */ }
        pronto(dados || {});
    });
}

const publico = ({ dono, ...resto }) => resto; // o dono não precisa voltar na resposta

/** Rotas de mutirões e convidados. Devolve true se tratou o pedido. */
function crudDeMutiroes(req, res, rota) {
    const lista = rota.match(/^\/mutiroes$/);
    const um = rota.match(/^\/mutiroes\/([^/]+)$/);
    const doMutirao = rota.match(/^\/mutiroes\/([^/]+)\/convidados$/);
    const convidado = rota.match(/^\/convidados\/([^/]+)$/);
    if (!lista && !um && !doMutirao && !convidado) return false;

    const dono = TOKENS.get((req.headers.authorization || '').replace(/^Bearer /, ''));
    if (!dono) { json(res, 401, { erro: 'Sessão da API inválida. Saia e entre de novo.' }); return true; }
    const meu = (itens, id) => itens.find((i) => i.id === id && i.dono === dono);
    const naoAchou = () => json(res, 404, { erro: 'Registro não encontrado no servidor.' });

    if (lista && req.method === 'GET') {
        json(res, 200, mutiroes.filter((m) => m.dono === dono).reverse().map(publico));
    } else if (lista && req.method === 'POST') {
        lerCorpo(req, (d) => {
            if (!String(d.nome || '').trim()) return json(res, 400, { erro: 'Informe o nome do mutirão.' });
            // o aparelho cria o id (funciona sem conexão); repetir o envio não duplica
            const id = String(d.id || proximoId++);
            const existente = mutiroes.find((m) => m.id === id);
            if (existente && existente.dono !== dono) return json(res, 409, { erro: 'Identificador já usado.' });
            const novo = existente || { id, dono, criadoEm: d.criadoEm || Date.now() };
            Object.assign(novo, { nome: d.nome, descricao: d.descricao || '' });
            if (!existente) mutiroes.push(novo);
            guardar();
            json(res, 201, publico(novo));
        });
    } else if (um && req.method === 'PUT') {
        lerCorpo(req, (d) => {
            const m = meu(mutiroes, um[1]);
            if (!m) return naoAchou();
            Object.assign(m, { nome: d.nome, descricao: d.descricao || '' });
            guardar();
            json(res, 200, publico(m));
        });
    } else if (um && req.method === 'DELETE') {
        const m = meu(mutiroes, um[1]);
        if (!m) { naoAchou(); return true; }
        mutiroes.splice(mutiroes.indexOf(m), 1);
        for (let i = convidados.length - 1; i >= 0; i--) if (convidados[i].mutiraoId === m.id) convidados.splice(i, 1);
        guardar();
        json(res, 200, {});
    } else if (doMutirao && req.method === 'GET') {
        json(res, 200, convidados.filter((c) => c.dono === dono && c.mutiraoId === doMutirao[1]).reverse().map(publico));
    } else if (doMutirao && req.method === 'POST') {
        lerCorpo(req, (d) => {
            if (!meu(mutiroes, doMutirao[1])) return naoAchou();
            const id = String(d.id || proximoId++);
            const existente = convidados.find((c) => c.id === id);
            if (existente && existente.dono !== dono) return json(res, 409, { erro: 'Identificador já usado.' });
            const novo = existente || { id, dono, mutiraoId: doMutirao[1], criadoEm: d.criadoEm || Date.now() };
            Object.assign(novo, { nome: d.nome, observacao: d.observacao || '', doou: !!d.doou });
            if (!existente) convidados.push(novo);
            guardar();
            json(res, 201, publico(novo));
        });
    } else if (convidado && req.method === 'PUT') {
        lerCorpo(req, (d) => {
            const c = meu(convidados, convidado[1]);
            if (!c) return naoAchou();
            Object.assign(c, { nome: d.nome, observacao: d.observacao || '', doou: !!d.doou });
            guardar();
            json(res, 200, publico(c));
        });
    } else if (convidado && req.method === 'DELETE') {
        const c = meu(convidados, convidado[1]);
        if (!c) { naoAchou(); return true; }
        convidados.splice(convidados.indexOf(c), 1);
        guardar();
        json(res, 200, {});
    } else {
        json(res, 405, { erro: 'Método não permitido nesta rota.' });
    }
    return true;
}

function json(res, codigo, corpo) {
    res.writeHead(codigo, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify(corpo));
}

const servidor = http.createServer((req, res) => {
    const url = new URL(req.url, 'http://localhost');
    console.log(new Date().toLocaleTimeString(), req.method, req.url);
    const rota = url.pathname;

    if (req.method === 'GET' && rota === '/saude') return json(res, 200, { ok: true, modo: 'demonstracao' });
    if (req.method === 'GET' && rota === '/locais') return json(res, 200, LOCAIS);
    if (req.method === 'GET' && rota === '/hospital/estoque-publico') return json(res, 200, ESTOQUE);
    if (req.method === 'GET' && rota === '/noticias/feed') {
        const pagina = Number(url.searchParams.get('pagina') || 1);
        return json(res, 200, {
            itens: pagina === 1 ? NOTICIAS : [], total: NOTICIAS.length, pagina, porPagina: 20, temMais: false,
            categorias: CATEGORIAS.map((c) => ({ ...c, total: NOTICIAS.filter((n) => n.categoria === c.id).length })),
            atualizadoEm: h(0)
        });
    }
    if (req.method === 'POST' && rota === '/auth/login') {
        lerCorpo(req, (dados) => {
            const conta = CONTAS[dados.email];
            if (!conta || conta.senha !== dados.senha) return json(res, 401, { erro: 'E-mail ou senha incorretos.' });
            const token = require('crypto').randomBytes(24).toString('hex');
            TOKENS.set(token, dados.email);
            guardar();
            json(res, 200, {
                mensagem: 'Login realizado!', token, expiraEm: h(-1),
                usuario: { id: 1, nome: conta.nome, email: dados.email, tipo: conta.tipo }
            });
        });
        return;
    }
    if (crudDeMutiroes(req, res, rota)) return;
    return json(res, 404, { erro: 'Rota não existe neste servidor de demonstração.' });
});

servidor.listen(PORTA, '0.0.0.0', () => {
    console.log('Servidor de DEMONSTRAÇÃO do Hemare em http://localhost:' + PORTA);
    console.log('No emulador Android use: http://10.0.2.2:' + PORTA);
    console.log('Login de teste: demo@hemare.com / demo12345');
});
