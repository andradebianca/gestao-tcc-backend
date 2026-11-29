package tccapi.reuniao;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReuniaoRepository extends JpaRepository<Reuniao, Long> {

    List<Reuniao> findByTccIdAndRemovidoFalseOrderByDataHoraAsc(Long tccId);

    List<Reuniao> findByTccIdAndStatusAndRemovidoFalseOrderByDataHoraAsc(Long tccId, StatusReuniao status);

    Optional<Reuniao> findByIdAndRemovidoFalse(Long id);

    @Query("""
    select r from Reuniao r
    join fetch r.tcc c
    where c.orientador.id = :orientadorId
    and r.removido = false
    and (:status is null or r.status = :status)
    order by r.dataHora, r.id
    """)
    List<Reuniao> buscarPorOrientador(
            @Param("orientadorId") Long orientadorId, @Param("status") StatusReuniao status);
}
