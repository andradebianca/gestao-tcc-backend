package tccapi.solicitacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

@Entity
@Table(
        name = "solicitacao",
        indexes = {
            @Index(name = "idx_solicitacao_destinatario_status", columnList = "destinatario_id, status"),
            @Index(name = "idx_solicitacao_solicitante", columnList = "solicitante_id"),
            @Index(name = "idx_solicitacao_tcc_tipo_status", columnList = "tcc_id, tipo, status")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Solicitacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Nulo enquanto quem pediu não tem TCC; o aceite cria o TCC e preenche. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tcc_id")
    private Tcc tcc;

    /** Quem criou a solicitação. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitante_id", nullable = false)
    private Usuario solicitante;

    /** Quem precisa responder (aceitar/recusar). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinatario_id", nullable = false)
    private Usuario destinatario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoSolicitacao tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusSolicitacao status;

    @Column(length = 500)
    private String mensagem;

    @Column(nullable = false)
    private LocalDateTime dataCriacao;

    private LocalDateTime dataResposta;

    @Column(length = 500)
    private String motivoRejeicao;

    public Solicitacao(Tcc tcc, Usuario solicitante, Usuario destinatario, TipoSolicitacao tipo, String mensagem) {
        this.tcc = tcc;
        this.solicitante = solicitante;
        this.destinatario = destinatario;
        this.tipo = tipo;
        this.mensagem = mensagem;
        this.status = StatusSolicitacao.PENDENTE;
        this.dataCriacao = LocalDateTime.now();
    }

    public void aceitar() {
        exigirPendente();
        this.status = StatusSolicitacao.ACEITA;
        this.dataResposta = LocalDateTime.now();
    }

    public void vincular(Tcc novo) {
        this.tcc = novo;
    }

    public void recusar(String motivo) {
        exigirPendente();
        this.status = StatusSolicitacao.RECUSADA;
        this.motivoRejeicao = motivo;
        this.dataResposta = LocalDateTime.now();
    }

    public void cancelar() {
        exigirPendente();
        this.status = StatusSolicitacao.CANCELADA;
        this.dataResposta = LocalDateTime.now();
    }

    public boolean estaPendente() {
        return status == StatusSolicitacao.PENDENTE;
    }

    private void exigirPendente() {
        if (!estaPendente()) {
            throw new RegraNegocioException("Esta solicitação já foi respondida ou cancelada.");
        }
    }
}
