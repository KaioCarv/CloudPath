-- Links de senha: encerramento irreversível e limpeza por prazo. ADRs 0009 e 0010.

-- Um link usado ou substituído não volta a valer, e um vencido não pode ser usado, mesmo por SQL direto.
create trigger token_redefinicao_encerrado
    before update on token_redefinicao
    for each row when (old.usado_em is not null or old.invalidado_em is not null)
    execute function rejeitar_alteracao();
alter table token_redefinicao
    add constraint token_redefinicao_uso_na_validade_ck check (usado_em < expira_em);

grant delete on token_redefinicao to cloudpath_auth;

-- Conta a partir do vencimento, também para o link usado ou substituído antes dele.
create function expurgar_links_senha(p_antes timestamptz) returns integer
language plpgsql security definer
set search_path = ''
as $$
declare
    v_total integer;
begin
    if p_antes is null or p_antes > now() - interval '1 day' then
        raise exception 'Retenção mínima dos links de senha: 1 dia' using errcode = '22023';
    end if;
    delete from public.token_redefinicao t
     where t.organizacao_id = public.organizacao_atual() and t.expira_em < p_antes;
    get diagnostics v_total = row_count;
    return v_total;
end $$;

grant create on schema public to cloudpath_auth;
alter function expurgar_links_senha(timestamptz) owner to cloudpath_auth;
revoke create on schema public from cloudpath_auth;

set role cloudpath_auth;
revoke all on function expurgar_links_senha(timestamptz) from public;
grant execute on function expurgar_links_senha(timestamptz) to cloudpath_app;
reset role;

-- As execuções anteriores a esta versão ficam sem os dois valores: NOT VALID só dispensa as linhas já existentes.
alter table execucao_retencao
    add column link_senha_dias        integer,
    add column links_senha_removidos  integer check (links_senha_removidos >= 0),
    add constraint execucao_retencao_links_ck check (
        link_senha_dias is not null and (links_senha_removidos is not null) = (situacao = 'CONCLUIDA')) not valid;
grant insert (link_senha_dias, links_senha_removidos) on execucao_retencao to cloudpath_app;
