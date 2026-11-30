package tccapi.termo;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.timeline.Timeline;
import tccapi.timeline.TipoEvento;
import tccapi.usuario.Usuario;

/**
 * Termo de um TCC. Fluxo: AGUARDANDO_ORIENTADOR → PENDENTE_ASSINATURA → ASSINADO. Assinam primeiro os alunos e
 * depois o orientador; só fica ASSINADO com todas as assinaturas e todos os documentos obrigatórios.
 *
 * <p>Nunca é apagado nem reaproveitado: recusa e troca de alunos encerram este registro e geram outro.
 *
 * <p>O autor e a data de abertura vêm de {@link Timeline} (autor e dataEvento).
 */
@Entity
@Table(name = "termo_oficial")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermoOficial extends Timeline {

    public static final int TAMANHO_MOTIVO = 500;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_termo", nullable = false, length = 20)
    private TipoTermo tipoTermo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private StatusTermo status;

    /** Qual modelo o termo pede, mesmo que ainda não exista um ativo. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModalidadeTcc modalidade;

    /** null = não havia modelo ativo quando o termo foi gerado; enquanto isso ninguém assina. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modelo_id")
    private ModeloTermo modelo;

    /** null = termo de compromisso; senão, o documento publicado pelo administrador que o gerou. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publicacao_id")
    private DocumentoPublicado publicacao;

    /** Arquivo original (o do modelo ou o da publicação). */
    @Column(length = 36)
    private String arquivoEnviado;

    /** Última versão carimbada; todos assinam o mesmo arquivo, em sequência. */
    @Column(length = 36)
    private String arquivoAssinado;

    /** SHA-256 da versão atual do arquivo. */
    @Column(length = 64)
    private String sha256Atual;

    /** Termo recusado que este reabriu. Único: um recusado é reaberto uma vez só. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "termo_anterior_id", unique = true)
    private TermoOficial termoAnterior;

    /** Motivo da recusa ou do cancelamento. */
    @Column(length = TAMANHO_MOTIVO)
    private String motivoEncerramento;

    /** Quando foi assinado por completo, recusado ou cancelado. */
    private LocalDateTime dataEncerramento;

    @OneToMany(mappedBy = "termo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<TermoAssinatura> assinaturas = new ArrayList<>();

    @OneToMany(mappedBy = "termo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<TermoDocumento> documentos = new ArrayList<>();

    /**
     * @param modelo pode ser null quando não há modelo ativo.
     */
    public TermoOficial(Tcc tcc, Usuario autor, TipoTermo tipoTermo, ModalidadeTcc modalidade, ModeloTermo modelo) {
        super(tcc, autor, TipoEvento.TERMO);
        this.tipoTermo = tipoTermo;
        this.modalidade = modalidade;
        this.status = StatusTermo.AGUARDANDO_ORIENTADOR;
        if (modelo != null) {
            definirModelo(modelo);
        }
    }

    /** Termo de um documento publicado. Quem o recebe é o tipo ACOMPANHAMENTO. */
    public TermoOficial(Tcc tcc, Usuario autor, DocumentoPublicado publicacao, ModalidadeTcc modalidade) {
        this(tcc, autor, TipoTermo.ACOMPANHAMENTO, modalidade, (ModeloTermo) null);
        this.publicacao = publicacao;
        this.arquivoEnviado = publicacao.arquivoPara(modalidade);
        this.sha256Atual = publicacao.sha256Para(modalidade);
        if (publicacao.getFinalidade() == FinalidadeDocumento.ENVIO) {
            documentos.add(new TermoDocumento(this, publicacao, arquivoEnviado));
        }
    }

    public boolean temArquivo() {
        return arquivoEnviado != null;
    }

    public boolean pedeAssinatura() {
        return publicacao == null || publicacao.getFinalidade() == FinalidadeDocumento.ASSINATURA;
    }

    /** Um documento para o aluno enviar não precisa esperar o orientador. */
    public boolean precisaDeOrientador() {
        return pedeAssinatura() || publicacao.getResponsavel() == PapelSignatario.ORIENTADOR;
    }

    /** Passou da validade sem ser concluído. É só alerta: ainda pode ser assinado ou enviado. */
    public boolean vencido() {
        return publicacao != null
                && (status == StatusTermo.AGUARDANDO_ORIENTADOR || status == StatusTermo.PENDENTE_ASSINATURA)
                && publicacao.venceu();
    }

    /** Abre um documento só de envio: não há fila de assinatura. */
    public void liberarParaEnvio() {
        if (status != StatusTermo.AGUARDANDO_ORIENTADOR || pedeAssinatura()) {
            throw new RegraNegocioException("Este termo não pode ser liberado para envio.");
        }
        this.status = StatusTermo.PENDENTE_ASSINATURA;
    }

    /** Liga o termo ao modelo (na criação ou quando o administrador ativa um que faltava). */
    public void definirModelo(ModeloTermo novo) {
        exigirEmAberto();
        if (modelo != null || publicacao != null) {
            throw new RegraNegocioException("Este termo já tem um modelo.");
        }
        if (novo.getTipoTermo() != tipoTermo || novo.getModalidade() != modalidade) {
            throw new RegraNegocioException("O modelo não corresponde ao tipo e à modalidade do termo.");
        }
        this.modelo = novo;
        this.arquivoEnviado = novo.getArquivoId();
        this.sha256Atual = novo.getSha256();
        novo.getDocumentos().forEach(d -> documentos.add(new TermoDocumento(this, d)));
    }

    /** O TCC ganhou orientador: cria a fila de assinaturas, com os alunos na ordem recebida. */
    public void liberarParaAssinatura(List<? extends Usuario> alunos, Usuario orientador) {
        if (status != StatusTermo.AGUARDANDO_ORIENTADOR || !pedeAssinatura()) {
            throw new RegraNegocioException("Este termo não está aguardando orientador.");
        }
        if (alunos.isEmpty()) {
            throw new RegraNegocioException("O termo precisa de pelo menos um aluno.");
        }
        int ordem = 1;
        for (Usuario aluno : alunos) {
            assinaturas.add(new TermoAssinatura(this, aluno, PapelSignatario.ALUNO, ordem++));
        }
        assinaturas.add(new TermoAssinatura(this, orientador, PapelSignatario.ORIENTADOR, ordem));
        this.status = StatusTermo.PENDENTE_ASSINATURA;
    }

    public Optional<TermoAssinatura> proximaAssinatura() {
        if (status != StatusTermo.PENDENTE_ASSINATURA) {
            return Optional.empty();
        }
        return assinaturas.stream().filter(TermoAssinatura::estaPendente).findFirst();
    }

    /** A assinatura da vez, desde que seja a deste usuário e o termo tenha arquivo. */
    public TermoAssinatura exigirVez(Long usuarioId) {
        if (status != StatusTermo.PENDENTE_ASSINATURA) {
            throw new RegraNegocioException("Este termo não está aguardando assinatura.");
        }
        if (!pedeAssinatura()) {
            throw new RegraNegocioException("Este documento não pede assinatura, só envio.");
        }
        if (!temArquivo()) {
            throw new RegraNegocioException("Ainda não há modelo disponível para este termo.");
        }
        TermoAssinatura vez = proximaAssinatura()
                .orElseThrow(() -> new RegraNegocioException("Todas as assinaturas já foram feitas."));
        if (!vez.ehDe(usuarioId)) {
            throw new AccessDeniedException("Ainda não é a sua vez de assinar este termo.");
        }
        return vez;
    }

    public void assinar(Long usuarioId, String novoArquivoId, String novoSha256, String ip, String codigo) {
        exigirVez(usuarioId).assinar(ip, sha256Atual, novoSha256, novoArquivoId, codigo);
        this.arquivoAssinado = novoArquivoId;
        this.sha256Atual = novoSha256;
        concluirSeCompleto();
    }

    public void recusar(Long usuarioId, String motivo, String ip) {
        TermoAssinatura vez = exigirVez(usuarioId);
        String texto = exigirMotivo(motivo);
        vez.recusar(texto, ip);
        encerrar(StatusTermo.RECUSADO, texto);
    }

    /** Usado quando um aluno entra ou sai: o registro fica no histórico, inclusive se já estava assinado. */
    public void cancelar(String motivo) {
        if (status == StatusTermo.CANCELADO || status == StatusTermo.RECUSADO) {
            throw new RegraNegocioException("Este termo já foi encerrado.");
        }
        encerrar(StatusTermo.CANCELADO, exigirMotivo(motivo));
    }

    /** Novo termo no lugar de um recusado, sem nenhuma assinatura. */
    public TermoOficial reabrir(Usuario autor, ModalidadeTcc modalidadeAtual, ModeloTermo modeloAtivo) {
        if (status != StatusTermo.RECUSADO) {
            throw new RegraNegocioException("Só um termo recusado pode ser reaberto.");
        }
        TermoOficial novo = publicacao == null
                ? new TermoOficial(getTcc(), autor, tipoTermo, modalidadeAtual, modeloAtivo)
                : new TermoOficial(getTcc(), autor, publicacao, modalidadeAtual);
        novo.termoAnterior = this;
        return novo;
    }

    /**
     * O documento, desde que o termo ainda receba envios e o papel seja o responsável. Quem chama já conferiu que
     * o usuário é do TCC.
     */
    public TermoDocumento exigirEnvio(Long documentoId, PapelSignatario papel) {
        if (status != StatusTermo.PENDENTE_ASSINATURA) {
            throw new RegraNegocioException("Este termo não está recebendo documentos.");
        }
        TermoDocumento documento = documentos.stream()
                .filter(d -> d.getId().equals(documentoId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Documento não encontrado neste termo."));
        if (documento.getResponsavel() != papel) {
            throw new AccessDeniedException("O envio deste documento não é de sua responsabilidade.");
        }
        return documento;
    }

    /** Envia ou substitui. */
    public void enviarDocumento(Long documentoId, Usuario quem, PapelSignatario papel, String arquivoId) {
        exigirEnvio(documentoId, papel).enviar(arquivoId, quem);
        concluirSeCompleto();
    }

    private void concluirSeCompleto() {
        boolean assinado = assinaturas.stream().allMatch(a -> a.getStatus() == StatusAssinatura.ASSINADA);
        boolean documentado = documentos.stream().noneMatch(TermoDocumento::estaFaltando);
        if (assinado && documentado) {
            this.status = StatusTermo.ASSINADO;
            this.dataEncerramento = LocalDateTime.now();
        }
    }

    private void encerrar(StatusTermo novoStatus, String motivo) {
        this.status = novoStatus;
        this.motivoEncerramento = motivo;
        this.dataEncerramento = LocalDateTime.now();
    }

    private void exigirEmAberto() {
        if (status != StatusTermo.AGUARDANDO_ORIENTADOR && status != StatusTermo.PENDENTE_ASSINATURA) {
            throw new RegraNegocioException("Este termo já foi encerrado.");
        }
    }

    private static String exigirMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new RegraNegocioException("O motivo é obrigatório.");
        }
        String texto = motivo.strip();
        if (texto.length() > TAMANHO_MOTIVO) {
            throw new RegraNegocioException("O motivo deve ter no máximo " + TAMANHO_MOTIVO + " caracteres.");
        }
        return texto;
    }
}
