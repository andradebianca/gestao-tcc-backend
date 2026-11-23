package tccapi.tarefa;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.Tcc;
import tccapi.timeline.Timeline;
import tccapi.timeline.TipoEvento;
import tccapi.usuario.Usuario;

@Entity
@Table(name = "tarefa")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tarefa extends Timeline {

    @Column(nullable = false)
    private String titulo;

    @Column(length = 2000)
    private String descricao;

    @Column(nullable = false)
    private LocalDateTime prazoInicial;

    @Column(nullable = false)
    private LocalDateTime prazoEntrega;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusTarefa status;

    /**
     * @param prazoInicial se vier null, a tarefa começa agora.
     */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean exigirArquivo;

    @ElementCollection
    @CollectionTable(name = "tarefa_arquivo", joinColumns = @JoinColumn(name = "tarefa_id"))
    @Column(name = "arquivo_id")
    private List<String> arquivoIds = new ArrayList<>();

    public Tarefa(
            Tcc tcc,
            Usuario autor,
            String titulo,
            String descricao,
            LocalDateTime prazoInicial,
            LocalDateTime prazoEntrega,
            boolean exigirArquivo,
            List<String> arquivoIds) {
        super(tcc, autor, TipoEvento.TAREFA);
        this.status = StatusTarefa.PENDENTE;
        this.exigirArquivo = exigirArquivo;
        if (arquivoIds != null) {
            this.arquivoIds = new ArrayList<>(arquivoIds);
        }
        atualizar(titulo, descricao, prazoInicial != null ? prazoInicial : LocalDateTime.now(), prazoEntrega);
    }

    /** Edita os dados da tarefa. Só faz sentido enquanto ela ainda não foi entregue. */
    public void editar(
            String titulo,
            String descricao,
            LocalDateTime prazoInicial,
            LocalDateTime prazoEntrega,
            List<String> arquivoIds) {
        exigirStatus(StatusTarefa.PENDENTE, "Só é possível editar tarefas pendentes.");
        atualizar(titulo, descricao, prazoInicial != null ? prazoInicial : this.prazoInicial, prazoEntrega);
        // null mantém os arquivos atuais; lista vazia limpa.
        if (arquivoIds != null) {
            this.arquivoIds.clear();
            this.arquivoIds.addAll(arquivoIds);
        }
    }

    /** Aluno marca a tarefa como entregue. */
    public void entregar() {
        exigirStatus(StatusTarefa.PENDENTE, "Só é possível entregar uma tarefa pendente.");
        this.status = StatusTarefa.ENTREGUE;
    }

    /** Orientador aprova a entrega. */
    public void concluir() {
        exigirStatus(StatusTarefa.ENTREGUE, "Só é possível concluir uma tarefa que já foi entregue.");
        this.status = StatusTarefa.CONCLUIDA;
    }

    /** Orientador devolve a entrega para o aluno ajustar. */
    public void devolver() {
        exigirStatus(StatusTarefa.ENTREGUE, "Só é possível devolver uma tarefa que foi entregue.");
        this.status = StatusTarefa.PENDENTE;
    }

    /** Pendente e com o prazo de entrega já vencido. */
    public boolean estaAtrasada() {
        return status == StatusTarefa.PENDENTE && LocalDateTime.now().isAfter(prazoEntrega);
    }

    // ---------- Helpers ----------

    private void atualizar(String titulo, String descricao, LocalDateTime prazoInicial, LocalDateTime prazoEntrega) {
        if (titulo == null || titulo.isBlank()) {
            throw new RegraNegocioException("O título da tarefa é obrigatório.");
        }
        if (prazoEntrega == null) {
            throw new RegraNegocioException("O prazo de entrega é obrigatório.");
        }
        if (!prazoEntrega.isAfter(prazoInicial)) {
            throw new RegraNegocioException("O prazo de entrega deve ser posterior ao prazo inicial.");
        }
        this.titulo = titulo.strip();
        this.descricao = descricao;
        this.prazoInicial = prazoInicial;
        this.prazoEntrega = prazoEntrega;
    }

    private void exigirStatus(StatusTarefa esperado, String mensagem) {
        if (isRemovido()) {
            throw new RegraNegocioException("Esta tarefa foi removida.");
        }
        if (status != esperado) {
            throw new RegraNegocioException(mensagem + " Status atual: " + status + ".");
        }
    }
}
