package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.identity.application.Limitador.Limite;
import br.unirio.cloudpath.identity.domain.FinalidadeLink;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import br.unirio.cloudpath.identity.infrastructure.ContaRepository;
import br.unirio.cloudpath.identity.infrastructure.EmailsDeConta;
import br.unirio.cloudpath.identity.infrastructure.SessaoRepository;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Definição de senha por link de uso único (RF23, ADR 0009). */
@Service
public class SenhaService {

    private static final Logger LOG = LoggerFactory.getLogger(SenhaService.class);

    private final ContaRepository contas;
    private final SessaoRepository sessoes;
    private final EmailsDeConta emails;
    private final PoliticaSenha politica;
    private final PasswordEncoder codificador;
    private final LimitadorLogin limitadorLogin;
    private final Limitador limitador;
    private final RegistroAuditoria auditoria;
    private final TransactionTemplate transacao;
    private final TaskExecutor segundoPlano;
    private final SenhaProperties config;
    private final Clock relogio;

    SenhaService(
            ContaRepository contas,
            SessaoRepository sessoes,
            EmailsDeConta emails,
            PoliticaSenha politica,
            PasswordEncoder codificador,
            LimitadorLogin limitadorLogin,
            RegistroAuditoria auditoria,
            TransactionTemplate transacao,
            @Qualifier("applicationTaskExecutor") TaskExecutor segundoPlano,
            SenhaProperties config,
            Clock relogio) {
        this.contas = contas;
        this.sessoes = sessoes;
        this.emails = emails;
        this.politica = politica;
        this.codificador = codificador;
        this.limitadorLogin = limitadorLogin;
        this.limitador = new Limitador(config.janela());
        this.auditoria = auditoria;
        this.transacao = transacao;
        this.segundoPlano = segundoPlano;
        this.config = config;
        this.relogio = relogio;
    }

    /**
     * Retorna sem consultar a conta. Conteúdo, tempo e limite da resposta são os mesmos, exista ou
     * não o e-mail.
     */
    public void solicitar(String emailInformado, String origem) {
        String email = emailInformado.strip().toLowerCase(Locale.ROOT);
        limitador.reservar(List.of(
                new Limite("conta:" + email, config.solicitacoesPorConta()),
                new Limite("origem:" + origem, config.solicitacoesPorOrigem())));
        emSegundoPlano(() -> enviarRedefinicao(email));
    }

    private void enviarRedefinicao(String email) {
        sessoes.buscarCredencial(email).filter(c -> c.habilitado()).ifPresent(c -> {
            Optional<TokenOpaco> token = ContextoOrganizacao.executarComo(c.organizacaoId(), () ->
                    transacao.execute(s -> {
                        var gerado = gerarLink(c.organizacaoId(), c.usuarioId(), FinalidadeLink.REDEFINICAO);
                        // O pedido não prova identidade: sem ator.
                        gerado.ifPresent(t -> auditoria.registrar(
                                AcaoAuditada.REDEFINICAO_DE_SENHA_SOLICITADA, null, "USUARIO", c.usuarioId()));
                        return gerado;
                    }));
            token.ifPresent(t -> emails.redefinicao(email, t, config.validadeRedefinicao()));
        });
    }

    /** Invalida o link anterior e cria outro. Vazio se o usuário não estiver ativo. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<TokenOpaco> gerarLink(UUID organizacaoId, UUID usuarioId, FinalidadeLink finalidade) {
        if (!contas.bloquearAtivo(usuarioId)) {
            return Optional.empty();
        }
        Instant agora = relogio.instant();
        Duration validade =
                finalidade == FinalidadeLink.CONVITE ? config.validadeConvite() : config.validadeRedefinicao();
        var token = TokenOpaco.gerar();
        contas.invalidarLinks(usuarioId, agora);
        contas.inserirLink(organizacaoId, usuarioId, finalidade, token, agora, agora.plus(validade));
        return Optional.of(token);
    }

    /** Senha recusada pela política não consome o link. */
    public void redefinir(TokenOpaco token, String senha, String origem) {
        var link = contas.buscarLink(token)
                .filter(l -> l.vigente(relogio.instant()))
                .orElseThrow(() -> new ApiException(CodigoErro.LINK_INVALIDO));
        politica.exigir(senha, link.email());
        String hash = codificador.encode(senha);

        ContextoOrganizacao.executarComo(link.organizacaoId(), () -> transacao.execute(s -> {
            Instant agora = relogio.instant();
            if (!contas.gravarSenha(link.usuarioId(), hash, agora) || !contas.consumirLink(link.id(), agora)) {
                throw new ApiException(CodigoErro.LINK_INVALIDO);
            }
            sessoes.revogarDoUsuario(link.usuarioId(), agora);
            auditoria.registrar(AcaoAuditada.SENHA_DEFINIDA, link.usuarioId(), "USUARIO", link.usuarioId());
            return null;
        }));
        limitadorLogin.liberar(link.email(), origem);
        emSegundoPlano(() -> emails.senhaDefinida(link.email()));
    }

    void emSegundoPlano(Runnable tarefa) {
        try {
            segundoPlano.execute(tarefa);
        } catch (TaskRejectedException e) {
            LOG.error("Fila de e-mails cheia; mensagem descartada");
        }
    }
}
