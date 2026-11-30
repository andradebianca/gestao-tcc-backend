package tccapi.termo;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.StatusTcc;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsultaTermoService {

    private static final List<StatusTermo> EM_ABERTO =
            List.of(StatusTermo.AGUARDANDO_ORIENTADOR, StatusTermo.PENDENTE_ASSINATURA);

    private final TermoOficialRepository termos;
    private final ModeloTermoRepository modelos;
    private final TermoService termoService;
    private final AcessoTimeline acesso;

    public TermoResponse buscar(Usuario logado, Long termoId) {
        return TermoResponse.de(termoService.buscarParaLeitura(logado, termoId));
    }

    /** Todos os termos do TCC, do mais novo para o mais antigo, incluindo cancelados e recusados. */
    public List<TermoResponse> doTcc(Usuario logado, Long tccId) {
        var tcc = acesso.buscarTcc(tccId);
        if (logado.getPerfil() != TipoPerfil.ADMINISTRADOR) {
            acesso.exigirMembro(tcc, logado.getId());
        }
        return termos.findByTccIdOrderByDataEventoDesc(tccId).stream()
                .map(TermoResponse::de)
                .toList();
    }

    /** Termos que dependem deste usuário agora: é a vez dele assinar ou falta um documento que ele envia. */
    public List<TermoResponse> esperandoPorMim(Usuario logado) {
        return termos.buscarDosTccsDe(logado.getId(), StatusTermo.PENDENTE_ASSINATURA, StatusTcc.EM_ANDAMENTO).stream()
                .filter(t -> dependeDe(t, logado.getId()))
                .map(TermoResponse::de)
                .toList();
    }

    public Page<TermoResponse> listar(
            Usuario logado, StatusTermo status, boolean semModelo, boolean vencidos, Pageable pageable) {
        AcessoTermo.exigirAdmin(logado);
        List<StatusTermo> filtro = status != null
                ? List.of(status)
                : semModelo || vencidos ? EM_ABERTO : Arrays.asList(StatusTermo.values());
        return termos.buscarParaPainel(filtro, semModelo, vencidos, DocumentoPublicado.hoje(), pageable)
                .map(TermoResponse::de);
    }

    public PainelTermosResponse painel(Usuario logado) {
        AcessoTermo.exigirAdmin(logado);
        Map<StatusTermo, Long> porStatus = new EnumMap<>(StatusTermo.class);
        for (StatusTermo status : StatusTermo.values()) {
            porStatus.put(status, termos.countByStatus(status));
        }
        List<PainelTermosResponse.ModeloFaltando> faltando = Arrays.stream(ModalidadeTcc.values())
                .filter(m -> modelos.findFirstByTipoTermoAndModalidadeAndAtivoTrueOrderByIdDesc(
                                TipoTermo.COMPROMETIMENTO, m)
                        .isEmpty())
                .map(m -> new PainelTermosResponse.ModeloFaltando(TipoTermo.COMPROMETIMENTO, m))
                .toList();
        return new PainelTermosResponse(
                porStatus,
                termos.countByModeloIsNullAndPublicacaoIsNullAndStatusIn(EM_ABERTO),
                termos.contarVencidos(DocumentoPublicado.hoje(), EM_ABERTO),
                faltando,
                termos.contarTccsSemTermo(StatusTcc.EM_ANDAMENTO, TipoTermo.COMPROMETIMENTO));
    }

    private boolean dependeDe(TermoOficial termo, Long usuarioId) {
        PapelSignatario papel =
                acesso.ehOrientador(termo.getTcc(), usuarioId) ? PapelSignatario.ORIENTADOR : PapelSignatario.ALUNO;
        boolean vez = termo.temArquivo()
                && termo.proximaAssinatura().map(a -> a.ehDe(usuarioId)).orElse(false);
        boolean documento =
                termo.getDocumentos().stream().anyMatch(d -> d.estaFaltando() && d.getResponsavel() == papel);
        return vez || documento;
    }
}
