package tccapi.tarefa;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;

public interface TarefaRepository extends JpaRepository<Tarefa, Long> {

    List<Tarefa> findByTccIdAndRemovidoFalseOrderByPrazoEntregaAsc(Long tccId);

    List<Tarefa> findByTccIdAndStatusAndRemovidoFalseOrderByPrazoEntregaAsc(Long tccId, StatusTarefa status);

    Optional<Tarefa> findByIdAndRemovidoFalse(Long id);

    @Query("""
    select t from Tarefa t
    join fetch t.tcc c
    where c.orientador.id = :orientadorId
    and t.removido = false
    and (:status is null or t.status = :status)
    and t.prazoEntrega between :de and :ate
    order by t.prazoEntrega, t.id
    """)
    List<Tarefa> buscarPorOrientador(@Param("orientadorId") Long orientadorId,
                                 @Param("status") StatusTarefa status,
                                 @Param("de") LocalDateTime de,
                                 @Param("ate") LocalDateTime ate);

    List<Tarefa> findByTccIdInAndRemovidoFalse(Collection<Long> tccIds);
                                 
}
