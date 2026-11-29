package tccapi.reuniao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.usuario.Usuario;

/** Ata de uma reunião realizada. Cada reunião tem no máximo um registro (1 : 0..1). */
@Entity
@Table(name = "registro_reuniao")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegistroReuniao {

    public static final int TAMANHO_ATA = 5000;
    public static final int TAMANHO_TEXTO = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reuniao_id", nullable = false, unique = true)
    private Reuniao reuniao;

    @Column(nullable = false, length = TAMANHO_ATA)
    private String ata;

    @Column(length = TAMANHO_TEXTO)
    private String observacoes;

    @Column(nullable = false)
    private LocalDateTime realizadaEm;

    @Column(nullable = false)
    private boolean alunoCompareceu;

    @Column(nullable = false)
    private boolean orientadorCompareceu;

    @Column(length = TAMANHO_TEXTO)
    private String justificativaAluno;

    @Column(length = TAMANHO_TEXTO)
    private String justificativaOrientador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_id", nullable = false)
    private Usuario registradoPor;

    /** @param realizadaEm se vier null, assume a data/hora marcada da reunião. */
    public RegistroReuniao(
            Reuniao reuniao,
            Usuario registradoPor,
            String ata,
            String observacoes,
            LocalDateTime realizadaEm,
            boolean alunoCompareceu,
            boolean orientadorCompareceu,
            String justificativaAluno,
            String justificativaOrientador) {
        reuniao.marcarRealizada();
        this.reuniao = reuniao;
        this.registradoPor = registradoPor;
        atualizar(
                ata,
                observacoes,
                realizadaEm != null ? realizadaEm : reuniao.getDataHora(),
                alunoCompareceu,
                orientadorCompareceu,
                justificativaAluno,
                justificativaOrientador);
    }

    public void editar(
            String ata,
            String observacoes,
            LocalDateTime realizadaEm,
            boolean alunoCompareceu,
            boolean orientadorCompareceu,
            String justificativaAluno,
            String justificativaOrientador) {
        atualizar(
                ata,
                observacoes,
                realizadaEm != null ? realizadaEm : this.realizadaEm,
                alunoCompareceu,
                orientadorCompareceu,
                justificativaAluno,
                justificativaOrientador);
    }

    private void atualizar(
            String ata,
            String observacoes,
            LocalDateTime realizadaEm,
            boolean alunoCompareceu,
            boolean orientadorCompareceu,
            String justificativaAluno,
            String justificativaOrientador) {
        if (ata == null || ata.isBlank()) {
            throw new RegraNegocioException("A ata da reunião é obrigatória.");
        }
        if (realizadaEm.isAfter(LocalDateTime.now())) {
            throw new RegraNegocioException("A data de realização não pode estar no futuro.");
        }
        this.ata = ata.strip();
        this.observacoes = observacoes;
        this.realizadaEm = realizadaEm;
        this.alunoCompareceu = alunoCompareceu;
        this.orientadorCompareceu = orientadorCompareceu;
        // Justificativa só faz sentido para quem faltou.
        this.justificativaAluno = alunoCompareceu ? null : justificativaAluno;
        this.justificativaOrientador = orientadorCompareceu ? null : justificativaOrientador;
    }
}
