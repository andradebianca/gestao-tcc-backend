package tccapi.avaliacao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tccapi.notificacao.TipoEvento;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.StatusTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccAluno;
import tccapi.tcc.TccRepository;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/**
 * Avaliações (prazos de nota) cadastradas pelo administrador e as notas que o orientador lança em cada TCC.
 *
 * <p>Uma avaliação vale para os TCCs da mesma etapa. A nota é do TCC: numa dupla, os dois alunos veem a mesma.
 */
@Service
@RequiredArgsConstructor
public class AvaliacaoService {

    private final AvaliacaoRepository avaliacoes;
    private final NotaRepository notas;
    private final TccRepository tccRepository;
    private final UsuarioRepository usuarios;
    private final AcessoTimeline acesso;
    private final ApplicationEventPublisher eventos;

    // ---------- administrador ----------

    /** Cadastra e avisa os orientadores que têm TCC em andamento na etapa. */
    @Transactional
    public AvaliacaoResponse criar(Usuario logado, AvaliacaoRequest request) {
        exigirAdmin(logado);
        Avaliacao avaliacao = avaliacoes.save(new Avaliacao(
                request.nome(),
                request.instrucoes(),
                request.etapa(),
                request.dataLimite(),
                request.notaMaxima(),
                usuarios.getReferenceById(logado.getId())));
        pendentesPorOrientador(avaliacao)
                .forEach((orientadorId, qtd) -> avisar(orientadorId, TipoEvento.AVALIACAO_ABERTA, avaliacao, null, qtd));
        return resposta(avaliacao, logado);
    }

    /** Adiar reabre o lançamento de uma avaliação cujo prazo já passou. */
    @Transactional
    public AvaliacaoResponse alterarPrazo(Usuario logado, Long id, LocalDate novaData) {
        exigirAdmin(logado);
        Avaliacao avaliacao = buscar(id);
        avaliacao.alterarPrazo(novaData);
        return resposta(avaliacao, logado);
    }

    @Transactional
    public AvaliacaoResponse retirar(Usuario logado, Long id) {
        exigirAdmin(logado);
        Avaliacao avaliacao = buscar(id);
        avaliacao.retirar();
        return resposta(avaliacao, logado);
    }

    // ---------- consulta ----------

    /** O administrador vê todas, inclusive as retiradas; os demais, só as que valem. */
    @Transactional(readOnly = true)
    public List<AvaliacaoResponse> listar(Usuario logado, EtapaTcc etapa) {
        List<Avaliacao> lista = ehAdmin(logado)
                ? avaliacoes.findAllByOrderByDataLimiteAscIdAsc()
                : avaliacoes.findByRetiradaFalseOrderByDataLimiteAscIdAsc();
        return lista.stream()
                .filter(a -> etapa == null || a.getEtapa() == etapa)
                .map(a -> resposta(a, logado))
                .toList();
    }

    @Transactional(readOnly = true)
    public AvaliacaoResponse buscarPorId(Usuario logado, Long id) {
        return resposta(buscarVisivel(logado, id), logado);
    }

    /**
     * Planilha de notas da avaliação: o administrador vê todos os TCCs da etapa, o orientador só os que orienta.
     * Entram os TCCs em andamento e qualquer um que já tenha nota.
     */
    @Transactional(readOnly = true)
    public List<NotaTccResponse> notasDaAvaliacao(Usuario logado, Long id) {
        Avaliacao avaliacao = buscarVisivel(logado, id);
        if (!ehAdmin(logado) && logado.getPerfil() != TipoPerfil.ORIENTADOR) {
            throw new AccessDeniedException("Apenas o administrador e os orientadores veem as notas da avaliação.");
        }
        Map<Long, Nota> porTcc = notas.findByAvaliacaoId(id).stream()
                .collect(Collectors.toMap(n -> n.getTcc().getId(), Function.identity()));

        Map<Long, Tcc> tccs = new LinkedHashMap<>();
        tccsEmAndamento(avaliacao.getEtapa()).forEach(t -> tccs.put(t.getId(), t));
        porTcc.values().forEach(n -> tccs.putIfAbsent(n.getTcc().getId(), n.getTcc()));

        return tccs.values().stream()
                .filter(t -> ehAdmin(logado) || acesso.ehOrientador(t, logado.getId()))
                .sorted(Comparator.comparing(Tcc::getTitulo, String.CASE_INSENSITIVE_ORDER))
                .map(t -> linha(avaliacao, t, porTcc.get(t.getId())))
                .toList();
    }

    /** O que o aluno vê: as avaliações da etapa do TCC e as notas dele. Também para o orientador e o admin. */
    @Transactional(readOnly = true)
    public List<NotaDoTccResponse> notasDoTcc(Usuario logado, Long tccId) {
        Tcc tcc = acesso.buscarTcc(tccId);
        if (!ehAdmin(logado)) {
            acesso.exigirMembro(tcc, logado.getId());
        }
        Map<Long, Nota> porAvaliacao = notas.findByTccId(tccId).stream()
                .filter(n -> !n.getAvaliacao().isRetirada())
                .collect(Collectors.toMap(n -> n.getAvaliacao().getId(), Function.identity()));

        Map<Long, Avaliacao> lista = new LinkedHashMap<>();
        avaliacoes.findByRetiradaFalseAndEtapaOrderByDataLimiteAscIdAsc(tcc.getEtapa())
                .forEach(a -> lista.put(a.getId(), a));
        porAvaliacao.values().forEach(n -> lista.putIfAbsent(n.getAvaliacao().getId(), n.getAvaliacao()));

        return lista.values().stream()
                .sorted(Comparator.comparing(Avaliacao::getDataLimite).thenComparing(Avaliacao::getId))
                .map(a -> notaDoTcc(a, porAvaliacao.get(a.getId())))
                .toList();
    }

    // ---------- orientador ----------

    /** Lança ou corrige a nota de um TCC que o logado orienta, dentro do prazo. Avisa os alunos. */
    @Transactional
    public NotaTccResponse lancarNota(Usuario logado, Long avaliacaoId, Long tccId, LancarNotaRequest request) {
        Avaliacao avaliacao = buscar(avaliacaoId);
        // trava o TCC para dois lançamentos ao mesmo tempo não criarem duas notas
        Tcc tcc = tccRepository
                .findByIdForUpdate(tccId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("TCC não encontrado."));
        acesso.exigirOrientador(tcc, logado.getId());
        avaliacao.exigirAbertaParaLancamento();
        if (tcc.getEtapa() != avaliacao.getEtapa()) {
            throw new RegraNegocioException(
                    "Esta avaliação é do " + avaliacao.getEtapa() + " e o TCC está no " + tcc.getEtapa() + ".");
        }
        if (tcc.getStatus() != StatusTcc.EM_ANDAMENTO) {
            throw new RegraNegocioException("Só é possível lançar nota em um TCC em andamento.");
        }

        Usuario orientador = usuarios.getReferenceById(logado.getId());
        Optional<Nota> existente = notas.findByAvaliacaoIdAndTccId(avaliacaoId, tccId);
        Nota nota;
        if (existente.isPresent()) {
            nota = existente.get();
            nota.corrigir(request.nota(), request.comentario(), orientador);
        } else {
            nota = notas.save(new Nota(avaliacao, tcc, request.nota(), request.comentario(), orientador));
        }
        tcc.participantesAtivos().forEach(
                p -> avisar(p.getAluno().getId(), TipoEvento.NOTA_LANCADA, avaliacao, tcc, null));
        return linha(avaliacao, tcc, nota);
    }

    /** Lembrete aos orientadores com nota pendente em avaliação que vence nos próximos dias. */
    @Transactional(readOnly = true)
    public void lembrarPrazos(int diasDeAntecedencia) {
        LocalDate hoje = Avaliacao.hoje();
        avaliacoes.findByRetiradaFalseAndDataLimiteBetween(hoje, hoje.plusDays(diasDeAntecedencia))
                .forEach(a -> pendentesPorOrientador(a)
                        .forEach((orientadorId, qtd) ->
                                avisar(orientadorId, TipoEvento.NOTA_PRAZO_PROXIMO, a, null, qtd)));
    }

    // ---------- apoio ----------

    /** Quantos TCCs em andamento da etapa estão sem nota, por orientador. */
    private Map<Long, Integer> pendentesPorOrientador(Avaliacao avaliacao) {
        List<Long> comNota = notas.findByAvaliacaoId(avaliacao.getId()).stream()
                .map(n -> n.getTcc().getId())
                .toList();
        return tccsEmAndamento(avaliacao.getEtapa()).stream()
                .filter(Tcc::temOrientador)
                .filter(t -> !comNota.contains(t.getId()))
                .collect(Collectors.groupingBy(
                        t -> t.getOrientador().getId(), LinkedHashMap::new, Collectors.summingInt(t -> 1)));
    }

    private List<Tcc> tccsEmAndamento(EtapaTcc etapa) {
        return tccRepository.findByEtapaAndStatusOrderByTituloAsc(etapa, StatusTcc.EM_ANDAMENTO);
    }

    private AvaliacaoResponse resposta(Avaliacao a, Usuario logado) {
        Long lancadas = null;
        Long pendentes = null;
        if (ehAdmin(logado) || logado.getPerfil() == TipoPerfil.ORIENTADOR) {
            List<Long> comNota = notas.findByAvaliacaoId(a.getId()).stream()
                    .filter(n -> ehAdmin(logado) || acesso.ehOrientador(n.getTcc(), logado.getId()))
                    .map(n -> n.getTcc().getId())
                    .toList();
            lancadas = (long) comNota.size();
            pendentes = tccsEmAndamento(a.getEtapa()).stream()
                    .filter(t -> ehAdmin(logado) || acesso.ehOrientador(t, logado.getId()))
                    .filter(t -> !comNota.contains(t.getId()))
                    .count();
        }
        return new AvaliacaoResponse(
                a.getId(),
                a.getNome(),
                a.getInstrucoes(),
                a.getEtapa(),
                a.getDataLimite(),
                a.prazoEncerrado(),
                a.getNotaMaxima(),
                a.isRetirada(),
                a.getCriadoPor().getNome(),
                a.getCriadoEm(),
                lancadas,
                pendentes);
    }

    private static NotaTccResponse linha(Avaliacao a, Tcc t, Nota n) {
        return new NotaTccResponse(
                a.getId(),
                t.getId(),
                t.getTitulo(),
                t.getStatus(),
                t.participantesAtivos().stream().map(TccAluno::getAluno).map(Usuario::getNome).toList(),
                t.temOrientador() ? t.getOrientador().getId() : null,
                t.temOrientador() ? t.getOrientador().getNome() : null,
                n == null ? null : n.getValor(),
                a.getNotaMaxima(),
                n == null ? null : n.getComentario(),
                n == null ? null : n.getLancadaEm(),
                n == null ? null : n.getAtualizadaEm());
    }

    private static NotaDoTccResponse notaDoTcc(Avaliacao a, Nota n) {
        BigDecimal valor = n == null ? null : n.getValor();
        return new NotaDoTccResponse(
                a.getId(),
                a.getNome(),
                a.getInstrucoes(),
                a.getEtapa(),
                a.getDataLimite(),
                a.prazoEncerrado(),
                a.getNotaMaxima(),
                valor,
                n == null ? null : n.getComentario(),
                n == null ? null : n.getLancadaPor().getNome(),
                n == null ? null : n.getLancadaEm(),
                n == null ? null : n.getAtualizadaEm());
    }

    private void avisar(Long destinatarioId, TipoEvento evento, Avaliacao a, Tcc tcc, Integer pendentes) {
        eventos.publishEvent(new AvaliacaoAviso(
                destinatarioId,
                evento,
                new AvaliacaoAviso.Dados(
                        a.getId(),
                        a.getNome(),
                        a.getDataLimite(),
                        tcc == null ? null : tcc.getId(),
                        tcc == null ? null : tcc.getTitulo(),
                        pendentes)));
    }

    private Avaliacao buscar(Long id) {
        return avaliacoes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Avaliação não encontrada."));
    }

    /** Retirada só existe para o administrador. */
    private Avaliacao buscarVisivel(Usuario logado, Long id) {
        Avaliacao avaliacao = buscar(id);
        if (avaliacao.isRetirada() && !ehAdmin(logado)) {
            throw new RecursoNaoEncontradoException("Avaliação não encontrada.");
        }
        return avaliacao;
    }

    /** Verifica pelo perfil do usuário (o mesmo valor que define o papel ROLE_*). */
    private static boolean ehAdmin(Usuario logado) {
        return logado.getPerfil() == TipoPerfil.ADMINISTRADOR;
    }

    private static void exigirAdmin(Usuario logado) {
        if (!ehAdmin(logado)) {
            throw new AccessDeniedException("Apenas o administrador pode fazer esta ação.");
        }
    }
}
