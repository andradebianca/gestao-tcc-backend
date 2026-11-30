package tccapi.termo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentoPublicadoRepository extends JpaRepository<DocumentoPublicado, Long> {

    List<DocumentoPublicado> findByRetiradoFalseOrderByIdAsc();

    List<DocumentoPublicado> findAllByOrderByIdDesc();
}
