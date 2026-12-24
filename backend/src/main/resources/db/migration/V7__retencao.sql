-- Limpeza por prazo de retenção (D10). ADR 0010.
--
-- A aplicação continua sem permissão para apagar sessões, sistemas ou auditoria: só executa as funções abaixo. Elas
-- pertencem a cloudpath_auth, que segue a política isolamento_organizacao ao apagar, e recusam prazos perigosamente
-- curtos mesmo que a configuração esteja errada.

-- Registro das execuções: uma concluída por organização e dia; no máximo uma falha registrada por dia.
create table execucao_retencao (
    id                   uuid primary key default gen_random_uuid(),
    organizacao_id       uuid        not null references organizacao (id),
    dia                  date        not null,
    situacao             varchar(10) not null check (situacao in ('CONCLUIDA', 'FALHA')),
    executada_em         timestamptz not null,
    auditoria_dias       integer     not null,
    sessao_dias          integer     not null,
    sistema_dias         integer     not null,
    auditorias_removidas integer check (auditorias_removidas >= 0),
    sessoes_removidas    integer check (sessoes_removidas >= 0),
    sistemas_removidos   integer check (sistemas_removidos >= 0),
    constraint execucao_retencao_dia_uk unique (organizacao_id, dia, situacao),
    check (num_nonnulls(auditorias_removidas, sessoes_removidas, sistemas_removidos)
           = case situacao when 'CONCLUIDA' then 3 else 0 end)
);
alter table execucao_retencao enable row level security;
alter table execucao_retencao force  row level security;
create policy isolamento_organizacao on execucao_retencao
    using (organizacao_id = organizacao_atual()) with check (organizacao_id = organizacao_atual());
create trigger execucao_retencao_somente_insercao
    before update or delete or truncate on execucao_retencao
    for each statement execute function rejeitar_alteracao();
grant select on execucao_retencao to cloudpath_app;
grant insert (organizacao_id, dia, situacao, executada_em, auditoria_dias, sessao_dias, sistema_dias,
              auditorias_removidas, sessoes_removidas, sistemas_removidos) on execucao_retencao to cloudpath_app;

-- A auditoria segue sem UPDATE e TRUNCATE. DELETE só pela função de limpeza, e nunca de registro recente.
drop trigger auditoria_somente_insercao on auditoria;
create trigger auditoria_somente_insercao
    before update or truncate on auditoria
    for each statement execute function rejeitar_alteracao();
create trigger auditoria_exclusao_so_na_limpeza
    before delete on auditoria
    for each statement when (current_user <> 'cloudpath_auth') execute function rejeitar_alteracao();
create trigger auditoria_recente_preservada
    before delete on auditoria
    for each row when (old.ocorrida_em > now() - interval '30 days') execute function rejeitar_alteracao();

grant select (organizacao_id, ocorrida_em), delete on auditoria to cloudpath_auth;
grant delete on sessao to cloudpath_auth;
grant select, delete on sistema, tecnologia_sistema, dependencia to cloudpath_auth;
grant select (organizacao_id, sistema_id) on avaliacao to cloudpath_auth;

-- Só identificadores: a rotina percorre as organizações, inclusive inativas, e entra em uma por vez.
create function retencao_organizacoes() returns setof uuid
language sql stable security definer
set search_path = ''
as $$ select o.id from public.organizacao o order by o.id $$;

create function expurgar_auditoria(p_antes timestamptz) returns integer
language plpgsql security definer
set search_path = ''
as $$
declare
    v_total integer;
begin
    if p_antes is null or p_antes > now() - interval '30 days' then
        raise exception 'Retenção mínima da auditoria: 30 dias' using errcode = '22023';
    end if;
    delete from public.auditoria a
     where a.organizacao_id = public.organizacao_atual() and a.ocorrida_em < p_antes;
    get diagnostics v_total = row_count;
    return v_total;
end $$;

-- A sessão termina quando a família expira ou é revogada. Token já trocado de uma família em vigor é mantido, porque é
-- ele que permite detectar reuso (ADR 0004).
create function expurgar_sessoes(p_antes timestamptz) returns integer
language plpgsql security definer
set search_path = ''
as $$
declare
    v_total integer;
begin
    if p_antes is null or p_antes > now() - interval '1 day' then
        raise exception 'Retenção mínima das sessões: 1 dia' using errcode = '22023';
    end if;
    delete from public.sessao s
     where s.organizacao_id = public.organizacao_atual() and least(s.familia_expira_em, s.revogada_em) < p_antes;
    get diagnostics v_total = row_count;
    return v_total;
end $$;

-- Só sistema excluído e sem nenhuma avaliação, nem rascunho. Também fica o que ainda é destino de dependência: apagá-lo
-- alteraria um sistema arquivado. A repetição alcança o sistema que só era destino de outro apagado na mesma execução.
create function expurgar_sistemas(p_antes timestamptz) returns setof uuid
language plpgsql security definer
set search_path = ''
as $$
declare
    v_ids uuid[];
begin
    if p_antes is null or p_antes > now() - interval '7 days' then
        raise exception 'Retenção mínima dos sistemas excluídos: 7 dias' using errcode = '22023';
    end if;
    loop
        select array_agg(s.id) into v_ids
          from public.sistema s
         where s.organizacao_id = public.organizacao_atual() and s.excluido_em < p_antes
           and not exists (select 1 from public.avaliacao a
                            where a.organizacao_id = s.organizacao_id and a.sistema_id = s.id)
           and not exists (select 1 from public.dependencia d
                            where d.organizacao_id = s.organizacao_id and d.destino_id = s.id);
        exit when v_ids is null;
        delete from public.tecnologia_sistema t
         where t.organizacao_id = public.organizacao_atual() and t.sistema_id = any (v_ids);
        delete from public.dependencia d
         where d.organizacao_id = public.organizacao_atual() and d.origem_id = any (v_ids);
        delete from public.sistema s
         where s.organizacao_id = public.organizacao_atual() and s.id = any (v_ids);
        return query select unnest(v_ids);
    end loop;
end $$;

grant create on schema public to cloudpath_auth;
alter function retencao_organizacoes() owner to cloudpath_auth;
alter function expurgar_auditoria(timestamptz) owner to cloudpath_auth;
alter function expurgar_sessoes(timestamptz) owner to cloudpath_auth;
alter function expurgar_sistemas(timestamptz) owner to cloudpath_auth;
revoke create on schema public from cloudpath_auth;

set role cloudpath_auth;
revoke all on function retencao_organizacoes() from public;
revoke all on function expurgar_auditoria(timestamptz) from public;
revoke all on function expurgar_sessoes(timestamptz) from public;
revoke all on function expurgar_sistemas(timestamptz) from public;
grant execute on function retencao_organizacoes() to cloudpath_app;
grant execute on function expurgar_auditoria(timestamptz) to cloudpath_app;
grant execute on function expurgar_sessoes(timestamptz) to cloudpath_app;
grant execute on function expurgar_sistemas(timestamptz) to cloudpath_app;
reset role;
