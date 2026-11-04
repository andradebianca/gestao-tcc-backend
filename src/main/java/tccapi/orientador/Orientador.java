package tccapi.orientador;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@Entity
@Table(name = "orientadores")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Orientador extends Usuario {

    @ElementCollection
    @CollectionTable(name = "orientador_areas_atuacao", joinColumns = @JoinColumn(name = "orientador_id"))
    @Column(name = "area")
    private List<String> areasAtuacao = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ColumnDefault("'AMBOS'")
    private PerfilAceitacao perfilAceito = PerfilAceitacao.AMBOS;

    private String descricao;

    private Boolean aceitaOrientados = true;

    private String contato;

    public Orientador(
            List<String> areasAtuacao,
            PerfilAceitacao perfilAceito,
            String descricao,
            Boolean aceitaOrientados,
            String contato) {
        this.areasAtuacao = areasAtuacao;
        setPerfilAceito(perfilAceito);
        this.descricao = descricao;
        this.aceitaOrientados = aceitaOrientados;
        this.contato = contato;
    }

    /** Nulo mantém o valor atual, que começa em AMBOS. */
    public void setPerfilAceito(PerfilAceitacao perfilAceito) {
        if (perfilAceito != null) {
            this.perfilAceito = perfilAceito;
        }
    }

    @PrePersist
    private void definirPerfil() {
        setPerfil(TipoPerfil.ORIENTADOR);
    }
}
