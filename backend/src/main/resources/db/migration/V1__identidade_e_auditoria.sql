-- Identidade, sessões e auditoria. PDF seções 5 e 11; ADRs 0003, 0004 e 0005.

create function organizacao_atual() returns uuid
language sql stable
set search_path = ''
as $$ select nullif(pg_catalog.current_setting('app.organizacao_id', true), '')::uuid $$;

create table organizacao (
    id        uuid primary key,
    nome      varchar(160) not null check (btrim(nome) <> ''),
    status    varchar(20)  not null default 'ATIVA' check (status in ('ATIVA', 'INATIVA')),
    criada_em timestamptz  not null default now()
);

create table usuario (
    id             uuid primary key,
    organizacao_id uuid         not null references organizacao (id),
    nome           varchar(160) not null check (btrim(nome) <> ''),
    email          varchar(254) not null check (email = lower(email)),
    senha_hash     varchar(255),
    ativo          boolean      not null default true,
    criado_em      timestamptz  not null default now(),
    atualizado_em  timestamptz  not null default now(),
    versao         bigint       not null default 0,
    constraint usuario_email_uk unique (email),
    constraint usuario_organizacao_uk unique (organizacao_id, id)
);
create index usuario_listagem_ix on usuario (organizacao_id, nome, id);

create table usuario_perfil (
    usuario_id     uuid        not null,
    organizacao_id uuid        not null default organizacao_atual(),
    perfil         varchar(20) not null
        check (perfil in ('ADMINISTRADOR', 'ANALISTA', 'GESTOR', 'PESQUISADOR')),
    primary key (usuario_id, perfil),
    foreign key (organizacao_id, usuario_id) references usuario (organizacao_id, id)
);

create table sessao (
    id             uuid primary key,
    organizacao_id uuid        not null,
    usuario_id     uuid        not null,
    familia_id     uuid        not null,
    tipo           varchar(10) not null check (tipo in ('ACESSO', 'RENOVACAO')),
    token_hash     bytea       not null check (octet_length(token_hash) = 32),
    criada_em      timestamptz not null,
    expira_em      timestamptz not null,
    familia_expira_em timestamptz not null,
    usada_em       timestamptz,
    revogada_em    timestamptz,
    constraint sessao_token_uk unique (token_hash),
    foreign key (organizacao_id, usuario_id) references usuario (organizacao_id, id),
    check (expira_em > criada_em and expira_em <= familia_expira_em)
);
create index sessao_familia_ix on sessao (organizacao_id, familia_id);
create index sessao_usuario_ix on sessao (organizacao_id, usuario_id);

create table auditoria (
    id             uuid primary key,
    organizacao_id uuid        not null references organizacao (id),
    ator_id        uuid,
    acao           varchar(60) not null,
    recurso_tipo   varchar(40),
    recurso_id     uuid,
    correlacao_id  varchar(64),
    ocorrida_em    timestamptz not null,
    foreign key (organizacao_id, ator_id) references usuario (organizacao_id, id)
);
create index auditoria_consulta_ix on auditoria (organizacao_id, ocorrida_em desc);

-- Isolamento por organização
alter table organizacao    enable row level security;
alter table organizacao    force  row level security;
alter table usuario        enable row level security;
alter table usuario        force  row level security;
alter table usuario_perfil enable row level security;
alter table usuario_perfil force  row level security;
alter table sessao         enable row level security;
alter table sessao         force  row level security;
alter table auditoria      enable row level security;
alter table auditoria      force  row level security;

create policy isolamento_organizacao on organizacao
    using (id = organizacao_atual()) with check (id = organizacao_atual());
create policy isolamento_organizacao on usuario
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on usuario_perfil
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on sessao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on auditoria
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());

-- Leitura anterior à autenticação, restrita às funções abaixo
create policy leitura_autenticacao on organizacao    for select to cloudpath_auth using (true);
create policy leitura_autenticacao on usuario        for select to cloudpath_auth using (true);
create policy leitura_autenticacao on usuario_perfil for select to cloudpath_auth using (true);
create policy leitura_autenticacao on sessao         for select to cloudpath_auth using (true);

create function auth_buscar_credencial(p_email text)
returns table (usuario_id uuid, organizacao_id uuid, senha_hash varchar, habilitado boolean)
language sql stable security definer
set search_path = ''
as $$
    select u.id, u.organizacao_id, u.senha_hash, u.ativo and o.status = 'ATIVA'
      from public.usuario u
      join public.organizacao o on o.id = u.organizacao_id
     where u.email = p_email
$$;

create function auth_buscar_sessao(p_token_hash bytea)
returns table (
    sessao_id uuid, familia_id uuid, tipo varchar, expira_em timestamptz, familia_expira_em timestamptz,
    usada_em timestamptz, revogada_em timestamptz, usuario_id uuid, nome varchar, email varchar,
    organizacao_id uuid, organizacao_nome varchar, habilitado boolean, perfis text[])
language sql stable security definer
set search_path = ''
as $$
    select s.id, s.familia_id, s.tipo, s.expira_em, s.familia_expira_em, s.usada_em, s.revogada_em,
           u.id, u.nome, u.email, o.id, o.nome, u.ativo and o.status = 'ATIVA',
           array(select p.perfil::text from public.usuario_perfil p where p.usuario_id = u.id order by p.perfil)
      from public.sessao s
      join public.usuario u on u.id = s.usuario_id
      join public.organizacao o on o.id = s.organizacao_id
     where s.token_hash = p_token_hash
$$;

grant usage on schema public to cloudpath_app, cloudpath_auth;
grant select on organizacao, usuario, usuario_perfil, sessao to cloudpath_auth;

grant create on schema public to cloudpath_auth;
alter function auth_buscar_credencial(text) owner to cloudpath_auth;
alter function auth_buscar_sessao(bytea) owner to cloudpath_auth;
revoke create on schema public from cloudpath_auth;

set role cloudpath_auth;
revoke all on function auth_buscar_credencial(text) from public;
revoke all on function auth_buscar_sessao(bytea) from public;
grant execute on function auth_buscar_credencial(text) to cloudpath_app;
grant execute on function auth_buscar_sessao(bytea) to cloudpath_app;
reset role;

-- Auditoria somente de inserção, inclusive para o dono da tabela
create function rejeitar_alteracao() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    raise exception 'Operação % não permitida em %', tg_op, tg_table_name using errcode = '42501';
end $$;

create trigger auditoria_somente_insercao
    before update or delete or truncate on auditoria
    for each statement execute function rejeitar_alteracao();

-- Privilégios mínimos da aplicação
grant select on organizacao, usuario, usuario_perfil to cloudpath_app;
grant select, insert on sessao, auditoria to cloudpath_app;
grant update (usada_em, revogada_em) on sessao to cloudpath_app;
