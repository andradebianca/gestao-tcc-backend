package tccapi.termo;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.tcc.ModalidadeTcc;
import tccapi.usuario.Usuario;

/**
 * Arquivo-base de um termo, disponibilizado pelo administrador (o coordenador). Há um modelo ativo por tipo e modalidade.
 *
 * <p>O arquivo não é trocado: para mudar, cria-se outro modelo e desativa-se o anterior, para que os termos já
 * gerados continuem apontando para o que realmente foi assinado.
 */
@Entity
@Table(name = "modelo_termo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModeloTermo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_termo", nullable = false, length = 20)
    private TipoTermo tipoTermo;

    /** INDIVIDUAL ou DUPLA: escolhido pelo número de alunos ativos no TCC. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModalidadeTcc modalidade;

    @Column(nullable = false)
    private String nome;

    /** Id do arquivo na API de arquivos. */
    @Column(nullable = false, length = 36)
    private String arquivoId;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(nullable = false)
    private boolean ativo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por_id", nullable = false)
    private Usuario criadoPor;

    @Column(nullable = false)
    private LocalDateTime criadoEm;

    /** Documentos que o termo gerado a partir deste modelo vai pedir. */
    @OneToMany(mappedBy = "modelo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ModeloDocumento> documentos = new ArrayList<>();

    public ModeloTermo(
            TipoTermo tipoTermo,
            ModalidadeTcc modalidade,
            String nome,
            String arquivoId,
            String sha256,
            Usuario criadoPor) {
        this.tipoTermo = tipoTermo;
        this.modalidade = modalidade;
        this.nome = nome;
        this.arquivoId = arquivoId;
        this.sha256 = sha256;
        this.criadoPor = criadoPor;
        this.criadoEm = LocalDateTime.now();
        this.ativo = false; // só vale depois de ativado, já com os documentos pedidos
    }

    public void adicionarDocumento(
            String nome, String instrucoes, PapelSignatario responsavel, boolean obrigatorio, String arquivoId) {
        documentos.add(new ModeloDocumento(this, nome, instrucoes, responsavel, obrigatorio, arquivoId));
    }

    public void ativar() {
        this.ativo = true;
    }

    public void desativar() {
        this.ativo = false;
    }
}
