package br.unirio.cloudpath.identity.infrastructure;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Dados sintéticos, só no perfil dev: duas organizações fictícias. Usa o dono do esquema porque a
 * aplicação não tem permissão para criar organizações. Pode ser repetida sem duplicar.
 */
@Component
@Profile("dev")
@Order(1)
class SementeDesenvolvimento implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(SementeDesenvolvimento.class);
    private static final int TAMANHO_MINIMO = 12;

    private final String url;
    private final String usuarioDono;
    private final String senhaDono;
    private final String senhaDemonstracao;
    private final PasswordEncoder codificador;

    SementeDesenvolvimento(
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.flyway.user}") String usuarioDono,
            @Value("${spring.flyway.password}") String senhaDono,
            @Value("${cloudpath.semente.senha:}") String senhaDemonstracao,
            PasswordEncoder codificador) {
        this.url = url;
        this.usuarioDono = usuarioDono;
        this.senhaDono = senhaDono;
        this.senhaDemonstracao = senhaDemonstracao;
        this.codificador = codificador;
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        if (senhaDemonstracao.length() < TAMANHO_MINIMO) {
            LOG.warn("Semente ignorada: CLOUDPATH_SEED_SENHA precisa de ao menos {} caracteres", TAMANHO_MINIMO);
            return;
        }
        try (var conexao = DriverManager.getConnection(url, usuarioDono, senhaDono)) {
            conexao.setAutoCommit(false);
            organizacao(conexao, 1, "Organização Aurora (fictícia)", "aurora");
            organizacao(conexao, 2, "Organização Boreal (fictícia)", "boreal");
            conexao.commit();
        }
        LOG.info("Dados sintéticos de demonstração disponíveis");
    }

    private void organizacao(Connection conexao, int numero, String nome, String dominio) throws SQLException {
        UUID org = identificador(numero, 0);
        executar(conexao, "select set_config('app.organizacao_id', ?, true)", org.toString());
        executar(conexao, "insert into organizacao (id, nome) values (?, ?) on conflict do nothing", org, nome);
        for (Perfil perfil : Perfil.values()) {
            UUID id = identificador(numero, perfil.ordinal() + 1);
            String papel = perfil.name().toLowerCase(java.util.Locale.ROOT);
            boolean novo = executar(conexao, """
                    insert into usuario (id, organizacao_id, nome, email, senha_hash)
                    values (?, ?, ?, ?, ?) on conflict do nothing
                    """, id, org, "Pessoa " + papel + " de exemplo", papel + "@" + dominio + ".test",
                    codificador.encode(senhaDemonstracao)) == 1;
            // Usuário existente pode ter sido alterado pela interface; a semente não desfaz a mudança.
            if (novo) {
                executar(conexao, "insert into usuario_perfil (usuario_id, perfil) values (?, ?)", id, perfil.name());
            }
        }
    }

    /** UUID v4 válido e previsível: 0000000N-0000-4000-8000-00000000000S. */
    private static UUID identificador(int organizacao, int sequencia) {
        return new UUID(((long) organizacao << 32) | 0x4000L, 0x8000_0000_0000_0000L | sequencia);
    }

    private static int executar(Connection conexao, String sql, Object... parametros) throws SQLException {
        try (var comando = conexao.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                comando.setObject(i + 1, parametros[i]);
            }
            return comando.execute() ? 0 : comando.getUpdateCount();
        }
    }
}
