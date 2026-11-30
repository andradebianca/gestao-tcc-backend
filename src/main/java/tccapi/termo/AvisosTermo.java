package tccapi.termo;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import tccapi.notificacao.TipoEvento;
import tccapi.tcc.TccAlunoRepository;

@Component
@RequiredArgsConstructor
public class AvisosTermo {

    private final ApplicationEventPublisher eventos;
    private final TccAlunoRepository tccAlunoRepository;

    /** Avisa quem precisa agir agora: o próximo a assinar, ou quem tem o documento para enviar. */
    void avisarVez(TermoOficial termo) {
        if (!termo.temArquivo()) {
            return;
        }
        if (termo.pedeAssinatura()) {
            termo.proximaAssinatura()
                    .ifPresent(a -> publicar(termo, a.getSignatario().getId(), TipoEvento.TERMO_PARA_ASSINAR));
        } else if (termo.getStatus() == StatusTermo.PENDENTE_ASSINATURA) {
            comPapel(termo, termo.getPublicacao().getResponsavel())
                    .forEach(id -> publicar(termo, id, TipoEvento.TERMO_PARA_ENVIAR));
        }
    }

    /** Depois de uma assinatura ou documento: ou o termo se completou, ou é a vez de outra pessoa. */
    void aoAvancar(TermoOficial termo) {
        if (termo.getStatus() == StatusTermo.ASSINADO) {
            termo.getAssinaturas()
                    .forEach(a -> publicar(termo, a.getSignatario().getId(), TipoEvento.TERMO_ASSINADO));
        } else {
            avisarVez(termo);
        }
    }

    /** Avisa os outros signatários; o motivo eles veem no termo. */
    void aoRecusar(TermoOficial termo, Long quemRecusou) {
        termo.getAssinaturas().stream()
                .filter(a -> !a.ehDe(quemRecusou))
                .forEach(a -> publicar(termo, a.getSignatario().getId(), TipoEvento.TERMO_RECUSADO));
    }

    /** Todos que ainda devem assinatura ou documento num termo que passou da validade. */
    void avisarVencido(TermoOficial termo) {
        Set<Long> devedores = new LinkedHashSet<>();
        termo.getAssinaturas().stream()
                .filter(TermoAssinatura::estaPendente)
                .forEach(a -> devedores.add(a.getSignatario().getId()));
        termo.getDocumentos().stream()
                .filter(TermoDocumento::estaFaltando)
                .forEach(d -> devedores.addAll(comPapel(termo, d.getResponsavel())));
        devedores.forEach(id -> publicar(termo, id, TipoEvento.TERMO_VENCIDO));
    }

    private List<Long> comPapel(TermoOficial termo, PapelSignatario papel) {
        if (papel == PapelSignatario.ORIENTADOR) {
            return termo.getTcc().temOrientador()
                    ? List.of(termo.getTcc().getOrientador().getId())
                    : List.of();
        }
        return tccAlunoRepository.findByTccIdAndDataSaidaIsNull(termo.getTcc().getId()).stream()
                .map(v -> v.getAluno().getId())
                .toList();
    }

    private void publicar(TermoOficial termo, Long destinatarioId, TipoEvento evento) {
        eventos.publishEvent(TermoAviso.de(termo, destinatarioId, evento));
    }
}
