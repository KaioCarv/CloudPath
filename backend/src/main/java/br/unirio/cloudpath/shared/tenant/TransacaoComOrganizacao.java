package br.unirio.cloudpath.shared.tenant;

import jakarta.persistence.EntityManagerFactory;
import java.sql.SQLException;
import java.util.UUID;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Informa a organização ao PostgreSQL no início de cada transação (ADR 0003). O valor é local à
 * transação e, portanto, não sobrevive na conexão devolvida ao pool.
 */
class TransacaoComOrganizacao extends JpaTransactionManager {

    TransacaoComOrganizacao(EntityManagerFactory fabrica) {
        super(fabrica);
    }

    @Override
    protected void doBegin(Object transacao, TransactionDefinition definicao) {
        super.doBegin(transacao, definicao);
        String organizacao = ContextoOrganizacao.atual().map(UUID::toString).orElse("");
        try {
            var conexao = (ConnectionHolder) TransactionSynchronizationManager.getResource(getDataSource());
            if (conexao == null) {
                throw new CannotCreateTransactionException("Conexão JDBC indisponível na transação");
            }
            try (var comando = conexao.getConnection()
                    .prepareStatement("select set_config('app.organizacao_id', ?, true)")) {
                comando.setString(1, organizacao);
                comando.execute();
            }
        } catch (SQLException | RuntimeException e) {
            doCleanupAfterCompletion(transacao);
            throw new CannotCreateTransactionException("Falha ao definir a organização da transação", e);
        }
    }
}
