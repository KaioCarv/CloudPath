-- Avaliação, respostas e recomendação. RF06 a RF08, RF10, RN01, RN03, RN04, RN10; PDF seção 11; ADR 0005.

create table avaliacao (
    id             uuid primary key,
    organizacao_id uuid        not null references organizacao (id),
    sistema_id     uuid        not null,
    modelo_id      uuid        not null references modelo_decisao (id),
    autor_id       uuid        not null,
    status         varchar(10) not null default 'RASCUNHO' check (status in ('RASCUNHO', 'CONCLUIDA')),
    -- Dados do ativo na criação, substituídos pelos da conclusão.
    snapshot_ativo jsonb       not null check (jsonb_typeof(snapshot_ativo) = 'object'),
    criada_em      timestamptz not null,
    atualizada_em  timestamptz not null,
    concluida_em   timestamptz,
    versao         bigint      not null default 0,
    check ((status = 'CONCLUIDA') = (concluida_em is not null)),
    constraint avaliacao_organizacao_uk unique (organizacao_id, id),
    constraint avaliacao_modelo_uk unique (id, modelo_id),
    constraint avaliacao_sistema_fk foreign key (organizacao_id, sistema_id) references sistema (organizacao_id, id),
    constraint avaliacao_autor_fk foreign key (organizacao_id, autor_id) references usuario (organizacao_id, id)
);
create index avaliacao_sistema_ix  on avaliacao (organizacao_id, sistema_id, criada_em desc, id desc);
create index avaliacao_listagem_ix on avaliacao (organizacao_id, criada_em desc, id desc);

create table resposta (
    id             uuid primary key default gen_random_uuid(),
    organizacao_id uuid        not null,
    avaliacao_id   uuid        not null,
    modelo_id      uuid        not null,
    no_id          uuid        not null,
    valor          varchar(12) not null check (valor in ('SIM', 'NAO', 'DESCONHECIDO')),
    justificativa  varchar(2000) check (btrim(justificativa) <> ''),
    evidencia      varchar(1000) check (btrim(evidencia) <> ''),
    respondida_em  timestamptz not null,
    -- RN03: preenchida quando uma resposta anterior do caminho mudou. O texto fica guardado, sem efeito no motor.
    invalidada_em  timestamptz,
    constraint resposta_criterio_uk unique (avaliacao_id, no_id),
    constraint resposta_organizacao_fk foreign key (organizacao_id, avaliacao_id)
        references avaliacao (organizacao_id, id),
    -- RN10: o critério é do modelo da avaliação.
    constraint resposta_avaliacao_fk foreign key (avaliacao_id, modelo_id) references avaliacao (id, modelo_id),
    constraint resposta_no_fk foreign key (modelo_id, no_id) references no_decisao (modelo_id, id)
);

create table recomendacao (
    id             uuid primary key default gen_random_uuid(),
    organizacao_id uuid        not null,
    avaliacao_id   uuid        not null,
    estrategia     varchar(20) not null check (estrategia in (
        'REHOST', 'REPLATFORM', 'REFACTOR', 'REARCHITECT', 'REPURCHASE', 'RETAIN', 'RETIRE')),
    caminho_json   jsonb       not null check (jsonb_typeof(caminho_json) = 'array'),
    justificativa  text        not null check (btrim(justificativa) <> ''),
    criada_em      timestamptz not null,
    constraint recomendacao_avaliacao_uk unique (avaliacao_id),
    constraint recomendacao_avaliacao_fk foreign key (organizacao_id, avaliacao_id)
        references avaliacao (organizacao_id, id)
);

-- RN01 e RN04, também para o dono das tabelas (ADR 0005).
create function proteger_avaliacao() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if tg_op = 'INSERT' then
        if new.status <> 'RASCUNHO' then
            raise exception 'Avaliação nasce como rascunho' using errcode = '42501';
        end if;
        if not exists (select 1 from public.modelo_decisao m
                        where m.id = new.modelo_id and m.status = 'PUBLICADO'
                          and (m.organizacao_id is null or m.organizacao_id = new.organizacao_id)) then
            raise exception 'Modelo inexistente ou não publicado' using errcode = '42501';
        end if;
        return new;
    end if;
    if old.status <> 'RASCUNHO' then
        raise exception 'Avaliação concluída é imutável' using errcode = '42501';
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    if new.status = 'CONCLUIDA'
            and not exists (select 1 from public.recomendacao r where r.avaliacao_id = new.id) then
        raise exception 'Conclusão exige recomendação' using errcode = '42501';
    end if;
    return new;
end $$;

create trigger avaliacao_imutavel
    before insert or update or delete on avaliacao
    for each row execute function proteger_avaliacao();

-- O bloqueio compartilhado faz a conclusão esperar as respostas em curso, e vice-versa.
create function exigir_avaliacao_em_rascunho(p_avaliacao_id uuid) returns void
language plpgsql
set search_path = ''
as $$
declare
    v_status varchar;
begin
    select a.status into v_status from public.avaliacao a where a.id = p_avaliacao_id for share;
    if v_status = 'CONCLUIDA' then
        raise exception 'Conteúdo de avaliação concluída é imutável' using errcode = '42501';
    end if;
end $$;

create function proteger_resposta() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if tg_op <> 'INSERT' then
        perform public.exigir_avaliacao_em_rascunho(old.avaliacao_id);
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    perform public.exigir_avaliacao_em_rascunho(new.avaliacao_id);
    if exists (select 1 from public.no_decisao n where n.id = new.no_id and n.tipo <> 'CRITERIO') then
        raise exception 'Só critério recebe resposta' using errcode = '23514';
    end if;
    return new;
end $$;

create trigger resposta_imutavel
    before insert or update or delete on resposta
    for each row execute function proteger_resposta();

create function proteger_recomendacao() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    perform public.exigir_avaliacao_em_rascunho(new.avaliacao_id);
    return new;
end $$;

create trigger recomendacao_antes_da_conclusao
    before insert on recomendacao
    for each row execute function proteger_recomendacao();
create trigger recomendacao_imutavel
    before update or delete or truncate on recomendacao
    for each statement execute function rejeitar_alteracao();

-- Verificada no fim da transação: não sobra recomendação em avaliação ainda aberta.
create function exigir_avaliacao_concluida() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if not exists (select 1 from public.avaliacao a where a.id = new.avaliacao_id and a.status = 'CONCLUIDA') then
        raise exception 'Recomendação exige avaliação concluída' using errcode = '42501';
    end if;
    return null;
end $$;

create constraint trigger recomendacao_com_conclusao
    after insert on recomendacao
    deferrable initially deferred
    for each row execute function exigir_avaliacao_concluida();

create trigger avaliacao_sem_truncate before truncate on avaliacao
    for each statement execute function rejeitar_alteracao();
create trigger resposta_sem_truncate before truncate on resposta
    for each statement execute function rejeitar_alteracao();

alter table avaliacao    enable row level security;
alter table avaliacao    force  row level security;
alter table resposta     enable row level security;
alter table resposta     force  row level security;
alter table recomendacao enable row level security;
alter table recomendacao force  row level security;

create policy isolamento_organizacao on avaliacao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on resposta
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on recomendacao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());

-- D5: situação da avaliação criada mais recentemente. A revisão (I6) acrescentará REVISADA.
create or replace view sistema_situacao with (security_invoker = true) as
    select s.id as sistema_id,
           coalesce(
               (select case a.status when 'RASCUNHO' then 'EM_RASCUNHO' else 'AGUARDANDO_REVISAO' end
                  from avaliacao a
                 where a.organizacao_id = s.organizacao_id and a.sistema_id = s.id
                 order by a.criada_em desc, a.id desc
                 limit 1),
               'SEM_AVALIACAO')::varchar(20) as situacao
      from sistema s;

-- Privilégios mínimos: nada é apagado, e avaliação não muda de sistema, modelo ou autor.
grant select on avaliacao, resposta, recomendacao to cloudpath_app;
grant insert (id, organizacao_id, sistema_id, modelo_id, autor_id, snapshot_ativo, criada_em, atualizada_em)
    on avaliacao to cloudpath_app;
grant update (status, snapshot_ativo, atualizada_em, concluida_em, versao) on avaliacao to cloudpath_app;
grant insert (organizacao_id, avaliacao_id, modelo_id, no_id, valor, justificativa, evidencia, respondida_em)
    on resposta to cloudpath_app;
grant update (valor, justificativa, evidencia, respondida_em, invalidada_em) on resposta to cloudpath_app;
grant insert (organizacao_id, avaliacao_id, estrategia, caminho_json, justificativa, criada_em)
    on recomendacao to cloudpath_app;
