package co.edu.unicauca.servidorcanciones.capaListeners;

import co.edu.unicauca.servidorcanciones.capaAccesoADatos.RepositorioCancion;
import co.edu.unicauca.servidorcanciones.capaFachadaServices.DTO.NotificacionDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.List;

@Component
public class PresenciaUsuarioListener {

    @Autowired
    private RepositorioCancion repositorioCancion;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @EventListener
    public void handleSessionConnected(SessionConnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        String nickname = accessor.getFirstNativeHeader("nickname");

        if (nickname != null && sessionId != null) {
            repositorioCancion.registrarSesion(sessionId, nickname);
            System.out.println("[CONEXIÓN]  " + nickname + " con sesión " + sessionId);
        }
    }

    /**
     * Si el cliente se desconecta abruptamente sin haber enviado /app/detener,
     * el servidor limpia su estado y notifica a los oyentes restantes
     * a través del Canal 3 (/cancion/{songId}/pausas).
     */
    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();

        String nickname = repositorioCancion.getNickname(sessionId);
        String songId = repositorioCancion.getCancionActual(sessionId);

        // Limpiar estado
        List<String> oyentesRestantes = repositorioCancion.detenerReproduccion(sessionId);
        repositorioCancion.eliminarSesion(sessionId);

        if (nickname != null) {
            System.out.println("[DESCONEXIÓN] " + nickname + " con sesión " + sessionId);

            // Notificar al canal 3 si aún hay oyentes
            if (songId != null && !oyentesRestantes.isEmpty()) {
                NotificacionDTO notificacion = new NotificacionDTO(nickname, "SE_VA", oyentesRestantes);
                messagingTemplate.convertAndSend("/cancion/" + songId + "/pausas", notificacion);
            }
        }
    }
}