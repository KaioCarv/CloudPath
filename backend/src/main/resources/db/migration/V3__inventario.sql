-- Inventário: sistemas, tecnologias e dependências. RF02 a RF05; RN09; PDF seção 11.

-- Extensão confiável: o dono do banco pode criá-la sem ser superusuário.
create extension if not exists unaccent with schema public;

-- Busca e ordenação sem distinção de maiúsculas e acentos. Declarada imutável porque o dicionário é
-- fixo; se ele mudar, a coluna sistema.nome_busca precisa ser recalculada.
create function normalizar_busca(p_texto text) returns text
language sql immutable strict parallel safe
set search_path = ''
as $$ select pg_catalog.lower(public.unaccent('public.unaccent'::pg_catalog.regdictionary, p_texto)) $$;

create table sistema (
    id             uuid primary key,
    organizacao_id uuid         not null references organizacao (id),
    nome           varchar(160) not null check (btrim(nome) <> ''),
    nome_busca     text         not null generated always as (normalizar_busca(nome)) stored,
    descricao      varchar(2000) not null check (btrim(descricao) <> ''),
    arquitetura    varchar(500)  check (btrim(arquitetura) <> ''),
    ambiente       varchar(20)  not null
        check (ambiente in ('DESENVOLVIMENTO', 'HOMOLOGACAO', 'PRODUCAO')),
    criticidade    varchar(10)  not null check (criticidade in ('BAIXA', 'MEDIA', 'ALTA', 'CRITICA')),
    criado_em      timestamptz  not null,
    atualizado_em  timestamptz  not null,
    excluido_em    timestamptz,
    versao         bigint       not null default 0,
    constraint sistema_organizacao_uk unique (organizacao_id, id)
);
create index sistema_listagem_ix on sistema (organizacao_id, nome_busca, id) where excluido_em is null;

create table tecnologia_sistema (
    id                uuid primary key,
    organizacao_id    uuid         not null,
    sistema_id        uuid         not null,
    tipo              varchar(80)  not null check (btrim(tipo) <> ''),
    nome              varchar(160) not null check (btrim(nome) <> ''),
    versao_tecnologia varchar(60)   check (btrim(versao_tecnologia) <> ''),
    evidencia         varchar(1000) check (btrim(evidencia) <> ''),
    criado_em         timestamptz  not null,
    atualizado_em     timestamptz  not null,
    versao            bigint       not null default 0,
    foreign key (organizacao_id, sistema_id) references sistema (organizacao_id, id)
);
create index tecnologia_sistema_ix on tecnologia_sistema (organizacao_id, sistema_id);

create table dependencia (
    id             uuid primary key,
    organizacao_id uuid        not null,
    origem_id      uuid        not null,
    destino_id     uuid,
    nome_externo   varchar(160) check (btrim(nome_externo) <> ''),
    tipo           varchar(80) not null check (btrim(tipo) <> ''),
    criticidade    varchar(10) not null check (criticidade in ('BAIXA', 'MEDIA', 'ALTA', 'CRITICA')),
    descricao      varchar(1000) not null check (btrim(descricao) <> ''),
    criado_em      timestamptz not null,
    atualizado_em  timestamptz not null,
    versao         bigint      not null default 0,
    -- RN09: origem e destino pertencem à organização da linha
    constraint dependencia_origem_fk  foreign key (organizacao_id, origem_id)  references sistema (organizacao_id, id),
    constraint dependencia_destino_fk foreign key (organizacao_id, destino_id) references sistema (organizacao_id, id),
    constraint dependencia_destino_unico_ck check (num_nonnulls(destino_id, nome_externo) = 1),
    constraint dependencia_propria_ck check (destino_id <> origem_id)
);
create index dependencia_origem_ix  on dependencia (organizacao_id, origem_id);
create index dependencia_destino_ix on dependencia (organizacao_id, destino_id) where destino_id is not null;

alter table sistema            enable row level security;
alter table sistema            force  row level security;
alter table tecnologia_sistema enable row level security;
alter table tecnologia_sistema force  row level security;
alter table dependencia        enable row level security;
alter table dependencia        force  row level security;
create policy isolamento_organizacao on sistema
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on tecnologia_sistema
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on dependencia
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());

-- Situação da avaliação mais recente, por data de criação (D5), sempre derivada e nunca gravada. Ainda não há avaliações; a
-- migration que as criar redefine esta visão. security_invoker mantém o RLS de quem consulta.
create view sistema_situacao with (security_invoker = true) as
    select s.id as sistema_id, 'SEM_AVALIACAO'::varchar(20) as situacao from sistema s;

-- Privilégios mínimos. Sistema tem só exclusão lógica; nada muda de organização nem de origem.
grant select on sistema, sistema_situacao to cloudpath_app;
grant insert (id, organizacao_id, nome, descricao, arquitetura, ambiente, criticidade, criado_em, atualizado_em, versao)
    on sistema to cloudpath_app;
grant update (nome, descricao, arquitetura, ambiente, criticidade, atualizado_em, excluido_em, versao)
    on sistema to cloudpath_app;
grant select, insert, delete on tecnologia_sistema, dependencia to cloudpath_app;
grant update (tipo, nome, versao_tecnologia, evidencia, atualizado_em, versao) on tecnologia_sistema to cloudpath_app;
grant update (destino_id, nome_externo, tipo, criticidade, descricao, atualizado_em, versao) on dependencia to cloudpath_app;
