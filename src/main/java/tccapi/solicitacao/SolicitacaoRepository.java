package tccapi.solicitacao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SolicitacaoRepository extends JpaRepository<Solicitacao, Long> {

    /**
     * Convites endereçados ao usuário e os pedidos de ingresso dos TCCs que ele lidera hoje, qualquer que seja o
     * destinatário gravado.
     */
    @Query(
            """
            select s from Solicitacao s
            where s.status in :status
            and ((s.tipo <> tccapi.solicitacao.TipoSolicitacao.INGRESSO and s.destinatario.id = :usuarioId)
                or (s.tipo = tccapi.solicitacao.TipoSolicitacao.INGRESSO and s.solicitante.id <> :usuarioId
                    and s.tcc.id in :tccsLiderados))""")
    Page<Solicitacao> buscarRecebidas(
            @Param("usuarioId") Long usuarioId,
            @Param("tccsLiderados") Collection<Long> tccsLiderados,
            @Param("status") Collection<StatusSolicitacao> status,
            Pageable pageable);

    /** Só o id do TCC, sem carregar a solicitação antes da trava. */
    @Query("select s.tcc.id from Solicitacao s where s.id = :id")
    Optional<Long> buscarTccId(@Param("id") Long id);

    @Query("select s.solicitante.id from Solicitacao s where s.id = :id")
    Optional<Long> buscarSolicitanteId(@Param("id") Long id);

    boolean existsBySolicitanteIdAndDestinatarioIdAndTipoAndStatus(
            Long solicitanteId, Long destinatarioId, TipoSolicitacao tipo, StatusSolicitacao status);

    /** Pendentes sem TCC que o aluno enviou, e os convites de dupla sem TCC que ele recebeu. */
    @Query(
            """
            select s from Solicitacao s
            where s.tcc is null
              and s.status = tccapi.solicitacao.StatusSolicitacao.PENDENTE
              and (s.solicitante.id = :alunoId
                  or (s.tipo = tccapi.solicitacao.TipoSolicitacao.PARTICIPACAO and s.destinatario.id = :alunoId))""")
    List<Solicitacao> buscarPendentesSemTcc(@Param("alunoId") Long alunoId);

    List<Solicitacao> findByTccId(Long tccId);

    List<Solicitacao> findByTccIdAndSolicitanteIdAndStatus(Long tccId, Long solicitanteId, StatusSolicitacao status);

    Page<Solicitacao> findBySolicitanteId(Long solicitanteId, Pageable pageable);

    Page<Solicitacao> findBySolicitanteIdAndStatus(Long solicitanteId, StatusSolicitacao status, Pageable pageable);

    Page<Solicitacao> findByTccId(Long tccId, Pageable pageable);

    boolean existsByTccIdAndTipoAndStatus(Long tccId, TipoSolicitacao tipo, StatusSolicitacao status);

    boolean existsByTccIdAndTipoAndSolicitanteIdAndStatus(
            Long tccId, TipoSolicitacao tipo, Long solicitanteId, StatusSolicitacao status);

    List<Solicitacao> findByTccIdAndTipoInAndStatus(
            Long tccId, Collection<TipoSolicitacao> tipos, StatusSolicitacao status);

    Page<Solicitacao> findByTccIdAndStatus(Long tccId, StatusSolicitacao status, Pageable pageable);
}
