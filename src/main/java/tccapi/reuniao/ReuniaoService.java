package tccapi.reuniao;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.PermissaoTcc;
import tccapi.tcc.Tcc;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/**
 * Regras de permissão das reuniões:
 *
 * <ul>
 *   <li>listar e buscar: qualquer membro do TCC (participante ativo ou orientador);
 *   <li>criar e cancelar: o orientador, ou o aluno com GERENCIAR_REUNIOES (o líder sempre tem);
 *   <li>criada pelo orientador já nasce CONFIRMADA; criada por aluno nasce AGENDADA;
 *   <li>confirmar e recusar: apenas o orientador do TCC;
 *   <li>editar e remover: apenas o autor da reunião, que, sendo aluno, também precisa de GERENCIAR_REUNIOES;
 *   <li>registro (ata): qualquer membro, depois do horário de uma reunião confirmada.
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ReuniaoService {

    private final ReuniaoRepository reuniaoRepository;
    private final RegistroReuniaoRepository registroRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoTimeline acesso;

    // ---------- Reunião ----------

    @Transactional
    public ReuniaoResponse criar(Long usuarioId, ReuniaoRequest request) {
        Tcc tcc = acesso.buscarTcc(request.tccId());
        acesso.exigirMembro(tcc, usuarioId);
        acesso.exigirTccEmAndamento(tcc);
        exigirGestao(tcc, usuarioId);
        if (!tcc.temOrientador()) {
            throw new RegraNegocioException("O TCC precisa ter um orientador para marcar reuniões.");
        }

        Usuario autor = usuarioRepository.getReferenceById(usuarioId);
        Reuniao reuniao = new Reuniao(
                tcc,
                autor,
                request.titulo(),
                request.descricao(),
                request.dataHora(),
                request.localOuLink(),
                acesso.ehOrientador(tcc, usuarioId));

        reuniaoRepository.save(reuniao);
        return ReuniaoResponse.from(reuniao);
    }

    /** Reuniões do TCC ordenadas pela data, opcionalmente filtradas por status. */
    @Transactional(readOnly = true)
    public List<ReuniaoResponse> listarPorTcc(Long usuarioId, Long tccId, StatusReuniao status) {
        Tcc tcc = acesso.buscarTcc(tccId);
        acesso.exigirMembro(tcc, usuarioId);

        List<Reuniao> reunioes = status == null
                ? reuniaoRepository.findByTccIdAndRemovidoFalseOrderByDataHoraAsc(tccId)
                : reuniaoRepository.findByTccIdAndStatusAndRemovidoFalseOrderByDataHoraAsc(tccId, status);

        return reunioes.stream().map(ReuniaoResponse::from).toList();
    }

    /** Reuniões de todos os TCCs orientados. Só o próprio orientador pode consultar. */
    @Transactional(readOnly = true)
    public List<ReuniaoResponse> listarPorOrientador(Long usuarioId, Long orientadorId, StatusReuniao status) {
        if (!usuarioId.equals(orientadorId)) {
            throw new AccessDeniedException("Acesso permitido apenas ao próprio orientador.");
        }
        return reuniaoRepository.buscarPorOrientador(orientadorId, status).stream()
                .map(ReuniaoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReuniaoResponse buscarPorId(Long usuarioId, Long id) {
        Reuniao reuniao = buscarEntidade(id);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        return ReuniaoResponse.from(reuniao);
    }

    @Transactional
    public ReuniaoResponse editar(Long usuarioId, Long id, ReuniaoUpdateRequest request) {
        Reuniao reuniao = buscarEntidade(id);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        exigirGestao(reuniao.getTcc(), usuarioId);
        exigirAutor(reuniao, usuarioId);
        acesso.exigirTccEmAndamento(reuniao.getTcc());

        // Se um aluno altera a reunião, o orientador precisa confirmar de novo.
        reuniao.editar(
                request.titulo(),
                request.descricao(),
                request.dataHora(),
                request.localOuLink(),
                acesso.ehOrientador(reuniao.getTcc(), usuarioId));
        return ReuniaoResponse.from(reuniao);
    }

    /** Exclusão lógica (removido = true), para manter o histórico do TCC. */
    @Transactional
    public void remover(Long usuarioId, Long id) {
        Reuniao reuniao = buscarEntidade(id);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        exigirGestao(reuniao.getTcc(), usuarioId);
        exigirAutor(reuniao, usuarioId);
        if (reuniao.getStatus() == StatusReuniao.REALIZADA) {
            throw new RegraNegocioException("Não é possível remover uma reunião já realizada.");
        }
        reuniao.remover();
    }

    @Transactional
    public ReuniaoResponse confirmar(Long usuarioId, Long id) {
        Reuniao reuniao = buscarEntidade(id);
        acesso.exigirOrientador(reuniao.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(reuniao.getTcc());

        reuniao.confirmar();
        return ReuniaoResponse.from(reuniao);
    }

    @Transactional
    public ReuniaoResponse recusar(Long usuarioId, Long id, MotivoRequest request) {
        Reuniao reuniao = buscarEntidade(id);
        acesso.exigirOrientador(reuniao.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(reuniao.getTcc());

        reuniao.recusar(request.motivo());
        return ReuniaoResponse.from(reuniao);
    }

    @Transactional
    public ReuniaoResponse cancelar(Long usuarioId, Long id, MotivoRequest request) {
        Reuniao reuniao = buscarEntidade(id);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        exigirGestao(reuniao.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(reuniao.getTcc());

        reuniao.cancelar(request.motivo());
        return ReuniaoResponse.from(reuniao);
    }

    // ---------- Registro (ata) ----------

    @Transactional
    public RegistroReuniaoResponse registrar(Long usuarioId, Long reuniaoId, RegistroReuniaoRequest request) {
        Reuniao reuniao = buscarEntidade(reuniaoId);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(reuniao.getTcc());
        if (registroRepository.existsByReuniaoId(reuniaoId)) {
            throw new RegraNegocioException("Esta reunião já possui registro.");
        }

        Usuario registradoPor = usuarioRepository.getReferenceById(usuarioId);
        RegistroReuniao registro = new RegistroReuniao(
                reuniao,
                registradoPor,
                request.ata(),
                request.observacoes(),
                request.realizadaEm(),
                request.alunoCompareceu(),
                request.orientadorCompareceu(),
                request.justificativaAluno(),
                request.justificativaOrientador());

        registroRepository.save(registro);
        return RegistroReuniaoResponse.from(registro);
    }

    @Transactional(readOnly = true)
    public RegistroReuniaoResponse buscarRegistro(Long usuarioId, Long reuniaoId) {
        Reuniao reuniao = buscarEntidade(reuniaoId);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        return RegistroReuniaoResponse.from(buscarRegistroEntidade(reuniaoId));
    }

    /** Só quem registrou pode editar a ata. */
    @Transactional
    public RegistroReuniaoResponse editarRegistro(Long usuarioId, Long reuniaoId, RegistroReuniaoRequest request) {
        Reuniao reuniao = buscarEntidade(reuniaoId);
        acesso.exigirMembro(reuniao.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(reuniao.getTcc());
        RegistroReuniao registro = buscarRegistroEntidade(reuniaoId);
        if (!registro.getRegistradoPor().getId().equals(usuarioId)) {
            throw new AccessDeniedException("Apenas quem registrou a reunião pode editar o registro.");
        }

        registro.editar(
                request.ata(),
                request.observacoes(),
                request.realizadaEm(),
                request.alunoCompareceu(),
                request.orientadorCompareceu(),
                request.justificativaAluno(),
                request.justificativaOrientador());
        return RegistroReuniaoResponse.from(registro);
    }

    // ---------- Helpers ----------

    /** O orientador não depende das permissões, que são só dos alunos. */
    private void exigirGestao(Tcc tcc, Long usuarioId) {
        if (!acesso.ehOrientador(tcc, usuarioId)) {
            tcc.exigirPermissao(usuarioId, PermissaoTcc.GERENCIAR_REUNIOES);
        }
    }

    private void exigirAutor(Reuniao reuniao, Long usuarioId) {
        if (!reuniao.ehAutor(usuarioId)) {
            throw new AccessDeniedException("Apenas o autor pode alterar ou remover a reunião.");
        }
    }

    private Reuniao buscarEntidade(Long id) {
        return reuniaoRepository
                .findByIdAndRemovidoFalse(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reunião não encontrada."));
    }

    private RegistroReuniao buscarRegistroEntidade(Long reuniaoId) {
        return registroRepository
                .findByReuniaoId(reuniaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Esta reunião ainda não possui registro."));
    }
}
