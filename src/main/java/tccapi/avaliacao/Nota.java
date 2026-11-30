package tccapi.avaliacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

/** Nota de um TCC numa avaliação. Vale para todos os alunos do TCC. Uma por TCC e avaliação. */
@Entity
@Table(
        name = "nota_avaliacao",
        uniqueConstraints = @UniqueConstraint(columnNames = {"avaliacao_id", "tcc_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Nota {

    public static final int TAMANHO_COMENTARIO = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "avaliacao_id", nullable = false)
    private Avaliacao avaliacao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tcc_id", nullable = false)
    private Tcc tcc;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal valor;

    @Column(length = TAMANHO_COMENTARIO)
    private String comentario;

    /** Quem lançou ou corrigiu por último. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lancada_por_id", nullable = false)
    private Usuario lancadaPor;

    @Column(nullable = false)
    private LocalDateTime lancadaEm;

    /** null = nunca foi corrigida. */
    private LocalDateTime atualizadaEm;

    public Nota(Avaliacao avaliacao, Tcc tcc, BigDecimal valor, String comentario, Usuario orientador) {
        this.avaliacao = avaliacao;
        this.tcc = tcc;
        definir(valor, comentario, orientador);
        this.lancadaEm = LocalDateTime.now();
    }

    public void corrigir(BigDecimal valor, String comentario, Usuario orientador) {
        definir(valor, comentario, orientador);
        this.atualizadaEm = LocalDateTime.now();
    }

    private void definir(BigDecimal valor, String comentario, Usuario orientador) {
        if (valor == null) {
            throw new RegraNegocioException("Informe a nota.");
        }
        if (valor.signum() < 0 || valor.compareTo(avaliacao.getNotaMaxima()) > 0) {
            throw new RegraNegocioException(
                    "A nota deve estar entre 0 e " + avaliacao.getNotaMaxima().stripTrailingZeros().toPlainString() + ".");
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new RegraNegocioException("A nota pode ter no máximo duas casas decimais.");
        }
        String texto = comentario == null || comentario.isBlank() ? null : comentario.strip();
        if (texto != null && texto.length() > TAMANHO_COMENTARIO) {
            throw new RegraNegocioException(
                    "O comentário deve ter no máximo " + TAMANHO_COMENTARIO + " caracteres.");
        }
        this.valor = valor;
        this.comentario = texto;
        this.lancadaPor = orientador;
    }
}
