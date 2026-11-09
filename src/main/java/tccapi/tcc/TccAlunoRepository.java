package tccapi.tcc;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TccAlunoRepository extends JpaRepository<TccAluno, Long> {
    List<TccAluno> findByTccIdAndDataSaidaIsNull(Long tccId);

    long countByTccIdAndDataSaidaIsNull(Long tccId);

    List<TccAluno> findByAlunoIdAndDataSaidaIsNull(Long alunoId);

    boolean existsByTccIdAndAlunoIdAndDataSaidaIsNull(Long tccId, Long alunoId);

    boolean existsByAlunoIdAndDataSaidaIsNullAndTcc_Status(Long alunoId, StatusTcc status);

    @Query("SELECT ta FROM TccAluno ta WHERE ta.aluno.id = :alunoId AND ta.dataSaida IS NULL")
    Optional<TccAluno> findTccAtivoByAlunoId(@Param("alunoId") Long alunoId);

    Optional<TccAluno> findFirstByAlunoIdAndDataSaidaIsNullAndTcc_Status(Long alunoId, StatusTcc status);

    /** Sem TCC em andamento, ou com um que ainda não tem tema. */
    default boolean alunoSemIdeia(Long alunoId) {
        return findFirstByAlunoIdAndDataSaidaIsNullAndTcc_Status(alunoId, StatusTcc.EM_ANDAMENTO)
                .map(v -> v.getTcc().isSemIdeia())
                .orElse(true);
    }
}
