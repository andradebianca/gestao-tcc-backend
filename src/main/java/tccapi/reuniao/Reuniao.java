package tccapi.reuniao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.Tcc;
import tccapi.timeline.Timeline;
import tccapi.timeline.TipoEvento;
import tccapi.usuario.Usuario;

@Entity
@Table(name = "reuniao")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reuniao extends Timeline {

    public static final int TAMANHO_PAUTA = 2000;
    public static final int TAMANHO_MOTIVO = 500;

    @Column(nullable = false)
    private String titulo;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    @Column(nullable = false, length = 500)
    private String localOuLink;

    /** Pauta / descrição da reunião. */
    @Column(length = TAMANHO_PAUTA)
    private String pauta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusReuniao status;

    @Column(length = TAMANHO_MOTIVO)
    private String motivoCancelamento;

    @Column(length = TAMANHO_MOTIVO)
    private String motivoRecusa;

    /**
     * @param confirmada true quando quem cria é o orientador (não precisa de confirmação).
     */
    public Reuniao(
            Tcc tcc,
            Usuario autor,
            String titulo,
            String pauta,
            LocalDateTime dataHora,
            String localOuLink,
            boolean confirmada) {
        super(tcc, autor, TipoEvento.REUNIAO);
        atualizar(titulo, pauta, dataHora, localOuLink);
        this.status = confirmada ? StatusReuniao.CONFIRMADA : StatusReuniao.AGENDADA;
    }

    /**
     * Edita os dados da reunião. Se quem edita não é o orientador, a reunião volta a aguardar confirmação.
     */
    public void editar(
            String titulo, String pauta, LocalDateTime dataHora, String localOuLink, boolean confirmada) {
        exigirAtiva("Só é possível editar reuniões agendadas ou confirmadas.");
        atualizar(titulo, pauta, dataHora, localOuLink);
        this.status = confirmada ? StatusReuniao.CONFIRMADA : StatusReuniao.AGENDADA;
    }

    public void confirmar() {
        exigirStatus(StatusReuniao.AGENDADA, "Só é possível confirmar uma reunião agendada.");
        this.status = StatusReuniao.CONFIRMADA;
    }

    public void recusar(String motivo) {
        exigirStatus(StatusReuniao.AGENDADA, "Só é possível recusar uma reunião agendada.");
        this.motivoRecusa = exigirTexto(motivo, "O motivo da recusa é obrigatório.");
        this.status = StatusReuniao.RECUSADA;
    }

    public void cancelar(String motivo) {
        exigirAtiva("Só é possível cancelar reuniões agendadas ou confirmadas.");
        this.motivoCancelamento = exigirTexto(motivo, "O motivo do cancelamento é obrigatório.");
        this.status = StatusReuniao.CANCELADA;
    }

    /** Chamado quando o registro (ata) da reunião é criado. */
    public void marcarRealizada() {
        exigirStatus(StatusReuniao.CONFIRMADA, "Só é possível registrar uma reunião confirmada.");
        if (dataHora.isAfter(LocalDateTime.now())) {
            throw new RegraNegocioException("Só é possível registrar uma reunião depois do seu horário.");
        }
        this.status = StatusReuniao.REALIZADA;
    }

    // ---------- Helpers ----------

    private void atualizar(String titulo, String pauta, LocalDateTime dataHora, String localOuLink) {
        this.titulo = exigirTexto(titulo, "O título da reunião é obrigatório.");
        this.localOuLink = exigirTexto(localOuLink, "O local ou link da reunião é obrigatório.");
        if (dataHora == null) {
            throw new RegraNegocioException("A data e hora da reunião são obrigatórias.");
        }
        if (dataHora.isBefore(LocalDateTime.now())) {
            throw new RegraNegocioException("A reunião não pode ser marcada no passado.");
        }
        this.dataHora = dataHora;
        this.pauta = pauta;
    }

    private void exigirAtiva(String mensagem) {
        exigirNaoRemovida();
        if (status != StatusReuniao.AGENDADA && status != StatusReuniao.CONFIRMADA) {
            throw new RegraNegocioException(mensagem + " Status atual: " + status + ".");
        }
    }

    private void exigirStatus(StatusReuniao esperado, String mensagem) {
        exigirNaoRemovida();
        if (status != esperado) {
            throw new RegraNegocioException(mensagem + " Status atual: " + status + ".");
        }
    }

    private void exigirNaoRemovida() {
        if (isRemovido()) {
            throw new RegraNegocioException("Esta reunião foi removida.");
        }
    }

    private static String exigirTexto(String texto, String mensagem) {
        if (texto == null || texto.isBlank()) {
            throw new RegraNegocioException(mensagem);
        }
        return texto.strip();
    }
}
