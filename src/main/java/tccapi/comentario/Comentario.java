package tccapi.comentario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.Tcc;
import tccapi.timeline.Timeline;
import tccapi.timeline.TipoEvento;
import tccapi.usuario.Usuario;

@Entity
@Table(name = "comentario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comentario extends Timeline {

    public static final int TAMANHO_MAXIMO = 2000;

    @Column(nullable = false, length = TAMANHO_MAXIMO)
    private String texto;

    @Column(name = "arquivo")
    private String arquivo;

    @Column(name = "tarefa_id")
    private Long tarefaId;

    public Comentario(Tcc tcc, Usuario autor, String texto) {
        this(tcc, autor, texto, null, null);
    }

    public Comentario(Tcc tcc, Usuario autor, String texto, String arquivo, Long tarefaId) {
        super(tcc, autor, TipoEvento.COMENTARIO);
        this.texto = validarTexto(texto);
        this.arquivo = arquivo;
        this.tarefaId = tarefaId;
    }

    public void editar(String novoTexto) {
        if (isRemovido()) {
            throw new RegraNegocioException("Não é possível editar um comentário removido.");
        }
        this.texto = validarTexto(novoTexto);
    }

    private static String validarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new RegraNegocioException("O comentário não pode ser vazio.");
        }
        return texto.strip();
    }
}