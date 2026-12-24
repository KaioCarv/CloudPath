// Teste de carga do RNF04: 20 usuários simultâneos e p95 de até 2 s nas operações comuns. Uso em docs/testing/CARGA.md.
import http from 'k6/http'
import { check, sleep } from 'k6'
import exec from 'k6/execution'

const URL = __ENV.CLOUDPATH_URL || 'http://frontend:8080'
const SENHA = __ENV.CLOUDPATH_SEED_SENHA
const USUARIOS = 20 // Contas criadas por massa.sql.
const PAUSA = Number(__ENV.PAUSA || 1) // Segundos entre as telas. 0 mede o limite, não o uso real.
const MODELO = '00000000-0000-4000-8000-202500000001'
const LEITURAS = ['listar sistemas', 'buscar sistema', 'abrir sistema', 'listar tecnologias', 'listar dependências',
  'avaliações do sistema', 'listar avaliações', 'próximo critério', 'relatório']
const ESCRITAS = ['criar sistema', 'alterar sistema', 'incluir tecnologia', 'criar avaliação', 'responder critério', 'concluir avaliação']
const OPERACOES = [...LEITURAS, ...ESCRITAS]

export const options = {
  scenarios: { uso: { executor: 'constant-vus', vus: USUARIOS, duration: __ENV.DURACAO || '3m' } },
  summaryTrendStats: ['count', 'med', 'p(95)', 'p(99)', 'max'],
  thresholds: {
    checks: ['rate==1'],
    'http_req_duration{tipo:comum}': ['p(95)<=2000'],
    'http_req_duration{operacao:entrar}': ['max>=0'], // Só para aparecer no resumo: o custo do hash da senha é proposital.
    ...Object.fromEntries(OPERACOES.map((o) => [`http_req_duration{operacao:${o}}`, ['p(95)<=2000']])),
  },
}

// Os cookies são Secure e o ambiente local é HTTP: o k6 não os reenviaria sozinho.
const cookies = {}

function chamar(operacao, metodo, caminho, corpo, esperado = 200, tipo = 'comum') {
  const headers = { Cookie: Object.entries(cookies).map((c) => c.join('=')).join('; ') }
  if (corpo) headers['Content-Type'] = 'application/json'
  if (metodo !== 'GET') headers['X-XSRF-TOKEN'] = cookies['__Host-XSRF-TOKEN'] || ''
  const r = http.request(metodo, URL + caminho, corpo ? JSON.stringify(corpo) : null, {
    headers, jar: new http.CookieJar(), tags: { operacao, tipo, name: operacao },
  })
  for (const [nome, valores] of Object.entries(r.cookies)) cookies[nome] = valores[valores.length - 1].value
  if (!check(r, { 'status esperado': (x) => x.status === esperado })) {
    console.error(`${operacao}: HTTP ${r.status}`)
    exec.test.abort('Resposta inesperada: a medição não seria válida.')
  }
  if (r.timings.duration > 1000) console.warn(`${new Date().toISOString()} ${operacao}: ${Math.round(r.timings.duration)} ms`)
  return r.body && (r.headers['Content-Type'] || '').includes('json') ? r.json() : null
}

const pensar = () => PAUSA && sleep(PAUSA * (0.5 + Math.random()))

function entrar() {
  chamar('csrf', 'GET', '/api/auth/csrf', null, 204, 'sessao')
  chamar('entrar', 'POST', '/api/auth/login', { email: `carga${exec.vu.idInTest}@boreal.test`, senha: SENHA }, 204, 'sessao')
  chamar('csrf', 'GET', '/api/auth/csrf', null, 204, 'sessao')
}

export default function () {
  if (exec.vu.iterationInScenario === 0) entrar()

  chamar('listar sistemas', 'GET', `/api/sistemas?page=${Math.floor(Math.random() * 40)}&size=20`)
  pensar()
  const nome = `Sistema de carga ${String(1 + Math.floor(Math.random() * 1000)).padStart(4, '0')}`
  const achado = chamar('buscar sistema', 'GET', `/api/sistemas?nome=${encodeURIComponent(nome)}`).itens[0]
  pensar()
  chamar('abrir sistema', 'GET', `/api/sistemas/${achado.id}`)
  chamar('listar tecnologias', 'GET', `/api/sistemas/${achado.id}/tecnologias`)
  chamar('listar dependências', 'GET', `/api/sistemas/${achado.id}/dependencias`)
  chamar('avaliações do sistema', 'GET', `/api/sistemas/${achado.id}/avaliacoes`)
  pensar()

  const novo = chamar('criar sistema', 'POST', '/api/sistemas',
    { nome: `Criado na carga ${exec.vu.idInTest}-${exec.vu.iterationInScenario}`, descricao: 'Dado sintético do teste de carga', ambiente: 'PRODUCAO', criticidade: 'ALTA' }, 201)
  pensar()
  chamar('incluir tecnologia', 'POST', `/api/sistemas/${novo.id}/tecnologias`, { tipo: 'Linguagem', nome: 'COBOL' }, 201)
  const atual = chamar('abrir sistema', 'GET', `/api/sistemas/${novo.id}`)
  chamar('alterar sistema', 'PATCH', `/api/sistemas/${novo.id}`, { versao: atual.versao, descricao: 'Dado sintético alterado' })
  pensar()

  let a = chamar('criar avaliação', 'POST', `/api/sistemas/${novo.id}/avaliacoes`, { modeloId: MODELO }, 201)
  for (const [dc, valor] of [['DC5', 'NAO'], ['DC7', 'SIM'], ['DC9', 'NAO']]) {
    pensar()
    chamar('próximo critério', 'GET', `/api/avaliacoes/${a.id}/proximo`)
    a = chamar('responder critério', 'PUT', `/api/avaliacoes/${a.id}/respostas/${dc}`, { versao: a.versao, valor, justificativa: 'Dado sintético' })
  }
  a = chamar('concluir avaliação', 'POST', `/api/avaliacoes/${a.id}/concluir`, { versao: a.versao, restricaoConhecida: 'NAO' })
  check(a, { 'recomendação Retire': (x) => x.recomendacao.estrategia === 'RETIRE' })
  pensar()
  chamar('relatório', 'GET', `/api/avaliacoes/${a.id}/relatorio`)
  chamar('listar avaliações', 'GET', '/api/avaliacoes?size=20')
  pensar()
}

export function handleSummary(dados) {
  const n = (v) => String(Math.round(v)).padStart(6)
  const linha = (rotulo, filtro) => {
    const v = dados.metrics[`http_req_duration{${filtro}}`]?.values
    return v && v.count ? `${rotulo.padEnd(24)}${n(v.count)}${n(v.med)}${n(v['p(95)'])}${n(v['p(99)'])}${n(v.max)}` : `${rotulo.padEnd(24)} sem amostras`
  }
  const reprovados = Object.entries(dados.metrics).filter(([, m]) => Object.values(m.thresholds || {}).some((t) => !t.ok)).map(([k]) => k)
  return {
    stdout: [
      '', `${USUARIOS} usuários simultâneos, pausa média ${PAUSA} s. Tempos em ms.`,
      `${'Operação'.padEnd(24)}     n   p50   p95   p99   máx`,
      linha('TODAS AS COMUNS', 'tipo:comum'), ...OPERACOES.map((o) => linha(o, `operacao:${o}`)), linha('entrar (à parte)', 'operacao:entrar'),
      `Vazão: ${dados.metrics.http_reqs.values.rate.toFixed(1)} req/s. Verificações corretas: ${(dados.metrics.checks.values.rate * 100).toFixed(2)}%.`,
      reprovados.length ? `REPROVADO: ${reprovados.join(', ')}` : 'APROVADO: p95 de até 2 s em todas as operações comuns.', '',
    ].join('\n'),
  }
}
