package tccapi.aluno;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tccapi.tcc.StatusTcc;

public interface AlunoRepository extends JpaRepository<Aluno, Long> {

    boolean existsByEmail(String email);

    Optional<Aluno> findByEmail(String email);

    boolean existsByMatricula(Integer matricula);

    /** Trava o aluno enquanto ele ainda não tem TCC para travar. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Aluno a where a.id = :id")
    Optional<Aluno> findByIdForUpdate(@Param("id") Long id);

    @Query(
            """
    SELECT a FROM Aluno a
    WHERE a.id <> :alunoLogadoId
      AND NOT EXISTS (
          SELECT 1 FROM TccAluno ta
          WHERE ta.aluno = a
            AND ta.dataSaida IS NULL
            AND ta.tcc.status = :emAndamento)
    ORDER BY a.nome
""")
    List<Aluno> buscarSemTccAtivo(
            @Param("alunoLogadoId") Long alunoLogadoId, @Param("emAndamento") StatusTcc emAndamento);
}
