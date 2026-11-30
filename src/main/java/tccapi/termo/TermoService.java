package tccapi.termo;

import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.shared.arquivos.LinkTemporario;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.StatusTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccAluno;
import tccapi.tcc.TccAlunoRepository;
import tccapi.tcc.TccRepository;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/**
 * Geração do termo de compromisso e o que acontece com ele quando o TCC muda.
 *
 * <p>Os métodos chamados por outros módulos exigem a transação de quem chama: o termo muda junto com o TCC ou
 * nada muda. Nenhum deles chama a API de arquivos, para que uma falha nela não impeça o vínculo.
 *
 * <p>O modelo (individual ou dupla) segue o número de alunos no momento, e não a modalidade declarada do TCC.
 */
@Service
@RequiredArgsConstructor
public class TermoService {

    private static final TipoTermo TIPO = TipoTermo.COMPROMETIMENTO;

    /** Termos que ainda valem: recusados e cancelados são só histórico. */
    private static final List<StatusTermo> VIGENTES =
            List.of(StatusTermo.AGUARDANDO_ORIENTADOR, StatusTermo.PENDENTE_ASSINATURA, StatusTermo.ASSINADO);

    private final TermoOficialRepository termos;
    private final ModeloTermoRepository modelos;
    private final TccRepository tccRepository;
    private final TccAlunoRepository tccAlunoRepository;
    private final UsuarioRepository usuarios;
    private final AvisosTermo avisos;
    private final AcessoTimeline acesso;
    private final ArquivosClient arquivos;
    private final TravaTermo trava;
    private final DocumentoPublicadoRepository publicacoes;

    /** O compromisso e os documentos publicados que ainda estão dentro da validade. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoCriarTcc(Tcc tcc, Long autorId) {
        gerar(tcc, autorId);
        publicacoes.findByRetiradoFalseOrderByIdAsc().stream()
                .filter(p -> !p.venceu())
                .forEach(p -> criarDeDocumento(tcc, p, autorId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void criarDeDocumento(Tcc tcc, DocumentoPublicado publicacao, Long autorId) {
        List<Aluno> alunos = alunosEmOrdem(tcc);
        if (!alunos.isEmpty()) {
            publicar(
                    new TermoOficial(tcc, usuarios.getReferenceById(autorId), publicacao, modalidadeDe(alunos)),
                    alunos);
        }
    }

    /**
     * Um aluno entrou ou saiu: o que depende de quem são os alunos vira histórico e nasce outro. Documento de envio
     * já entregue continua valendo.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoMudarAlunos(Tcc tcc, Long autorId, String motivo) {
        vigentes(tcc).forEach(t -> t.cancelar(motivo));
        gerar(tcc, autorId);
        for (DocumentoPublicado publicacao : publicacoes.findByRetiradoFalseOrderByIdAsc()) {
            if (!termos.existsByTccIdAndPublicacaoId(tcc.getId(), publicacao.getId())) {
                continue;
            }
            List<TermoOficial> atuais =
                    termos.findByTccIdAndPublicacaoIdAndStatusIn(tcc.getId(), publicacao.getId(), VIGENTES);
            boolean entregue = publicacao.getFinalidade() == FinalidadeDocumento.ENVIO
                    && atuais.stream().anyMatch(t -> t.getStatus() == StatusTermo.ASSINADO);
            if (!entregue) {
                atuais.forEach(t -> t.cancelar(motivo));
                criarDeDocumento(tcc, publicacao, autorId);
            }
        }
    }

    /** Libera o que esperava orientador; TCC antigo, sem compromisso, ganha um agora. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoDefinirOrientador(Tcc tcc, Long autorId) {
        List<Aluno> alunos = alunosEmOrdem(tcc);
        termos.findByTccIdAndPublicacaoIsNotNullAndStatus(tcc.getId(), StatusTermo.AGUARDANDO_ORIENTADOR)
                .forEach(t -> liberar(t, alunos));
        List<TermoOficial> vigentes = vigentes(tcc);
        if (vigentes.isEmpty()) {
            gerar(tcc, autorId);
            return;
        }
        vigentes.stream()
                .filter(t -> t.getStatus() == StatusTermo.AGUARDANDO_ORIENTADOR)
                .forEach(t -> liberar(t, alunos));
    }

    private void liberar(TermoOficial termo, List<Aluno> alunos) {
        if (termo.pedeAssinatura()) {
            termo.liberarParaAssinatura(alunos, termo.getTcc().getOrientador());
        } else {
            termo.liberarParaEnvio();
        }
        avisos.avisarVez(termo);
    }

    /** Ação manual do administrador para os TCCs cadastrados antes deste módulo. */
    @Transactional
    public int gerarPendentes(Usuario logado) {
        AcessoTermo.exigirAdmin(logado);
        int gerados = 0;
        for (Tcc candidato : tccRepository.findByStatus(StatusTcc.EM_ANDAMENTO)) {
            // trava o TCC para um convite aceito ao mesmo tempo não gerar um segundo termo
            Tcc tcc = tccRepository.findByIdForUpdate(candidato.getId()).orElseThrow();
            // quem já teve um termo, mesmo recusado, fica de fora: recusado se resolve reabrindo
            if (!termos.existsByTccIdAndTipoTermo(tcc.getId(), TIPO) && gerar(tcc, logado.getId())) {
                gerados++;
            }
        }
        return gerados;
    }

    /**
     * Chamado antes de excluir um TCC. Havendo assinatura, os termos são evidência e a exclusão é recusada; sem
     * nenhuma, eles são apagados junto.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoExcluirTcc(Tcc tcc) {
        List<TermoOficial> todos = termos.findByTccIdOrderByDataEventoDesc(tcc.getId());
        boolean assinado = todos.stream()
                .flatMap(t -> t.getAssinaturas().stream())
                .anyMatch(a -> a.getStatus() == StatusAssinatura.ASSINADA);
        if (assinado) {
            throw new RegraNegocioException("Este TCC tem termo com assinatura e não pode ser excluído.");
        }
        // do mais novo para o mais antigo: um termo reaberto aponta para o anterior
        todos.stream()
                .sorted(Comparator.comparing(TermoOficial::getId).reversed())
                .forEach(t -> {
                    termos.delete(t);
                    termos.flush();
                });
    }

    /** Só quem está na vez recusa. Reaproveita a trava para não competir com uma assinatura. */
    @Transactional
    public TermoResponse recusar(Usuario logado, Long termoId, String motivo, String ip) {
        TermoOficial termo = trava.travar(termoId, logado);
        termo.recusar(logado.getId(), motivo, ip);
        termos.flush();
        avisos.aoRecusar(termo, logado.getId());
        return TermoResponse.de(termo);
    }

    /** O orientador ou um aluno do TCC pede outro termo no lugar do recusado, sem nenhuma assinatura. */
    @Transactional
    public TermoResponse reabrir(Usuario logado, Long termoId) {
        TermoOficial recusado = trava.travar(termoId, logado);
        Tcc tcc = recusado.getTcc();
        if (termos.existsByTermoAnteriorId(termoId)) {
            throw new RegraNegocioException("Este termo já foi reaberto.");
        }
        DocumentoPublicado publicacao = recusado.getPublicacao();
        if (publicacao != null && publicacao.isRetirado()) {
            throw new RegraNegocioException("Este documento foi retirado pelo administrador.");
        }
        // uma troca de alunos depois da recusa já gera outro termo
        List<TermoOficial> emAndamento = publicacao == null
                ? termos.findByTccIdAndTipoTermoAndStatusIn(tcc.getId(), recusado.getTipoTermo(), VIGENTES)
                : termos.findByTccIdAndPublicacaoIdAndStatusIn(tcc.getId(), publicacao.getId(), VIGENTES);
        if (!emAndamento.isEmpty()) {
            throw new RegraNegocioException("Já existe um termo em andamento para este TCC.");
        }
        List<Aluno> alunos = alunosEmOrdem(tcc);
        ModalidadeTcc modalidade = modalidadeDe(alunos);
        TermoOficial novo = recusado.reabrir(
                usuarios.getReferenceById(logado.getId()),
                modalidade,
                publicacao == null ? modeloAtivo(recusado.getTipoTermo(), modalidade) : null);
        publicar(novo, alunos);
        return TermoResponse.de(novo);
    }

    /** O termo, para o administrador e para quem é do TCC. */
    @Transactional(readOnly = true)
    public TermoOficial buscarParaLeitura(Usuario logado, Long termoId) {
        TermoOficial termo =
                termos.findById(termoId).orElseThrow(() -> new RecursoNaoEncontradoException("Termo não encontrado."));
        if (logado.getPerfil() != TipoPerfil.ADMINISTRADOR) {
            acesso.exigirMembro(termo.getTcc(), logado.getId());
        }
        return termo;
    }

    /** Versão atual do arquivo, para o administrador e para quem é do TCC. */
    @Transactional(readOnly = true)
    public LinkTemporario linkDoArquivo(Usuario logado, Long termoId) {
        TermoOficial termo = buscarParaLeitura(logado, termoId);
        if (termo.getArquivoAssinado() != null) {
            return arquivos.linkTemporarioDoTcc(
                    termo.getArquivoAssinado(), termo.getTcc().getId());
        }
        if (termo.getArquivoEnviado() == null) {
            throw new RecursoNaoEncontradoException("Este termo ainda não tem arquivo.");
        }
        return arquivos.linkTemporario(termo.getArquivoEnviado());
    }

    private boolean gerar(Tcc tcc, Long autorId) {
        List<Aluno> alunos = alunosEmOrdem(tcc);
        if (alunos.isEmpty()) {
            return false;
        }
        ModalidadeTcc modalidade = modalidadeDe(alunos);
        publicar(
                new TermoOficial(
                        tcc, usuarios.getReferenceById(autorId), TIPO, modalidade, modeloAtivo(TIPO, modalidade)),
                alunos);
        return true;
    }

    /** Grava, libera se já for possível e avisa quem precisa agir. */
    private void publicar(TermoOficial termo, List<Aluno> alunos) {
        termos.save(termo);
        if (termo.getTcc().temOrientador() || !termo.precisaDeOrientador()) {
            liberar(termo, alunos);
        }
    }

    private static ModalidadeTcc modalidadeDe(List<Aluno> alunos) {
        return alunos.size() > 1 ? ModalidadeTcc.DUPLA : ModalidadeTcc.INDIVIDUAL;
    }

    private ModeloTermo modeloAtivo(TipoTermo tipo, ModalidadeTcc modalidade) {
        return modelos.findFirstByTipoTermoAndModalidadeAndAtivoTrueOrderByIdDesc(tipo, modalidade)
                .orElse(null);
    }

    private List<TermoOficial> vigentes(Tcc tcc) {
        return termos.findByTccIdAndTipoTermoAndStatusIn(tcc.getId(), TIPO, VIGENTES);
    }

    /** Ordem de assinatura: o líder primeiro, depois por data de entrada. */
    private List<Aluno> alunosEmOrdem(Tcc tcc) {
        return tccAlunoRepository.findByTccIdAndDataSaidaIsNull(tcc.getId()).stream()
                .sorted(Comparator.comparing(
                                (TccAluno v) -> !tcc.ehLider(v.getAluno().getId()))
                        .thenComparing(TccAluno::getDataEntrada)
                        .thenComparing(TccAluno::getId))
                .map(TccAluno::getAluno)
                .toList();
    }
}
