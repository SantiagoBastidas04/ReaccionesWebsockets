package co.edu.unicauca.servidorcanciones.capaControladores;

import co.edu.unicauca.servidorcanciones.capaAccesoADatos.RepositorioCancion;
import co.edu.unicauca.servidorcanciones.capaFachadaServices.DTO.NotificacionDTO;
import co.edu.unicauca.servidorcanciones.capaFachadaServices.DTO.ReaccionDTO;
import co.edu.unicauca.servidorcanciones.capaFachadaServices.DTO.ReproduccionDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class CancionController {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private RepositorioCancion repositorioCancion;

    // -----------------------------------------------------------------------
    // CANAL 1 – Reacciones (/app/reaccion)
    // Reenvía la reacción a todos los que escuchan la misma canción
    // Destino: /cancion/{songId}/reacciones
    // -----------------------------------------------------------------------
    @MessageMapping("/reaccion")
    public void enviarReaccion(@Payload ReaccionDTO reaccion,
            SimpMessageHeaderAccessor headerAccessor) {
        String sessionId = headerAccessor.getSessionId();
        String songId = repositorioCancion.getCancionActual(sessionId);

        if (songId == null || !songId.equals(reaccion.getIdCancion()))
            return;

        List<String> oyentes = repositorioCancion.getOyentes(songId);
        if (!oyentes.isEmpty()) {
            messagingTemplate.convertAndSend(
                    "/cancion/" + songId + "/reacciones", reaccion);
        }
    }

    // -----------------------------------------------------------------------
    // CANAL 2 – Comenzar reproducción (/app/reproducir)
    // Notifica a los oyentes actuales que un nuevo usuario se unió
    // Destino: /cancion/{songId}/reproduciendo
    // -----------------------------------------------------------------------
    @MessageMapping("/reproducir")
    public void comenzarReproduccion(@Payload ReproduccionDTO evento,
            SimpMessageHeaderAccessor headerAccessor) {
        String sessionId = headerAccessor.getSessionId();
        String songId = evento.getIdCancion();
        String nombreUsuario = evento.getNombreUsuario();

        // Validar parámetros
        if (songId == null || songId.isEmpty() || nombreUsuario == null || nombreUsuario.isEmpty()) {
            System.err.println("[ERROR] Datos inválidos en reproducción: songId=" + songId + ", nombreUsuario=" + nombreUsuario);
            return;
        }

        // Registra al usuario y obtiene los oyentes ANTERIORES (los que ya estaban)
        List<String> oyentesAnteriores = repositorioCancion.comenzarReproduccion(
                sessionId, songId, nombreUsuario);

        // Lista actualizada (ya incluye al nuevo)
        List<String> oyentesActuales = repositorioCancion.getOyentes(songId);

        NotificacionDTO notificacion = new NotificacionDTO(nombreUsuario, "SE_UNE", oyentesActuales);

        // Solo notificamos si había alguien más reproduciendo
        if (!oyentesAnteriores.isEmpty()) {
            messagingTemplate.convertAndSend(
                    "/cancion/" + songId + "/reproduciendo", notificacion);
        }
    }

    // -----------------------------------------------------------------------
    // CANAL 3 – Detener reproducción (/app/detener)
    // Notifica a los oyentes restantes que un usuario dejó de reproducir
    // Destino: /cancion/{songId}/pausas
    // -----------------------------------------------------------------------
    @MessageMapping("/detener")
    public void detenerReproduccion(@Payload ReproduccionDTO evento,
            SimpMessageHeaderAccessor headerAccessor) {
        String sessionId = headerAccessor.getSessionId();
        String songId = evento.getIdCancion();
        String nombreUsuario = evento.getNombreUsuario();

        // Validar parámetros
        if (songId == null || songId.isEmpty() || nombreUsuario == null || nombreUsuario.isEmpty()) {
            System.err.println("[ERROR] Datos inválidos en detención: songId=" + songId + ", nombreUsuario=" + nombreUsuario);
            return;
        }

        // Actualizar repositorio primero
        List<String> oyentesRestantes = repositorioCancion.detenerReproduccion(sessionId);

        NotificacionDTO notificacion = new NotificacionDTO(nombreUsuario, "SE_VA", oyentesRestantes);

        // Notificamos a quienes siguen reproduciendo
        if (!oyentesRestantes.isEmpty()) {
            messagingTemplate.convertAndSend(
                    "/cancion/" + songId + "/pausas", notificacion);
        }
    }
}