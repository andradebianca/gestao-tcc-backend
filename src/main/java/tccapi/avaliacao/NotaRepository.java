package tccapi.avaliacao;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotaRepository extends JpaRepository<Nota, Long> {

    Optional<Nota> findByAvaliacaoIdAndTccId(Long avaliacaoId, Long tccId);

    List<Nota> findByAvaliacaoId(Long avaliacaoId);

    List<Nota> findByTccId(Long tccId);
}
