-- Modelo de decisão versionado. RF14, RN01; PDF seções 6, 7 e 11; ADRs 0001, 0005 e 0006.

create table modelo_decisao (
    id             uuid primary key,
    -- Nulo: modelo global, visível a todas as organizações e somente leitura (D1).
    organizacao_id uuid references organizacao (id),
    identificador  varchar(60)   not null check (identificador ~ '^[A-Za-z0-9][A-Za-z0-9._-]{2,59}$'),
    descricao      varchar(2000) not null check (btrim(descricao) <> ''),
    modelo_base_id uuid references modelo_decisao (id),
    status         varchar(10)   not null default 'RASCUNHO' check (status in ('RASCUNHO', 'PUBLICADO')),
    no_inicial_id  uuid,
    publicado_em   timestamptz,
    criado_em      timestamptz   not null,
    atualizado_em  timestamptz   not null,
    versao         bigint        not null default 0,
    check ((status = 'PUBLICADO') = (publicado_em is not null)),
    check (status = 'RASCUNHO' or no_inicial_id is not null)
);
create unique index modelo_decisao_identificador_uk
    on modelo_decisao (organizacao_id, lower(identificador)) nulls not distinct;

-- A organização dos nós e das transições é a do modelo; repeti-la aqui permitiria divergência (ADR 0006).
create table no_decisao (
    id         uuid primary key default gen_random_uuid(),
    modelo_id  uuid        not null references modelo_decisao (id),
    tipo       varchar(10) not null,
    codigo     varchar(20) not null,
    dimensao   varchar(80)  check (btrim(dimensao) <> ''),
    pergunta   varchar(500) check (btrim(pergunta) <> ''),
    estrategia varchar(20),
    constraint no_decisao_modelo_uk unique (modelo_id, id),
    constraint no_decisao_codigo_uk unique (modelo_id, codigo),
    constraint no_decisao_tipo_ck check (case tipo
        when 'CRITERIO' then codigo ~ '^DC[1-9][0-9]{0,2}$' and dimensao is not null and pergunta is not null
                             and estrategia is null
        when 'ESTRATEGIA' then coalesce(estrategia = codigo and estrategia in (
                                   'REHOST', 'REPLATFORM', 'REFACTOR', 'REARCHITECT', 'REPURCHASE', 'RETAIN', 'RETIRE'), false)
                               and dimensao is null and pergunta is null
        else false end)
);

create table transicao (
    id            uuid primary key default gen_random_uuid(),
    modelo_id     uuid       not null references modelo_decisao (id),
    origem_no_id  uuid       not null,
    resposta      varchar(3) not null check (resposta in ('SIM', 'NAO')),
    destino_no_id uuid       not null,
    constraint transicao_resposta_uk unique (origem_no_id, resposta),
    constraint transicao_origem_fk  foreign key (modelo_id, origem_no_id)  references no_decisao (modelo_id, id),
    constraint transicao_destino_fk foreign key (modelo_id, destino_no_id) references no_decisao (modelo_id, id)
);
create index transicao_origem_ix  on transicao (modelo_id, origem_no_id);
create index transicao_destino_ix on transicao (modelo_id, destino_no_id);

alter table modelo_decisao add constraint modelo_decisao_inicial_fk
    foreign key (id, no_inicial_id) references no_decisao (modelo_id, id);

-- Imutabilidade do modelo publicado, também para o dono das tabelas (ADR 0005).
create function proteger_modelo_decisao() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if tg_op = 'INSERT' then
        if new.status <> 'RASCUNHO' then
            raise exception 'Modelo nasce como rascunho' using errcode = '42501';
        end if;
        if new.modelo_base_id is not null and not exists (
                select 1 from public.modelo_decisao m where m.id = new.modelo_base_id and m.status = 'PUBLICADO') then
            raise exception 'Modelo de base inexistente ou não publicado' using errcode = '42501';
        end if;
        return new;
    end if;
    if old.status <> 'RASCUNHO' then
        raise exception 'Modelo publicado é imutável' using errcode = '42501';
    end if;
    return case tg_op when 'DELETE' then old else new end;
end $$;

create trigger modelo_decisao_imutavel
    before insert or update or delete on modelo_decisao
    for each row execute function proteger_modelo_decisao();

-- O bloqueio compartilhado faz a publicação esperar as edições em curso, e vice-versa.
create function exigir_modelo_em_rascunho(p_modelo_id uuid) returns void
language plpgsql
set search_path = ''
as $$
declare
    v_status varchar;
begin
    select m.status into v_status from public.modelo_decisao m where m.id = p_modelo_id for share;
    if v_status is distinct from 'RASCUNHO' then
        raise exception 'Conteúdo de modelo publicado é imutável' using errcode = '42501';
    end if;
end $$;

create function proteger_conteudo_do_modelo() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if tg_op <> 'INSERT' then
        perform public.exigir_modelo_em_rascunho(old.modelo_id);
    end if;
    if tg_op <> 'DELETE' then
        perform public.exigir_modelo_em_rascunho(new.modelo_id);
        return new;
    end if;
    return old;
end $$;

create trigger no_decisao_imutavel
    before insert or update or delete on no_decisao
    for each row execute function proteger_conteudo_do_modelo();
create trigger transicao_imutavel
    before insert or update or delete on transicao
    for each row execute function proteger_conteudo_do_modelo();

create trigger modelo_decisao_sem_truncate before truncate on modelo_decisao
    for each statement execute function rejeitar_alteracao();
create trigger no_decisao_sem_truncate before truncate on no_decisao
    for each statement execute function rejeitar_alteracao();
create trigger transicao_sem_truncate before truncate on transicao
    for each statement execute function rejeitar_alteracao();

-- WER-2025-v1: transcrição das seções 6 e 7 do PDF v0.3 (Tabela 3 e Figura 2 do artigo). DC6: ADR 0001.
insert into modelo_decisao (id, identificador, descricao, criado_em, atualizado_em)
values ('00000000-0000-4000-8000-202500000001', 'WER-2025-v1',
        'Critérios e árvore de decisão de Coelho da Silva Junior et al., "Framing Cloud Migration of Legacy Systems '
        'as Technical Sustainability Requirements within a Proprietary Software Ecosystem", WER 2025, Tabela 3 e '
        'Figura 2, conforme a transcrição da especificação do CloudPath v0.3. Em DC6, Sim leva a Rearchitect e Não '
        'leva a Refactor, segundo a figura e a confirmação dos autores do projeto.',
        now(), now());

insert into no_decisao (modelo_id, tipo, codigo, dimensao, pergunta)
select '00000000-0000-4000-8000-202500000001', 'CRITERIO', c.codigo, c.dimensao, c.pergunta
  from (values
    ('DC1',  'Versão obsoleta',        'Depende de software ou pacote em versão descontinuada?'),
    ('DC2',  'Acoplamento',            'Possui arquitetura on-premises acoplada a aplicações existentes?'),
    ('DC3',  'Integração',             'Depende de integrações ou ativos na infraestrutura on-premises?'),
    ('DC4',  'Latência',               'Atende ao nível aceitável de latência e desempenho?'),
    ('DC5',  'Arquitetura moderna',    'Usa ou pode adotar paradigmas arquiteturais modernos?'),
    ('DC6',  'Escalabilidade',         'Aplicação e dependências têm alta complexidade de escalabilidade?'),
    ('DC7',  'Descontinuação',         'Há plano formal de descontinuação antes do prazo de migração?'),
    ('DC8',  'Valor estratégico',      'Gera receita ou possui valor estratégico para a organização?'),
    ('DC9',  'Transformação local',    'Está passando por modernização significativa on-premises?'),
    ('DC10', 'Modelo híbrido',         'Suporta manter parte local e parte na nuvem?'),
    ('DC11', 'Restrição contratual',   'Há restrições de licença ou contrato à nuvem pública pay-as-you-go?'),
    ('DC12', 'Disponibilidade SaaS',   'Pacotes e tecnologias necessários estão disponíveis como SaaS?')
  ) as c (codigo, dimensao, pergunta);

insert into no_decisao (modelo_id, tipo, codigo, estrategia)
select '00000000-0000-4000-8000-202500000001', 'ESTRATEGIA', e.nome, e.nome
  from unnest(array['REHOST', 'REPLATFORM', 'REFACTOR', 'REARCHITECT', 'REPURCHASE', 'RETAIN', 'RETIRE']) as e (nome);

insert into transicao (modelo_id, origem_no_id, resposta, destino_no_id)
select o.modelo_id, o.id, r.resposta, d.id
  from (values
    ('DC5',  'DC2',         'DC7'),
    ('DC2',  'DC4',         'DC12'),
    ('DC4',  'DC12',        'DC6'),
    ('DC12', 'REPURCHASE',  'REPLATFORM'),
    ('DC7',  'DC9',         'DC8'),
    ('DC9',  'DC11',        'RETIRE'),
    ('DC11', 'RETAIN',      'REHOST'),
    ('DC8',  'DC1',         'DC10'),
    ('DC10', 'REHOST',      'RETAIN'),
    ('DC1',  'DC3',         'DC6'),
    ('DC3',  'DC6',         'REFACTOR'),
    ('DC6',  'REARCHITECT', 'REFACTOR')
  ) as t (criterio, se_sim, se_nao)
  cross join lateral (values ('SIM', t.se_sim), ('NAO', t.se_nao)) as r (resposta, destino)
  join no_decisao o on o.modelo_id = '00000000-0000-4000-8000-202500000001' and o.codigo = t.criterio
  join no_decisao d on d.modelo_id = o.modelo_id and d.codigo = r.destino;

update modelo_decisao m
   set status = 'PUBLICADO', publicado_em = now(),
       no_inicial_id = (select n.id from no_decisao n where n.modelo_id = m.id and n.codigo = 'DC5')
 where m.id = '00000000-0000-4000-8000-202500000001';

-- Isolamento, ativado depois da carga porque FORCE alcança também o dono. Escrita só na própria
-- organização; o modelo global é apenas lido, e só com organização definida.
alter table modelo_decisao enable row level security;
alter table modelo_decisao force  row level security;
alter table no_decisao     enable row level security;
alter table no_decisao     force  row level security;
alter table transicao      enable row level security;
alter table transicao      force  row level security;

create policy isolamento_organizacao on modelo_decisao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy leitura_global on modelo_decisao for select
    using (organizacao_id is null and organizacao_atual() is not null);

create policy isolamento_organizacao on no_decisao
    using (exists (select 1 from modelo_decisao m where m.id = modelo_id and m.organizacao_id = organizacao_atual()))
    with check (exists (select 1 from modelo_decisao m where m.id = modelo_id and m.organizacao_id = organizacao_atual()));
create policy leitura_global on no_decisao for select
    using (exists (select 1 from modelo_decisao m where m.id = modelo_id and m.organizacao_id is null));

create policy isolamento_organizacao on transicao
    using (exists (select 1 from modelo_decisao m where m.id = modelo_id and m.organizacao_id = organizacao_atual()))
    with check (exists (select 1 from modelo_decisao m where m.id = modelo_id and m.organizacao_id = organizacao_atual()));
create policy leitura_global on transicao for select
    using (exists (select 1 from modelo_decisao m where m.id = modelo_id and m.organizacao_id is null));

-- Privilégios mínimos: modelo não é apagado nem muda de organização ou de base.
grant select on modelo_decisao to cloudpath_app;
grant insert (id, organizacao_id, identificador, descricao, modelo_base_id, criado_em, atualizado_em)
    on modelo_decisao to cloudpath_app;
grant update (identificador, descricao, status, no_inicial_id, publicado_em, atualizado_em, versao)
    on modelo_decisao to cloudpath_app;
grant select, insert, delete on no_decisao, transicao to cloudpath_app;
