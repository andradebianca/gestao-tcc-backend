package tccapi.termo;

import java.util.List;
import java.util.Map;
import tccapi.tcc.ModalidadeTcc;

/** O que o coordenador precisa ver de uma vez. */
public record PainelTermosResponse(
        /* Quantos termos há em cada status (todos os status aparecem, mesmo com zero). */
        Map<StatusTermo, Long> porStatus,
        /* Termos em aberto parados por falta de modelo. */
        long semModelo,
        /* Documentos que passaram da validade sem ser concluídos. */
        long vencidos,
        /* Modelos de compromisso que não têm versão ativa. */
        List<ModeloFaltando> modelosFaltando,
        /* TCCs em andamento sem termo de compromisso: resolve com POST /termos/gerar-pendentes. */
        long tccsSemTermo) {

    public record ModeloFaltando(TipoTermo tipoTermo, ModalidadeTcc modalidade) {}
}
