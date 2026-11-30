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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.usuario.Usuario;

/** Documento pedido por um termo: cópia do que o modelo exigia quando o termo foi gerado. */
@Entity
@Table(name = "termo_documento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermoDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "termo_id", nullable = false)
    private TermoOficial termo;

    @Column(nullable = false)
    private String nome;

    @Column(length = 500)
    private String instrucoes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PapelSignatario responsavel;

    @Column(nullable = false)
    private boolean obrigatorio;

    @Column(length = 36)
    private String arquivoModeloId;

    /** null = ainda não enviado. */
    @Column(length = 36)
    private String arquivoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enviado_por_id")
    private Usuario enviadoPor;

    private LocalDateTime dataEnvio;

    TermoDocumento(TermoOficial termo, ModeloDocumento origem) {
        this.termo = termo;
        this.nome = origem.getNome();
        this.instrucoes = origem.getInstrucoes();
        this.responsavel = origem.getResponsavel();
        this.obrigatorio = origem.isObrigatorio();
        this.arquivoModeloId = origem.getArquivoId();
    }

    TermoDocumento(TermoOficial termo, DocumentoPublicado publicacao, String arquivoParaPreencher) {
        this.termo = termo;
        this.nome = publicacao.getNome();
        this.instrucoes = publicacao.getInstrucoes();
        this.responsavel = publicacao.getResponsavel();
        this.obrigatorio = true;
        this.arquivoModeloId = arquivoParaPreencher;
    }

    public boolean estaFaltando() {
        return obrigatorio && arquivoId == null;
    }

    void enviar(String arquivoId, Usuario quem) {
        this.arquivoId = arquivoId;
        this.enviadoPor = quem;
        this.dataEnvio = LocalDateTime.now();
    }
}
