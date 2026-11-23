package tccapi.timeline;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimelineRepository extends JpaRepository<Timeline, Long> {

    /** Inclui os removidos. */
    List<Timeline> findByTccId(Long tccId);

    List<Timeline> findByTccIdAndRemovidoFalseOrderByDataEventoDesc(Long tccId);

    List<Timeline> findByTccIdAndTipoAndRemovidoFalseOrderByDataEventoDesc(Long tccId, TipoEvento tipo);
}