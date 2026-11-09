package tccapi.tcc;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** O que o líder pode liberar ao outro integrante. O líder tem todas, sempre. */
@Getter
@RequiredArgsConstructor
public enum PermissaoTcc {
    EDITAR_TCC("editar o TCC"),
    GERENCIAR_ORIENTADOR("convidar orientador e cancelar o convite"),
    GERENCIAR_REUNIOES("marcar, editar, cancelar e excluir reuniões"),
    ENVIAR_ENTREGAS("enviar entregas de atividades");

    private final String descricao;
}
