package tccapi.tcc;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import tccapi.aluno.Aluno;
import tccapi.orientador.Orientador;
import tccapi.shared.exception.AcessoNegadoException;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;

@Entity
@Getter @Setter
@Table(name = "Tcc")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tcc {

    /** Título provisório do TCC que nasce sem tema. */
    public static final String TITULO_SEM_IDEIA = "Tema a definir";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titulo;

    @Column (columnDefinition = "TEXT")
    private String descricao;
    private String areaPesquisa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EtapaTcc etapa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusTcc status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ModalidadeTcc modalidade;

    private boolean aceitaIngresso;

    /** Ainda não há tema definido; deixa de valer quando o título é preenchido. */
    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean semIdeia;

    private LocalDateTime dataInicio;
    private LocalDateTime dataFim;

    /** Quem criou o TCC. Nunca muda, mesmo que essa pessoa saia. */
    @ManyToOne(optional = false)
    @Setter(AccessLevel.NONE)
    private Aluno criador;

    /** O líder. Pode estar nulo em TCCs antigos: use {@link #lider()}. */
    @ManyToOne
    private Aluno AlunoResponsavel;

    @OneToMany(mappedBy = "tcc", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<TccAluno> participantes = new ArrayList<>(); 
    @ManyToOne
    private Orientador orientador;

    @ManyToOne
    private Tcc tccAnterior;

    public Tcc(
            String titulo,
            String descricao,
            String areaPesquisa,
            EtapaTcc etapa,
            ModalidadeTcc modalidade,
            boolean aceitaIngresso,
            Aluno criador,
            Tcc tccAnterior) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.areaPesquisa = areaPesquisa;
        this.etapa = etapa;
        this.modalidade = modalidade;
        this.aceitaIngresso = modalidade == ModalidadeTcc.DUPLA && aceitaIngresso;
        this.criador = criador;
        this.AlunoResponsavel = criador;
        this.tccAnterior = tccAnterior;
        this.status = StatusTcc.EM_ANDAMENTO;
        this.dataInicio = LocalDateTime.now();

        TccAluno vinculoCriador = new TccAluno(this, criador, true); // true = o criador é admin
        this.participantes.add(vinculoCriador);
    }

    public static Tcc semIdeia(Aluno criador, ModalidadeTcc modalidade) {
        Tcc tcc = new Tcc(TITULO_SEM_IDEIA, null, null, EtapaTcc.Tcc1, modalidade, false, criador, null);
        tcc.semIdeia = true;
        return tcc;
    }

    public void atualizarInfoTcc(String titulo, String descricao, String areaPesquisa) {
        if (!TITULO_SEM_IDEIA.equals(titulo)) {
            this.semIdeia = false;
        }
        this.titulo = titulo;
        this.descricao = descricao;
        this.areaPesquisa = areaPesquisa;
    }

    public boolean temOrientador() {
        return orientador != null;
    }

    public void definirOrientador(Orientador orientador) {
        if (this.temOrientador()) {
            throw new RegraNegocioException("Este TCC já possui orientador.");
        }
        this.orientador = orientador;
    }

    /**
     * O responsável atual, desde que ainda participe; senão, o integrante ativo mais antigo. Null só se não houver
     * integrante ativo.
     */
    public Aluno lider() {
        if (AlunoResponsavel != null && ehIntegrante(AlunoResponsavel.getId())) {
            return AlunoResponsavel;
        }
        return participantesAtivos().stream()
                .min(Comparator.comparing(TccAluno::getDataEntrada))
                .map(TccAluno::getAluno)
                .orElse(null);
    }

    public boolean ehLider(Long usuarioId) {
        Aluno lider = lider();
        return lider != null && lider.getId().equals(usuarioId);
    }

    /**
     * O que o integrante pode fazer agora: o líder, tudo; o outro, o que foi liberado e só com o TCC em andamento.
     */
    public Set<PermissaoTcc> permissoesDe(Long alunoId) {
        if (ehLider(alunoId)) {
            return EnumSet.allOf(PermissaoTcc.class);
        }
        if (status != StatusTcc.EM_ANDAMENTO) {
            return EnumSet.noneOf(PermissaoTcc.class);
        }
        return vinculoAtivo(alunoId).map(TccAluno::getPermissoes).orElseGet(() -> EnumSet.noneOf(PermissaoTcc.class));
    }

    public void exigirIntegrante(Long usuarioId) {
        if (!ehIntegrante(usuarioId)) {
            throw new AcessoNegadoException("Somente os integrantes do TCC podem fazer isso.");
        }
    }

    public void exigirLider(Long usuarioId) {
        exigirIntegrante(usuarioId);
        if (!ehLider(usuarioId)) {
            throw new AcessoNegadoException("Somente o líder do TCC pode fazer isso.");
        }
    }

    public void exigirPermissao(Long usuarioId, PermissaoTcc permissao) {
        exigirIntegrante(usuarioId);
        if (permissoesDe(usuarioId).contains(permissao)) {
            return;
        }
        if (status != StatusTcc.EM_ANDAMENTO) {
            throw new AcessoNegadoException("Em um TCC que não está em andamento, só o líder pode fazer isso.");
        }
        throw new AcessoNegadoException(
                "Falta a permissão " + permissao + " (" + permissao.getDescricao() + "). Peça ao líder do TCC.");
    }

    /** @return true se o conjunto mudou. */
    public boolean definirPermissoes(Long alunoId, Set<PermissaoTcc> permissoes) {
        exigirEmAndamento();
        TccAluno vinculo = vinculoAtivo(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Este aluno não participa do TCC."));
        if (ehLider(alunoId)) {
            throw new RegraNegocioException("O líder sempre tem todas as permissões.");
        }
        if (vinculo.getPermissoes().equals(permissoes)) {
            return false;
        }
        vinculo.definirPermissoes(permissoes);
        return true;
    }

    private Optional<TccAluno> vinculoAtivo(Long alunoId) {
        return participantesAtivos().stream()
                .filter(p -> p.getAluno().getId().equals(alunoId))
                .findFirst();
    }

    public void abrirVaga() {
        exigirEmAndamento();
        if (modalidade != ModalidadeTcc.DUPLA) {
            throw new RegraNegocioException("Apenas TCC em dupla pode ter vaga aberta.");
        }
        if (participantesAtivos().size() >= 2) {
            throw new RegraNegocioException("O TCC já possui dupla completa.");
        }
        this.aceitaIngresso = true;
    }

    public void fecharVaga() {
        this.aceitaIngresso = false;
    }

    public boolean ehIntegrante(Long usuarioId) {
        return participantesAtivos().stream().anyMatch(p -> p.getAluno().getId().equals(usuarioId));
    }

    public TccAluno adicionarIntegrante(Aluno aluno) {
        TccAluno vinculo = new TccAluno(this, aluno, false);
        participantes.add(vinculo);
        return vinculo;
    }

    /**
     * Encerra o vínculo do aluno e fecha a vaga. Quem fica sozinho é o líder; o criador não muda.
     *
     * @return o novo líder, ou null se a liderança não mudou.
     */
    public Aluno retirarIntegrante(Long alunoId) {
        TccAluno vinculo = vinculoAtivo(alunoId)
                .orElseThrow(() -> new RegraNegocioException("O aluno não participa deste TCC."));
        TccAluno restante = participantesAtivos().stream()
                .filter(p -> !p.getAluno().getId().equals(alunoId))
                .findFirst()
                .orElseThrow(() -> new RegraNegocioException(
                        "Você é o único integrante deste TCC. Para sair, exclua o TCC."));

        boolean saiuOLider = ehLider(alunoId);
        vinculo.sair();
        this.AlunoResponsavel = restante.getAluno();
        restante.definirPermissoes(EnumSet.allOf(PermissaoTcc.class));
        fecharVaga();
        return saiuOLider ? restante.getAluno() : null;
    }

    /** Não mexe no termo: o modelo dele segue o número de alunos, e esta troca não muda quem são. */
    public void alterarModalidade(ModalidadeTcc nova) {
        if (nova == modalidade) {
            return;
        }
        exigirEmAndamento();
        if (nova == ModalidadeTcc.INDIVIDUAL) {
            if (participantesAtivos().size() > 1) {
                throw new RegraNegocioException("Um TCC com dois integrantes não pode virar individual.");
            }
            fecharVaga();
        }
        this.modalidade = nova;
    }

    public void exigirEmAndamento() {
        if (status != StatusTcc.EM_ANDAMENTO) {
            throw new RegraNegocioException("Só é possível fazer isso em um TCC em andamento.");
        }
    }

    public List<TccAluno> participantesAtivos() {
        return participantes.stream().filter(TccAluno::estaAtivo).toList();
    }

    public boolean temVagaParaDupla() {
        return status == StatusTcc.EM_ANDAMENTO
                && modalidade == ModalidadeTcc.DUPLA
                && participantesAtivos().size() < 2;
    }
}
