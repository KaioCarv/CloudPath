-- Gestão de usuários e senha por link de uso único. RF23; ADR 0009.

create table token_redefinicao (
    id             uuid primary key,
    organizacao_id uuid        not null,
    usuario_id     uuid        not null,
    finalidade     varchar(20) not null check (finalidade in ('CONVITE', 'REDEFINICAO')),
    token_hash     bytea       not null check (octet_length(token_hash) = 32),
    criado_em      timestamptz not null,
    expira_em      timestamptz not null,
    usado_em       timestamptz,
    invalidado_em  timestamptz,
    constraint token_redefinicao_token_uk unique (token_hash),
    foreign key (organizacao_id, usuario_id) references usuario (organizacao_id, id),
    check (expira_em > criado_em),
    check (usado_em is null or invalidado_em is null)
);
create index token_redefinicao_usuario_ix on token_redefinicao (organizacao_id, usuario_id);
-- No máximo um link vigente por pessoa
create unique index token_redefinicao_vigente_uk on token_redefinicao (usuario_id)
    where usado_em is null and invalidado_em is null;

alter table token_redefinicao enable row level security;
alter table token_redefinicao force  row level security;
create policy isolamento_organizacao on token_redefinicao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy leitura_autenticacao on token_redefinicao for select to cloudpath_auth using (true);
grant select on token_redefinicao to cloudpath_auth;

-- Quem usa o link ainda não tem sessão, e portanto nem organização definida.
create function auth_buscar_token_senha(p_token_hash bytea)
returns table (
    token_id uuid, organizacao_id uuid, usuario_id uuid, email varchar, expira_em timestamptz,
    usado_em timestamptz, invalidado_em timestamptz, habilitado boolean)
language sql stable security definer
set search_path = ''
as $$
    select t.id, t.organizacao_id, t.usuario_id, u.email, t.expira_em, t.usado_em, t.invalidado_em,
           u.ativo and o.status = 'ATIVA'
      from public.token_redefinicao t
      join public.usuario u on u.id = t.usuario_id
      join public.organizacao o on o.id = t.organizacao_id
     where t.token_hash = p_token_hash
$$;

grant create on schema public to cloudpath_auth;
alter function auth_buscar_token_senha(bytea) owner to cloudpath_auth;
revoke create on schema public from cloudpath_auth;

set role cloudpath_auth;
revoke all on function auth_buscar_token_senha(bytea) from public;
grant execute on function auth_buscar_token_senha(bytea) to cloudpath_app;
reset role;

-- Privilégios mínimos. Usuário nasce sem senha e nunca é apagado nem muda de organização.
grant select, insert on token_redefinicao to cloudpath_app;
grant update (usado_em, invalidado_em) on token_redefinicao to cloudpath_app;
grant insert (id, organizacao_id, nome, email, ativo, criado_em, atualizado_em, versao) on usuario to cloudpath_app;
grant update (nome, email, senha_hash, ativo, atualizado_em, versao) on usuario to cloudpath_app;
grant insert, delete on usuario_perfil to cloudpath_app;
