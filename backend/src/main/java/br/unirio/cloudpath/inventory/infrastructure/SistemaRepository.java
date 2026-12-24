package br.unirio.cloudpath.inventory.infrastructure;

import br.unirio.cloudpath.inventory.domain.FiltroSistemas;
import br.unirio.cloudpath.inventory.domain.Sistema;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Sistemas excluídos nunca são devolvidos. */
public interface SistemaRepository extends JpaRepository<Sistema, UUID> {

    /** {@code filtro.nome()} vazio encontra todos. */
    @Query("""
            select s from Sistema s
             where s.excluidoEm is null
               and locate(function('normalizar_busca', :#{#filtro.nome()}), s.nomeBusca) > 0
               and (:#{#filtro.ambiente()} is null or s.ambiente = :#{#filtro.ambiente()})
               and (:#{#filtro.criticidade()} is null or s.criticidade = :#{#filtro.criticidade()})
               and (:#{#filtro.situacao()} is null or s.situacao = :#{#filtro.situacao()})
            """)
    Page<Sistema> filtrar(FiltroSistemas filtro, Pageable pagina);

    @Query("select s from Sistema s where s.id = :id and s.excluidoEm is null")
    Optional<Sistema> buscar(UUID id);

    /** Impede a exclusão do sistema até o fim da transação, sem bloquear outros vínculos. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from Sistema s where s.id = :id and s.excluidoEm is null")
    Optional<Sistema> buscarParaVincular(UUID id);

    /** Espera os vínculos em andamento terminarem e impede novos. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sistema s where s.id = :id and s.excluidoEm is null")
    Optional<Sistema> buscarParaExcluir(UUID id);

    /** Sistemas não excluídos que dependem do indicado, sem repetição e em ordem de nome. */
    @Query("""
            select s from Sistema s
             where s.excluidoEm is null
               and exists (select 1 from Dependencia d where d.origem = s and d.destino.id = :id)
             order by s.nomeBusca, s.id
            """)
    List<Sistema> dependentes(UUID id);
}
