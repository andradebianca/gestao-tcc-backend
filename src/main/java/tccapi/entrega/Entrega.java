package tccapi.entrega;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Id;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tarefa.Tarefa;
import tccapi.usuario.Usuario;

@Entity
@Table(name = "entrega")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Entrega {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tarefa_id")
    private Tarefa tarefa;

    @Column(nullable = false)
    private LocalDateTime dataEnvio;

    @Column(length = 500)
    private String observacao;

    @ElementCollection
    @CollectionTable(name = "entrega_arquivo", joinColumns = @JoinColumn(name = "entrega_id"))
    @Column(name = "arquivo_id")
    private List<String> arquivoIds = new ArrayList<>();

    @Column(length = 2000)
    private String feedbackOrientador;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "avaliado_por_id")
    private Usuario avaliadoPor;

    private LocalDateTime avaliadaEm;

    public Entrega(Tarefa tarefa, String observacao, List<String> arquivoIds) {
        List<String> arquivos = arquivoIds == null ? List.of() : arquivoIds;
        if (tarefa.isExigirArquivo() && arquivos.isEmpty()) {
            throw new RegraNegocioException("Esta tarefa exige o envio de pelo menos um arquivo.");
        }
        this.tarefa = tarefa;
        this.observacao = observacao;
        this.arquivoIds = new ArrayList<>(arquivos);
        this.dataEnvio = LocalDateTime.now();
    }

    public void aprovar(Usuario orientador, String feedback) {
        avaliar(orientador, feedback);
    }

    public void devolver(Usuario orientador, String feedback) {
    if (feedback == null || feedback.isBlank()) {
        throw new RegraNegocioException("Informe o feedback ao devolver a entrega.");
    }
    avaliar(orientador, feedback);
    this.devolvida = true;
    }

    public boolean foiAvaliada() {
        return avaliadaEm != null;
    }

    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean devolvida;

    private void avaliar(Usuario orientador, String feedback) {
        if (foiAvaliada()) {
            throw new RegraNegocioException("Esta entrega já foi avaliada.");
        }
        this.avaliadoPor = orientador;
        this.feedbackOrientador = feedback;
        this.avaliadaEm = LocalDateTime.now();
    }
}