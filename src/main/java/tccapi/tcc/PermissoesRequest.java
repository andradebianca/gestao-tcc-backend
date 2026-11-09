package tccapi.tcc;

import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** O conjunto completo do integrante; lista vazia retira todas. */
public record PermissoesRequest(@NotNull Set<@NotNull PermissaoTcc> permissoes) {}
