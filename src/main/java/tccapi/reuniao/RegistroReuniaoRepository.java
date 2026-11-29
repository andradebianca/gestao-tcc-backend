package tccapi.reuniao;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroReuniaoRepository extends JpaRepository<RegistroReuniao, Long> {

    Optional<RegistroReuniao> findByReuniaoId(Long reuniaoId);

    boolean existsByReuniaoId(Long reuniaoId);

    List<RegistroReuniao> findByReuniaoTccId(Long tccId);
}
