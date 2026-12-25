package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.identity.domain.TipoToken;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import br.unirio.cloudpath.identity.infrastructure.SessaoRepository;
import br.unirio.cloudpath.identity.infrastructure.SessaoRepository.NovaSessao;
import br.unirio.cloudpath.identity.infrastructure.SessaoRepository.Sessao;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Login, renovação e encerramento de sessão (RF01, RNF01, ADR 0004). */
@Service
public class AutenticacaoService {

    private static final Logger LOG = LoggerFactory.getLogger(AutenticacaoService.class);

    public record Tokens(TokenOpaco acesso, Duration validadeAcesso, TokenOpaco renovacao, Duration validadeRenovacao) {}

    private final SessaoRepository sessoes;
    private final LimitadorLogin limitador;
    private final PasswordEncoder codificador;
    private final RegistroAuditoria auditoria;
    private final TransactionTemplate transacao;
    private final SessaoProperties config;
    private final Clock relogio;
    private final String hashFicticio;

    AutenticacaoService(
            SessaoRepository sessoes,
            LimitadorLogin limitador,
            PasswordEncoder codificador,
            RegistroAuditoria auditoria,
            TransactionTemplate transacao,
            SessaoProperties config,
            Clock relogio) {
        this.sessoes = sessoes;
        this.limitador = limitador;
        this.codificador = codificador;
        this.auditoria = auditoria;
        this.transacao = transacao;
        this.config = config;
        this.relogio = relogio;
        this.hashFicticio = codificador.encode(TokenOpaco.gerar().valor());
    }

    public Tokens entrar(String emailInformado, String senha, String origem) {
        String email = emailInformado.strip().toLowerCase(Locale.ROOT);
        var tentativa = limitador.iniciar(email, origem);
        var credencial = sessoes.buscarCredencial(email);

        // Conta inexistente percorre o mesmo cálculo, para não ser revelada pelo tempo de resposta.
        String hash = credencial.map(c -> c.senhaHash()).orElse(hashFicticio);
        boolean senhaCorreta = codificador.matches(senha, hash);

        if (credencial.isEmpty() || !senhaCorreta || !credencial.get().habilitado()) {
            credencial.ifPresent(c -> auditarRecusa(c, tentativa.ultima()));
            if (tentativa.ultima()) {
                LOG.warn("Login bloqueado temporariamente após tentativas repetidas");
            }
            throw new ApiException(CodigoErro.CREDENCIAIS_INVALIDAS);
        }

        var c = credencial.get();
        var tokens = naOrganizacao(c.organizacaoId(), () -> {
            // A senha pode ter mudado enquanto o hash era calculado.
            if (!sessoes.bloquearComSenha(c.usuarioId(), hash)) {
                throw new ApiException(CodigoErro.CREDENCIAIS_INVALIDAS);
            }
            Instant agora = relogio.instant();
            UUID familia = UUID.randomUUID();
            auditoria.registrar(AcaoAuditada.LOGIN_REALIZADO, c.usuarioId(), "SESSAO", familia);
            return iniciarFamilia(c.organizacaoId(), c.usuarioId(), familia, agora);
        });
        tentativa.sucesso();
        return tokens;
    }

    /** Exige transação aberta, com a linha do usuário já bloqueada por quem conferiu a senha. */
    Tokens iniciarFamilia(UUID organizacao, UUID usuario, UUID familia, Instant agora) {
        return emitir(organizacao, usuario, familia, agora, agora.plus(config.duracaoFamilia()));
    }

    public Optional<UsuarioAutenticado> autenticar(TokenOpaco acesso) {
        return sessoes.buscar(acesso)
                .filter(s -> s.tipo() == TipoToken.ACESSO && s.vigente(relogio.instant()))
                .map(Sessao::usuario);
    }

    /** Troca o refresh por um novo par. Vazio quando a sessão não pode continuar. */
    public Optional<Tokens> renovar(TokenOpaco renovacao) {
        Instant agora = relogio.instant();
        var encontrada = sessoes.buscar(renovacao)
                .filter(s -> s.tipo() == TipoToken.RENOVACAO && s.vigente(agora));
        if (encontrada.isEmpty()) {
            return Optional.empty();
        }
        Sessao s = encontrada.get();
        UsuarioAutenticado u = s.usuario();
        return naOrganizacao(u.organizacaoId(), () -> {
            if (!sessoes.bloquearHabilitado(u.id())) {
                return Optional.empty();
            }
            if (!sessoes.consumir(s.id(), agora) && !reusoToleravel(s, agora)) {
                return Optional.empty();
            }
            return Optional.of(emitir(u.organizacaoId(), u.id(), s.familiaId(), agora, s.familiaExpiraEm()));
        });
    }

    /**
     * O navegador reapresenta o token quando perde a resposta da renovação, por exemplo ao recarregar
     * a página. Fora dessa janela curta, o reuso indica cópia do token e encerra a sessão.
     */
    private boolean reusoToleravel(Sessao s, Instant agora) {
        var primeiroUso = sessoes.primeiroUso(s.id());
        if (primeiroUso.isEmpty()) {
            return false;
        }
        if (agora.isBefore(primeiroUso.get().plus(config.toleranciaReuso()))) {
            return true;
        }
        sessoes.revogarFamilia(s.familiaId(), agora);
        auditoria.registrar(AcaoAuditada.REUSO_DE_RENOVACAO_DETECTADO, null, "SESSAO", s.familiaId());
        return false;
    }

    /** Idempotente. Aceita qualquer um dos tokens da família, mesmo expirado. */
    public void sair(TokenOpaco token) {
        sessoes.buscar(token).filter(s -> !s.revogada()).ifPresent(s ->
                naOrganizacao(s.usuario().organizacaoId(), () -> {
                    sessoes.revogarFamilia(s.familiaId(), relogio.instant());
                    auditoria.registrar(
                            AcaoAuditada.LOGOUT_REALIZADO, s.usuario().id(), "SESSAO", s.familiaId());
                    return null;
                }));
    }

    private void auditarRecusa(SessaoRepository.Credencial c, boolean bloqueou) {
        naOrganizacao(c.organizacaoId(), () -> {
            auditoria.registrar(AcaoAuditada.LOGIN_RECUSADO, null, "USUARIO", c.usuarioId());
            if (bloqueou) {
                auditoria.registrar(AcaoAuditada.LOGIN_BLOQUEADO, null, "USUARIO", c.usuarioId());
            }
            return null;
        });
    }

    private Tokens emitir(UUID organizacao, UUID usuario, UUID familia, Instant agora, Instant limite) {
        Instant fimAcesso = agora.plus(config.duracaoAcesso());
        if (fimAcesso.isAfter(limite)) {
            fimAcesso = limite;
        }
        var acesso = TokenOpaco.gerar();
        var renovacao = TokenOpaco.gerar();
        sessoes.inserir(new NovaSessao(
                organizacao, usuario, familia, TipoToken.ACESSO, acesso, agora, fimAcesso, limite));
        sessoes.inserir(new NovaSessao(
                organizacao, usuario, familia, TipoToken.RENOVACAO, renovacao, agora, limite, limite));
        return new Tokens(
                acesso, Duration.between(agora, fimAcesso), renovacao, Duration.between(agora, limite));
    }

    private <T> T naOrganizacao(UUID organizacao, java.util.function.Supplier<T> acao) {
        return ContextoOrganizacao.executarComo(organizacao, () -> transacao.execute(status -> acao.get()));
    }
}
