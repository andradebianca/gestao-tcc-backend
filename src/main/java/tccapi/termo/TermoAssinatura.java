package tccapi.termo;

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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.usuario.Usuario;

/** A vez de um signatário e as evidências do que ele fez. */
@Entity
@Table(
        name = "termo_assinatura",
        uniqueConstraints = {
            @UniqueConstraint(
                    name = "uk_termo_assinatura_ordem",
                    columnNames = {"termo_id", "ordem"}),
            @UniqueConstraint(
                    name = "uk_termo_assinatura_signatario",
                    columnNames = {"termo_id", "signatario_id"})
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermoAssinatura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "termo_id", nullable = false)
    private TermoOficial termo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "signatario_id", nullable = false)
    private Usuario signatario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PapelSignatario papel;

    @Column(nullable = false)
    private int ordem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusAssinatura status;

    private LocalDateTime dataResposta;

    @Column(length = 45)
    private String ip;

    @Column(length = 64)
    private String sha256Antes;

    @Column(length = 64)
    private String sha256Depois;

    /** Versão do arquivo gerada por esta assinatura. */
    @Column(length = 36)
    private String arquivoId;

    /** Código carimbado no PDF para conferência. */
    @Column(length = 40, unique = true)
    private String codigo;

    @Column(length = TermoOficial.TAMANHO_MOTIVO)
    private String motivoRecusa;

    TermoAssinatura(TermoOficial termo, Usuario signatario, PapelSignatario papel, int ordem) {
        this.termo = termo;
        this.signatario = signatario;
        this.papel = papel;
        this.ordem = ordem;
        this.status = StatusAssinatura.PENDENTE;
    }

    public boolean estaPendente() {
        return status == StatusAssinatura.PENDENTE;
    }

    public boolean ehDe(Long usuarioId) {
        return signatario.getId().equals(usuarioId);
    }

    void assinar(String ip, String sha256Antes, String sha256Depois, String arquivoId, String codigo) {
        this.status = StatusAssinatura.ASSINADA;
        this.dataResposta = LocalDateTime.now();
        this.ip = ip;
        this.sha256Antes = sha256Antes;
        this.sha256Depois = sha256Depois;
        this.arquivoId = arquivoId;
        this.codigo = codigo;
    }

    void recusar(String motivo, String ip) {
        this.status = StatusAssinatura.RECUSADA;
        this.dataResposta = LocalDateTime.now();
        this.motivoRecusa = motivo;
        this.ip = ip;
    }
}
