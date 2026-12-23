package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.identity.domain.FinalidadeLink;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import br.unirio.cloudpath.identity.domain.Usuario;
import br.unirio.cloudpath.identity.infrastructure.ContaRepository;
import br.unirio.cloudpath.identity.infrastructure.EmailsDeConta;
import br.unirio.cloudpath.identity.infrastructure.SessaoRepository;
import br.unirio.cloudpath.identity.infrastructure.UsuarioRepository;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Gestão de usuários da organização (RF23). O escopo é aplicado pelo banco (ADR 0003). */
@Service
public class UsuarioService {

    public record UsuarioResumo(
            UUID id, String nome, String email, List<Perfil> perfis, boolean ativo, boolean senhaDefinida,
            Instant criadoEm, long versao) {}

    /** @param conviteEnviado falso se o usuário foi criado, mas o e-mail não saiu */
    public record UsuarioCriado(UsuarioResumo usuario, boolean conviteEnviado) {}

    /** Campo nulo mantém o valor atual. */
    public record Alteracao(long versao, String nome, String email, Set<Perfil> perfis, Boolean ativo) {}

    private record ComConvite(UsuarioResumo usuario, TokenOpaco token) {}

    private record Alterado(UsuarioResumo usuario, String emailAnterior) {}

    private static final String RECURSO = "USUARIO";

    private final UsuarioRepository usuarios;
    private final ContaRepository contas;
    private final SessaoRepository sessoes;
    private final SenhaService senhas;
    private final EmailsDeConta emails;
    private final RegistroAuditoria auditoria;
    private final TransactionTemplate transacao;
    private final SenhaProperties config;
    private final Clock relogio;

    UsuarioService(
            UsuarioRepository usuarios,
            ContaRepository contas,
            SessaoRepository sessoes,
            SenhaService senhas,
            EmailsDeConta emails,
            RegistroAuditoria auditoria,
            TransactionTemplate transacao,
            SenhaProperties config,
            Clock relogio) {
        this.usuarios = usuarios;
        this.contas = contas;
        this.sessoes = sessoes;
        this.senhas = senhas;
        this.emails = emails;
        this.auditoria = auditoria;
        this.transacao = transacao;
        this.config = config;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Page<UsuarioResumo> listar(int pagina, int tamanho) {
        return usuarios.findAll(PageRequest.of(pagina, tamanho, Sort.by("nome", "id")))
                .map(UsuarioService::resumir);
    }

    @Transactional(readOnly = true)
    public UsuarioResumo buscar(UUID id) {
        return resumir(obter(id));
    }

    /** O convite só é enviado depois de confirmada a transação. */
    public UsuarioCriado criar(String nome, String email, Set<Perfil> perfis, UsuarioAutenticado ator) {
        var criado = transacao.execute(s -> {
            var u = new Usuario(organizacao(), nome.strip(), normalizar(email), perfis, relogio.instant());
            gravar(u);
            auditoria.registrar(AcaoAuditada.USUARIO_CRIADO, ator.id(), RECURSO, u.getId());
            return new ComConvite(resumir(u), gerarConvite(u, ator));
        });
        return new UsuarioCriado(criado.usuario(), enviarConvite(criado, ator));
    }

    public void reenviarConvite(UUID id, UsuarioAutenticado ator) {
        var convite = transacao.execute(s -> {
            var u = obter(id);
            return new ComConvite(resumir(u), gerarConvite(u, ator));
        });
        if (!enviarConvite(convite, ator)) {
            throw new ApiException(CodigoErro.EMAIL_NAO_ENVIADO);
        }
    }

    public UsuarioResumo alterar(UUID id, Alteracao pedido, UsuarioAutenticado ator) {
        var alterado = transacao.execute(s -> {
            // Sem isto, dois administradores poderiam desativar um ao outro ao mesmo tempo.
            contas.serializarGestao(organizacao());
            var u = obter(id);
            if (u.getVersao() != pedido.versao()) {
                throw new ApiException(CodigoErro.CONFLITO_DE_VERSAO);
            }
            boolean administrava = u.administradorApto();
            String emailAnterior = u.getEmail();
            var acoes = aplicar(u, pedido);
            if (acoes.isEmpty()) {
                return new Alterado(resumir(u), null);
            }
            gravar(u);
            if (administrava && !u.administradorApto() && usuarios.contarAdministradoresAptos() == 0) {
                throw new ApiException(CodigoErro.ULTIMO_ADMINISTRADOR);
            }
            boolean mudouEmail = acoes.contains(AcaoAuditada.USUARIO_EMAIL_ALTERADO);
            boolean desativou = acoes.contains(AcaoAuditada.USUARIO_DESATIVADO);
            if (mudouEmail || desativou) {
                contas.invalidarLinks(id, relogio.instant());
            }
            if (desativou) {
                sessoes.revogarDoUsuario(id, relogio.instant());
            }
            acoes.forEach(a -> auditoria.registrar(a, ator.id(), RECURSO, id));
            return new Alterado(resumir(u), mudouEmail && u.temSenha() ? emailAnterior : null);
        });
        if (alterado.emailAnterior() != null) {
            senhas.emSegundoPlano(() -> emails.enderecoAlterado(alterado.emailAnterior()));
        }
        return alterado.usuario();
    }

    private List<AcaoAuditada> aplicar(Usuario u, Alteracao p) {
        Instant agora = relogio.instant();
        var acoes = new ArrayList<AcaoAuditada>();
        if (p.nome() != null && !p.nome().strip().equals(u.getNome())) {
            u.renomear(p.nome().strip(), agora);
            acoes.add(AcaoAuditada.USUARIO_NOME_ALTERADO);
        }
        if (p.email() != null && !normalizar(p.email()).equals(u.getEmail())) {
            u.mudarEmail(normalizar(p.email()), agora);
            acoes.add(AcaoAuditada.USUARIO_EMAIL_ALTERADO);
        }
        if (p.perfis() != null && !p.perfis().equals(u.getPerfis())) {
            u.definirPerfis(p.perfis(), agora);
            acoes.add(AcaoAuditada.USUARIO_PERFIS_ALTERADOS);
        }
        if (p.ativo() != null && p.ativo() != u.isAtivo()) {
            u.definirAtivo(p.ativo(), agora);
            acoes.add(p.ativo() ? AcaoAuditada.USUARIO_REATIVADO : AcaoAuditada.USUARIO_DESATIVADO);
        }
        return acoes;
    }

    private TokenOpaco gerarConvite(Usuario u, UsuarioAutenticado ator) {
        if (u.temSenha()) {
            throw new ApiException(CodigoErro.CONVITE_NAO_APLICAVEL);
        }
        var token = senhas.gerarLink(organizacao(), u.getId(), FinalidadeLink.CONVITE)
                .orElseThrow(() -> new ApiException(CodigoErro.CONVITE_NAO_APLICAVEL));
        auditoria.registrar(AcaoAuditada.CONVITE_GERADO, ator.id(), RECURSO, u.getId());
        return token;
    }

    private boolean enviarConvite(ComConvite c, UsuarioAutenticado ator) {
        return emails.convite(c.usuario().email(), ator.organizacaoNome(), c.token(), config.validadeConvite());
    }

    private Usuario obter(UUID id) {
        return usuarios.findById(id).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private void gravar(Usuario u) {
        try {
            usuarios.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException c
                    && "usuario_email_uk".equals(c.getConstraintName())) {
                throw new ApiException(CodigoErro.EMAIL_EM_USO);
            }
            throw e;
        }
    }

    private static UUID organizacao() {
        return ContextoOrganizacao.atual().orElseThrow(() -> new IllegalStateException("Sem organização"));
    }

    private static String normalizar(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static UsuarioResumo resumir(Usuario u) {
        return new UsuarioResumo(
                u.getId(), u.getNome(), u.getEmail(), u.getPerfis().stream().sorted().toList(), u.isAtivo(),
                u.temSenha(), u.getCriadoEm(), u.getVersao());
    }
}
