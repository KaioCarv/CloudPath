-- Massa SINTÉTICA para o teste de carga (RNF04). Só para um banco descartável, nunca para dados reais.
-- Executar como superusuário, depois que a aplicação criou o esquema e as contas de demonstração.
begin;
\set org '''00000002-0000-4000-8000-000000000000'''
\set modelo '''00000000-0000-4000-8000-202500000001'''

-- 20 contas de analista, com a mesma senha de demonstração (CLOUDPATH_SEED_SENHA).
insert into usuario (id, organizacao_id, nome, email, senha_hash, ativo, criado_em, atualizado_em)
select gen_random_uuid(), u.organizacao_id, 'Carga ' || n, 'carga' || n || '@boreal.test', u.senha_hash, true, now(), now()
from usuario u, generate_series(1, 20) n
where u.email = 'analista@boreal.test';

insert into usuario_perfil (usuario_id, organizacao_id, perfil)
select id, organizacao_id, 'ANALISTA' from usuario where email like 'carga%@boreal.test';

create temporary table massa on commit drop as
select n, gen_random_uuid() as sistema_id, gen_random_uuid() as avaliacao_id, now() - n * interval '1 hour' as em
from generate_series(1, 1000) n;

insert into sistema (id, organizacao_id, nome, descricao, ambiente, criticidade, criado_em, atualizado_em)
select sistema_id, :org, 'Sistema de carga ' || lpad(n::text, 4, '0'), 'Dado sintético do teste de carga',
       (array['DESENVOLVIMENTO', 'HOMOLOGACAO', 'PRODUCAO'])[1 + n % 3], (array['BAIXA', 'MEDIA', 'ALTA', 'CRITICA'])[1 + n % 4], em, em
from massa;

insert into tecnologia_sistema (id, organizacao_id, sistema_id, tipo, nome, versao_tecnologia, criado_em, atualizado_em)
select gen_random_uuid(), :org, sistema_id, 'Linguagem', 'Tecnologia ' || t, '1.' || t, em, em
from massa, generate_series(1, 3) t;

insert into dependencia (id, organizacao_id, origem_id, destino_id, tipo, criticidade, descricao, criado_em, atualizado_em)
select gen_random_uuid(), :org, a.sistema_id, b.sistema_id, 'API', 'MEDIA', 'Dado sintético', a.em, a.em
from massa a join massa b on b.n in (a.n + 1, a.n + 7);

-- Uma avaliação concluída por sistema, no caminho DC5 = NÃO, DC7 = SIM, DC9 = NÃO → Retire.
insert into avaliacao (id, organizacao_id, sistema_id, modelo_id, autor_id, snapshot_ativo, criada_em, atualizada_em)
select avaliacao_id, :org, sistema_id, :modelo, (select id from usuario where email = 'carga1@boreal.test'),
       jsonb_build_object('nome', 'Sistema de carga ' || lpad(n::text, 4, '0'), 'ambiente', 'PRODUCAO', 'descricao', 'Dado sintético do teste de carga',
                          'arquitetura', null, 'criticidade', 'ALTA', 'dependentes', '[]'::jsonb, 'tecnologias', '[]'::jsonb, 'dependencias', '[]'::jsonb), em, em
from massa;

insert into resposta (organizacao_id, avaliacao_id, modelo_id, no_id, valor, respondida_em)
select :org, m.avaliacao_id, :modelo, no.id, r.valor, m.em
from massa m, (values ('DC5', 'NAO'), ('DC7', 'SIM'), ('DC9', 'NAO')) r (codigo, valor)
join no_decisao no on no.codigo = r.codigo and no.modelo_id = :modelo;

insert into recomendacao (id, organizacao_id, avaliacao_id, estrategia, caminho_json, justificativa, criada_em)
select gen_random_uuid(), :org, avaliacao_id, 'RETIRE',
       '[{"criterio":"DC5","resposta":"NAO"},{"criterio":"DC7","resposta":"SIM"},{"criterio":"DC9","resposta":"NAO"}]',
       'No modelo WER-2025-v1, as respostas DC5 = Não, DC7 = Sim, DC9 = Não levam a Retire.', em
from massa;

update avaliacao a set status = 'CONCLUIDA', concluida_em = m.em, restricao_conhecida = 'NAO' from massa m where a.id = m.avaliacao_id;

insert into auditoria (id, organizacao_id, acao, ocorrida_em)
select gen_random_uuid(), :org, 'CARGA_SINTETICA', now() - n * interval '1 minute' from generate_series(1, 50000) n;
commit;
analyze;
