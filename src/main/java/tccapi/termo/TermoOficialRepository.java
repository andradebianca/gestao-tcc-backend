package tccapi.termo;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.StatusTcc;

public interface TermoOficialRepository extends JpaRepository<TermoOficial, Long> {

    /** Trava a linha para duas assinaturas não acontecerem ao mesmo tempo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TermoOficial t where t.id = :id")
    Optional<TermoOficial> findByIdForUpdate(@Param("id") Long id);

    /** Só o id do TCC, sem carregar o termo antes da trava. */
    @Query("select t.tcc.id from TermoOficial t where t.id = :id")
    Optional<Long> buscarTccId(@Param("id") Long id);

    List<TermoOficial> findByTccIdOrderByDataEventoDesc(Long tccId);

    List<TermoOficial> findByTccIdAndTipoTermoAndStatusIn(
            Long tccId, TipoTermo tipoTermo, Collection<StatusTermo> status);

    boolean existsByTccIdAndTipoTermo(Long tccId, TipoTermo tipoTermo);

    /** Termos que esperam um modelo ser ativado. */
    List<TermoOficial> findByModeloIsNullAndPublicacaoIsNullAndTipoTermoAndModalidadeAndStatusIn(
            TipoTermo tipoTermo, ModalidadeTcc modalidade, Collection<StatusTermo> status);

    boolean existsByTermoAnteriorId(Long termoAnteriorId);

    /** Termos nesse status dos TCCs em que o usuário é aluno ativo ou orientador. */
    @Query(
            """
            select t from TermoOficial t join t.tcc c left join c.orientador o
            where t.status = :status and c.status = :statusTcc
            and (o.id = :usuarioId or exists (
                select 1 from TccAluno v where v.tcc = c and v.aluno.id = :usuarioId and v.dataSaida is null))
            order by t.dataEvento""")
    List<TermoOficial> buscarDosTccsDe(
            @Param("usuarioId") Long usuarioId,
            @Param("status") StatusTermo status,
            @Param("statusTcc") StatusTcc statusTcc);

    @Query(
            """
            select t from TermoOficial t where t.status in :status
            and (:semModelo = false or (t.modelo is null and t.publicacao is null))
            and (:vencidos = false or exists (
                select 1 from DocumentoPublicado p where p = t.publicacao and p.dataValidade < :hoje))""")
    Page<TermoOficial> buscarParaPainel(
            @Param("status") Collection<StatusTermo> status,
            @Param("semModelo") boolean semModelo,
            @Param("vencidos") boolean vencidos,
            @Param("hoje") LocalDate hoje,
            Pageable pageable);

    @Query(
            """
            select t from TermoOficial t join t.publicacao p
            where t.status = :status and t.tcc.status = :statusTcc and p.dataValidade < :hoje""")
    List<TermoOficial> buscarVencidos(
            @Param("hoje") LocalDate hoje,
            @Param("status") StatusTermo status,
            @Param("statusTcc") StatusTcc statusTcc);

    @Query(
            """
            select count(t) from TermoOficial t join t.publicacao p
            where t.status in :status and p.dataValidade < :hoje""")
    long contarVencidos(@Param("hoje") LocalDate hoje, @Param("status") Collection<StatusTermo> status);

    @Query("select c.id from Tcc c where c.status = :statusTcc order by c.id")
    List<Long> idsDeTccPorStatus(@Param("statusTcc") StatusTcc statusTcc);

    @Query(
            """
            select distinct t.tcc.id from TermoOficial t
            where t.publicacao.id = :publicacaoId and t.status in :status order by t.tcc.id""")
    List<Long> idsDeTccDoDocumento(
            @Param("publicacaoId") Long publicacaoId, @Param("status") Collection<StatusTermo> status);

    List<TermoOficial> findByPublicacaoIdOrderByDataEventoDesc(Long publicacaoId);

    List<TermoOficial> findByTccIdAndPublicacaoIdAndStatusIn(
            Long tccId, Long publicacaoId, Collection<StatusTermo> status);

    boolean existsByTccIdAndPublicacaoId(Long tccId, Long publicacaoId);

    List<TermoOficial> findByTccIdAndPublicacaoIsNotNullAndStatus(Long tccId, StatusTermo status);

    long countByPublicacaoIdAndStatusIn(Long publicacaoId, Collection<StatusTermo> status);

    long countByStatus(StatusTermo status);

    long countByModeloIsNullAndPublicacaoIsNullAndStatusIn(Collection<StatusTermo> status);

    @Query(
            """
            select count(c) from Tcc c where c.status = :statusTcc
            and not exists (select 1 from TermoOficial t where t.tcc = c and t.tipoTermo = :tipo)""")
    long contarTccsSemTermo(@Param("statusTcc") StatusTcc statusTcc, @Param("tipo") TipoTermo tipo);
}
