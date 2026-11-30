package tccapi.termo;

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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Documento pedido por um modelo. Não há lista fixa: quem define é o administrador. */
@Entity
@Table(name = "modelo_documento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModeloDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modelo_id", nullable = false)
    private ModeloTermo modelo;

    @Column(nullable = false)
    private String nome;

    @Column(length = 500)
    private String instrucoes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PapelSignatario responsavel;

    @Column(nullable = false)
    private boolean obrigatorio;

    /** Arquivo disponibilizado pelo administrador para preencher (opcional). */
    @Column(length = 36)
    private String arquivoId;

    ModeloDocumento(
            ModeloTermo modelo,
            String nome,
            String instrucoes,
            PapelSignatario responsavel,
            boolean obrigatorio,
            String arquivoId) {
        this.modelo = modelo;
        this.nome = nome;
        this.instrucoes = instrucoes;
        this.responsavel = responsavel;
        this.obrigatorio = obrigatorio;
        this.arquivoId = arquivoId;
    }
}
