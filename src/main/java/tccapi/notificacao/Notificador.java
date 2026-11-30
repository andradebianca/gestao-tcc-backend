package tccapi.notificacao;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class Notificador {

    private final Map<Long, List<SseEmitter>> conexoes = new ConcurrentHashMap<>();

    public SseEmitter registrar(Long usuarioId) {
        SseEmitter emitter = new SseEmitter(0L);

        conexoes.computeIfAbsent(usuarioId, id -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remover(usuarioId, emitter));
        emitter.onTimeout(() -> remover(usuarioId, emitter));
        emitter.onError(e -> remover(usuarioId, emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name(TipoEvento.CONECTADO.name())
                    .data(Map.of("usuarioId", usuarioId), MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            remover(usuarioId, emitter);
        }
        return emitter;
    }

    public void enviar(Long usuarioId, TipoEvento evento, Object dados) {
        List<SseEmitter> emitters = conexoes.get(usuarioId);
        if (emitters == null) {
            return; 
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name(evento.name())
                        .data(dados, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException e) {
                remover(usuarioId, emitter);
            }
        }
    }

    @Scheduled(fixedRate = 20_000)
    public void heartbeat() {
        conexoes.forEach((usuarioId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException e) {
                    remover(usuarioId, emitter);
                }
            }
        });
    }

    private void remover(Long usuarioId, SseEmitter emitter) {
        conexoes.computeIfPresent(usuarioId, (id, emitters) -> {
            emitters.remove(emitter);
            return emitters.isEmpty() ? null : emitters;
        });
    }
}