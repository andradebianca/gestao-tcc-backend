package tccapi.termo;

/** O que se faz com um documento publicado pelo administrador. */
public enum FinalidadeDocumento {
    /** Alunos e depois o orientador assinam o mesmo PDF, como no termo de compromisso. */
    ASSINATURA,
    /** Baixa, preenche e envia (uma ata, por exemplo). */
    ENVIO;
}
