package tccapi.timeline;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

/** Histórico de uma mudança no TCC. Nunca é editado nem removido. */
@Entity
@Table(name = "registro_alteracao")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Alteracao extends Timeline {

    public static final int TAMANHO_DESCRICAO = 500;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EntidadeAlterada entidade;

    @Column(name = "entidade_id", nullable = false)
    private Long entidadeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AcaoAlteracao acao;

    @Column(nullable = false, length = TAMANHO_DESCRICAO)
    private String descricao;

    public Alteracao(
            Tcc tcc, Usuario autor, EntidadeAlterada entidade, Long entidadeId, AcaoAlteracao acao, String descricao) {
        super(tcc, autor, TipoEvento.ALTERACAO);
        this.entidade = entidade;
        this.entidadeId = entidadeId;
        this.acao = acao;
        this.descricao = descricao.length() <= TAMANHO_DESCRICAO
                ? descricao
                : descricao.substring(0, TAMANHO_DESCRICAO - 1) + "…";
    }

    @Override
    public void remover() {
        throw new RegraNegocioException("O histórico de alterações não pode ser removido.");
    }
}
