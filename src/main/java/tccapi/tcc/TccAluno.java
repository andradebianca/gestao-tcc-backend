package tccapi.tcc;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import tccapi.aluno.Aluno;
import tccapi.shared.exception.RegraNegocioException;

@Entity
@Getter
@Table(name = "TccAluno")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TccAluno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Tcc tcc;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Aluno aluno;

    @Column(nullable = false)
    private LocalDateTime dataEntrada;

    /** null = o aluno ainda faz parte do TCC. */
    private LocalDateTime dataSaida;

    @Column(nullable = false)
    private boolean administrador; // Controla se este membro tem privilégios administrativos na dupla

    // Permissões liberadas pelo líder; quem entra começa com todas. O líder não depende delas.
    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean podeEditarTcc = true;

    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean podeGerenciarOrientador = true;

    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean podeGerenciarReunioes = true;

    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean podeEnviarEntregas = true;

    // Construtor atualizado para receber se é admin ou não
    public TccAluno(Tcc tcc, Aluno aluno, boolean administrador) {
        this.tcc = tcc;
        this.aluno = aluno;
        this.dataEntrada = LocalDateTime.now();
        this.administrador = administrador;
    }

    public void promoverParaAdmin() {
        this.administrador = true;
    }

    public Set<PermissaoTcc> getPermissoes() {
        Set<PermissaoTcc> permissoes = EnumSet.noneOf(PermissaoTcc.class);
        if (podeEditarTcc) {
            permissoes.add(PermissaoTcc.EDITAR_TCC);
        }
        if (podeGerenciarOrientador) {
            permissoes.add(PermissaoTcc.GERENCIAR_ORIENTADOR);
        }
        if (podeGerenciarReunioes) {
            permissoes.add(PermissaoTcc.GERENCIAR_REUNIOES);
        }
        if (podeEnviarEntregas) {
            permissoes.add(PermissaoTcc.ENVIAR_ENTREGAS);
        }
        return permissoes;
    }

    /** Substitui o conjunto inteiro: o que não vier é retirado. */
    void definirPermissoes(Set<PermissaoTcc> permissoes) {
        this.podeEditarTcc = permissoes.contains(PermissaoTcc.EDITAR_TCC);
        this.podeGerenciarOrientador = permissoes.contains(PermissaoTcc.GERENCIAR_ORIENTADOR);
        this.podeGerenciarReunioes = permissoes.contains(PermissaoTcc.GERENCIAR_REUNIOES);
        this.podeEnviarEntregas = permissoes.contains(PermissaoTcc.ENVIAR_ENTREGAS);
    }

    public void sair() {
        if (dataSaida != null) {
            throw new RegraNegocioException("O aluno já saiu deste TCC.");
        }
        this.dataSaida = LocalDateTime.now();
    }

    public boolean estaAtivo() {
        return dataSaida == null;
    }
}
