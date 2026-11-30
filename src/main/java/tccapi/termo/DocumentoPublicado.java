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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.usuario.Usuario;

/**
 * Documento que o administrador publica para todos os TCCs. Cada TCC ganha um {@link TermoOficial} dele.
 *
 * <p>A data de validade é um prazo de aviso: depois dela ainda se assina e envia, mas o termo aparece como
 * vencido.
 */
@Entity
@Table(name = "documento_publicado")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DocumentoPublicado {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(length = 500)
    private String instrucoes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FinalidadeDocumento finalidade;

    /** Quem envia; só existe em {@link FinalidadeDocumento#ENVIO}. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PapelSignatario responsavel;

    @Column(nullable = false)
    private LocalDate dataValidade;

    @Column(nullable = false, length = 36)
    private String arquivoId;

    @Column(nullable = false, length = 64)
    private String sha256;

    /** Arquivo para TCC com dois alunos; sem ele, a dupla usa o mesmo. */
    @Column(length = 36)
    private String arquivoDuplaId;

    @Column(length = 64)
    private String sha256Dupla;

    /** Retirado não gera mais termos; o que já foi assinado ou enviado continua no histórico. */
    @Column(nullable = false)
    private boolean retirado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por_id", nullable = false)
    private Usuario criadoPor;

    @Column(nullable = false)
    private LocalDateTime criadoEm;

    public DocumentoPublicado(
            String nome,
            String instrucoes,
            FinalidadeDocumento finalidade,
            PapelSignatario responsavel,
            LocalDate dataValidade,
            String arquivoId,
            String sha256,
            Usuario criadoPor) {
        if (finalidade == FinalidadeDocumento.ENVIO && responsavel == null) {
            throw new RegraNegocioException("Informe quem envia o documento: ALUNO ou ORIENTADOR.");
        }
        this.nome = nome;
        this.instrucoes = instrucoes;
        this.finalidade = finalidade;
        this.responsavel = finalidade == FinalidadeDocumento.ENVIO ? responsavel : null;
        this.dataValidade = dataValidade;
        this.arquivoId = arquivoId;
        this.sha256 = sha256;
        this.criadoPor = criadoPor;
        this.criadoEm = LocalDateTime.now();
    }

    public static LocalDate hoje() {
        return LocalDate.now(FUSO);
    }

    public void definirArquivoDupla(String arquivoId, String sha256) {
        this.arquivoDuplaId = arquivoId;
        this.sha256Dupla = sha256;
    }

    public String arquivoPara(ModalidadeTcc modalidade) {
        return usaArquivoDupla(modalidade) ? arquivoDuplaId : arquivoId;
    }

    public String sha256Para(ModalidadeTcc modalidade) {
        return usaArquivoDupla(modalidade) ? sha256Dupla : sha256;
    }

    /** O dia da validade ainda conta. */
    public boolean venceu() {
        return dataValidade.isBefore(hoje());
    }

    public void alterarValidade(LocalDate novaData) {
        if (retirado) {
            throw new RegraNegocioException("Este documento foi retirado.");
        }
        this.dataValidade = novaData;
    }

    public void retirar() {
        if (retirado) {
            throw new RegraNegocioException("Este documento já foi retirado.");
        }
        this.retirado = true;
    }

    private boolean usaArquivoDupla(ModalidadeTcc modalidade) {
        return modalidade == ModalidadeTcc.DUPLA && arquivoDuplaId != null;
    }
}
