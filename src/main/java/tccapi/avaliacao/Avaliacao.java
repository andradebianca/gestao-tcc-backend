package tccapi.avaliacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.EtapaTcc;
import tccapi.usuario.Usuario;

/**
 * Nota que o administrador exige numa etapa do TCC (por exemplo, "Nota final do TCC1" ou "Meta 1"), com o prazo
 * para o orientador lançá-la. Cada TCC da etapa recebe uma {@link Nota} desta avaliação.
 *
 * <p>Até a data limite (inclusive) o orientador lança e corrige; depois ela fica travada. Para reabrir, o
 * administrador muda o prazo.
 */
@Entity
@Table(name = "avaliacao")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Avaliacao {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    public static final BigDecimal NOTA_MAXIMA_PADRAO = BigDecimal.TEN;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(length = 500)
    private String instrucoes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EtapaTcc etapa;

    @Column(nullable = false)
    private LocalDate dataLimite;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal notaMaxima;

    /** Retirada some para alunos e orientadores; as notas lançadas ficam no banco. */
    @Column(nullable = false)
    private boolean retirada;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por_id", nullable = false)
    private Usuario criadoPor;

    @Column(nullable = false)
    private LocalDateTime criadoEm;

    public Avaliacao(
            String nome,
            String instrucoes,
            EtapaTcc etapa,
            LocalDate dataLimite,
            BigDecimal notaMaxima,
            Usuario criadoPor) {
        if (nome == null || nome.isBlank()) {
            throw new RegraNegocioException("Informe o nome da avaliação.");
        }
        if (etapa == null) {
            throw new RegraNegocioException("Informe a etapa da avaliação (Tcc1 ou Tcc2).");
        }
        BigDecimal maxima = notaMaxima == null ? NOTA_MAXIMA_PADRAO : notaMaxima;
        if (maxima.signum() <= 0) {
            throw new RegraNegocioException("A nota máxima deve ser maior que zero.");
        }
        if (maxima.stripTrailingZeros().scale() > 2) {
            throw new RegraNegocioException("A nota máxima pode ter no máximo duas casas decimais.");
        }
        exigirDataFutura(dataLimite);
        this.nome = nome.strip();
        this.instrucoes = instrucoes == null || instrucoes.isBlank() ? null : instrucoes.strip();
        this.etapa = etapa;
        this.dataLimite = dataLimite;
        this.notaMaxima = maxima;
        this.criadoPor = criadoPor;
        this.criadoEm = LocalDateTime.now();
    }

    public static LocalDate hoje() {
        return LocalDate.now(FUSO);
    }

    /** O dia da data limite ainda conta. */
    public boolean prazoEncerrado() {
        return dataLimite.isBefore(hoje());
    }

    /** Lançar ou corrigir nota só com a avaliação valendo e dentro do prazo. */
    public void exigirAbertaParaLancamento() {
        if (retirada) {
            throw new RegraNegocioException("Esta avaliação foi retirada pelo administrador.");
        }
        if (prazoEncerrado()) {
            throw new RegraNegocioException(
                    "O prazo para lançar esta nota terminou em " + dataLimite + ". Peça ao administrador para reabrir.");
        }
    }

    public void alterarPrazo(LocalDate novaData) {
        if (retirada) {
            throw new RegraNegocioException("Esta avaliação foi retirada.");
        }
        exigirDataFutura(novaData);
        this.dataLimite = novaData;
    }

    public void retirar() {
        if (retirada) {
            throw new RegraNegocioException("Esta avaliação já foi retirada.");
        }
        this.retirada = true;
    }

    private static void exigirDataFutura(LocalDate data) {
        if (data == null || data.isBefore(hoje())) {
            throw new RegraNegocioException("A data limite não pode ser anterior a hoje.");
        }
    }
}
