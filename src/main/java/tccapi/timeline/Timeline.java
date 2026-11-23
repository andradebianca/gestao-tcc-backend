package tccapi.timeline;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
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

/**
 * Classe base de tudo que aparece na linha do tempo de um TCC (comentário, tarefa, reunião, arquivo, alteração).
 *
 * <p>Usa herança JOINED (igual a {@link Usuario}): a tabela registro_timeline guarda os campos comuns e cada
 * subclasse tem a sua própria tabela com os campos específicos, ligada pelo mesmo id.
 */
@Entity
@Table(name = "registro_timeline")
@Inheritance(strategy = InheritanceType.JOINED)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class Timeline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tcc_id", nullable = false)
    private Tcc tcc;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Usuario autor;

    @Column(nullable = false)
    private LocalDateTime dataEvento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoEvento tipo;

    /** Exclusão lógica: o registro some da timeline, mas continua no banco como evidência. */
    @Column(nullable = false)
    private boolean removido = false;

    protected Timeline(Tcc tcc, Usuario autor, TipoEvento tipo) {
        this.tcc = tcc;
        this.autor = autor;
        this.tipo = tipo;
        this.dataEvento = LocalDateTime.now();
    }

    public boolean ehAutor(Long usuarioId) {
        return autor.getId().equals(usuarioId);
    }

    public void remover() {
        if (removido) {
            throw new RegraNegocioException("Este registro já foi removido.");
        }
        this.removido = true;
    }
}