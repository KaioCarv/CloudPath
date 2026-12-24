-- Restrição declarada, pré-requisitos de aprovação e revisão gerencial. RF12, RN05 a RN07, RN11; ADRs 0005 e 0007.

-- D3: declarada na conclusão, sem efeito na árvore. Avaliações concluídas antes desta migration ficam sem declaração.
alter table avaliacao
    add column restricao_conhecida varchar(14) check (restricao_conhecida in ('SIM', 'NAO', 'NAO_VERIFICADA')),
    add column restricao_descricao varchar(2000) check (btrim(restricao_descricao) <> ''),
    add constraint avaliacao_restricao_na_conclusao_ck check (restricao_conhecida is null or status = 'CONCLUIDA'),
    add constraint avaliacao_restricao_descrita_ck
        check (coalesce(restricao_conhecida = 'SIM', false) = (restricao_descricao is not null));

grant update (restricao_conhecida, restricao_descricao) on avaliacao to cloudpath_app;

-- Igual à da V5, com a declaração exigida para concluir.
create or replace function proteger_avaliacao() returns trigger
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
    if new.status = 'CONCLUIDA' then
        if not exists (select 1 from public.recomendacao r where r.avaliacao_id = new.id) then
            raise exception 'Conclusão exige recomendação' using errcode = '42501';
        end if;
        if new.restricao_conhecida is null then
            raise exception 'Conclusão exige declaração sobre restrições' using errcode = '42501';
        end if;
    end if;
    return new;
end $$;

-- Só inserção: corrigir é registrar de novo, e vale o último registro de cada tipo.
create table pre_requisito_aprovacao (
    id             uuid primary key default gen_random_uuid(),
    organizacao_id uuid        not null,
    avaliacao_id   uuid        not null,
    tipo           varchar(24) not null check (tipo in (
        'ANALISE_RESTRICAO', 'PLANO_DESATIVACAO', 'VERIFICACAO_DEPENDENCIAS')),
    descricao      varchar(4000) not null check (btrim(descricao) <> ''),
    evidencia      varchar(1000) check (btrim(evidencia) <> ''),
    responsavel_id uuid        not null,
    registrado_em  timestamptz not null,
    constraint pre_requisito_avaliacao_fk foreign key (organizacao_id, avaliacao_id)
        references avaliacao (organizacao_id, id),
    constraint pre_requisito_responsavel_fk foreign key (organizacao_id, responsavel_id)
        references usuario (organizacao_id, id)
);
create index pre_requisito_avaliacao_ix
    on pre_requisito_aprovacao (organizacao_id, avaliacao_id, registrado_em desc, id desc);

alter table recomendacao add constraint recomendacao_organizacao_uk unique (organizacao_id, id);

-- RN05: a recomendação não muda; a decisão do gestor fica aqui. Vale a revisão de maior número.
create table revisao (
    id                     uuid primary key default gen_random_uuid(),
    organizacao_id         uuid        not null,
    recomendacao_id        uuid        not null,
    numero                 integer     not null check (numero > 0),
    gestor_id              uuid        not null,
    decisao                varchar(8)  not null check (decisao in ('CONFIRMA', 'DIVERGE')),
    estrategia_alternativa varchar(20) check (estrategia_alternativa in (
        'REHOST', 'REPLATFORM', 'REFACTOR', 'REARCHITECT', 'REPURCHASE', 'RETAIN', 'RETIRE')),
    motivo                 varchar(2000) check (btrim(motivo) <> ''),
    revisada_em            timestamptz not null,
    check ((decisao = 'DIVERGE') = (estrategia_alternativa is not null)),
    check (decisao = 'CONFIRMA' or motivo is not null),
    -- Duas revisões simultâneas disputam o mesmo número, e só uma é gravada.
    constraint revisao_numero_uk unique (recomendacao_id, numero),
    constraint revisao_recomendacao_fk foreign key (organizacao_id, recomendacao_id)
        references recomendacao (organizacao_id, id),
    constraint revisao_gestor_fk foreign key (organizacao_id, gestor_id) references usuario (organizacao_id, id)
);

create function proteger_pre_requisito() returns trigger
language plpgsql
set search_path = ''
as $$
declare
    v_status varchar;
    v_autor  uuid;
begin
    select a.status, a.autor_id into v_status, v_autor from public.avaliacao a where a.id = new.avaliacao_id;
    if v_status <> 'CONCLUIDA' then
        raise exception 'Pré-requisito exige avaliação concluída' using errcode = '42501';
    end if;
    if new.tipo = 'ANALISE_RESTRICAO' and new.responsavel_id = v_autor then
        raise exception 'O autor não analisa a restrição da própria avaliação' using errcode = '42501';
    end if;
    return new;
end $$;

create trigger pre_requisito_valido
    before insert on pre_requisito_aprovacao
    for each row execute function proteger_pre_requisito();
create trigger pre_requisito_somente_insercao
    before update or delete or truncate on pre_requisito_aprovacao
    for each statement execute function rejeitar_alteracao();

-- RN11.
create function proteger_revisao() returns trigger
language plpgsql
set search_path = ''
as $$
declare
    v_autor      uuid;
    v_estrategia varchar;
begin
    select a.autor_id, r.estrategia into v_autor, v_estrategia
      from public.recomendacao r join public.avaliacao a on a.id = r.avaliacao_id
     where r.id = new.recomendacao_id;
    if new.gestor_id = v_autor then
        raise exception 'O autor não revisa a própria avaliação' using errcode = '42501';
    end if;
    if new.estrategia_alternativa = v_estrategia then
        raise exception 'A alternativa é igual à recomendação' using errcode = '23514';
    end if;
    return new;
end $$;

create trigger revisao_valida
    before insert on revisao
    for each row execute function proteger_revisao();
create trigger revisao_somente_insercao
    before update or delete or truncate on revisao
    for each statement execute function rejeitar_alteracao();

alter table pre_requisito_aprovacao enable row level security;
alter table pre_requisito_aprovacao force  row level security;
alter table revisao                 enable row level security;
alter table revisao                 force  row level security;

create policy isolamento_organizacao on pre_requisito_aprovacao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create policy isolamento_organizacao on revisao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());

grant select on pre_requisito_aprovacao, revisao to cloudpath_app;
grant insert (organizacao_id, avaliacao_id, tipo, descricao, evidencia, responsavel_id, registrado_em)
    on pre_requisito_aprovacao to cloudpath_app;
grant insert (organizacao_id, recomendacao_id, numero, gestor_id, decisao, estrategia_alternativa, motivo, revisada_em)
    on revisao to cloudpath_app;

-- D5, completa: bloqueada conta como aguardando revisão; confirmada e divergente, como revisada.
create view avaliacao_situacao with (security_invoker = true) as
    select a.id as avaliacao_id,
           case when a.status = 'RASCUNHO' then 'EM_RASCUNHO'
                when exists (select 1 from recomendacao r join revisao v on v.recomendacao_id = r.id
                              where r.avaliacao_id = a.id) then 'REVISADA'
                else 'AGUARDANDO_REVISAO'
           end::varchar(20) as situacao
      from avaliacao a;
grant select on avaliacao_situacao to cloudpath_app;

create or replace view sistema_situacao with (security_invoker = true) as
    select s.id as sistema_id,
           coalesce(
               (select x.situacao
                  from avaliacao a join avaliacao_situacao x on x.avaliacao_id = a.id
                 where a.organizacao_id = s.organizacao_id and a.sistema_id = s.id
                 order by a.criada_em desc, a.id desc
                 limit 1),
               'SEM_AVALIACAO')::varchar(20) as situacao
      from sistema s;
