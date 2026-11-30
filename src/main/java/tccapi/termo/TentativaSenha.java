package tccapi.termo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Senhas erradas na hora de assinar. Fica no banco para o bloqueio sobreviver a um reinício. */
@Entity
@Table(name = "tentativa_senha")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TentativaSenha {

    public static final int MAXIMO_FALHAS = 5;
    public static final Duration BLOQUEIO = Duration.ofMinutes(15);

    @Id
    private Long usuarioId;

    @Column(nullable = false)
    private int falhas;

    private LocalDateTime bloqueadoAte;

    public TentativaSenha(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public boolean estaBloqueado(LocalDateTime agora) {
        return bloqueadoAte != null && agora.isBefore(bloqueadoAte);
    }

    /** Na quinta falha seguida bloqueia e zera a contagem para depois do bloqueio. */
    public void registrarFalha(LocalDateTime agora) {
        falhas++;
        if (falhas >= MAXIMO_FALHAS) {
            bloqueadoAte = agora.plus(BLOQUEIO);
            falhas = 0;
        }
    }

    public void limpar() {
        falhas = 0;
        bloqueadoAte = null;
    }
}
