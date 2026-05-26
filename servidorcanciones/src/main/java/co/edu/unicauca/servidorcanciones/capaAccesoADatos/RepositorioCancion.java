package co.edu.unicauca.servidorcanciones.capaAccesoADatos;

import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;


@Repository
public class RepositorioCancion {


    private final ConcurrentHashMap<String, List<String>> cancionUsuarios = new ConcurrentHashMap<>();

    
    private final ConcurrentHashMap<String, String> sessionNombreUsuarios = new ConcurrentHashMap<>();

    
    private final ConcurrentHashMap<String, String> sessionCancion = new ConcurrentHashMap<>();

  

    public void registrarSesion(String sessionId, String nombreUsuario) {
        sessionNombreUsuarios.put(sessionId, nombreUsuario);
    }

    public void eliminarSesion(String sessionId) {
        sessionNombreUsuarios.remove(sessionId);
    }

    public String getNickname(String sessionId) {
        return sessionNombreUsuarios.get(sessionId);
    }

   
     
    public List<String> comenzarReproduccion(String sessionId, String idCancion, String nombreUsuario) {
        
        sessionCancion.put(sessionId, idCancion);

        List<String> oyentes = cancionUsuarios.computeIfAbsent(idCancion, k -> Collections.synchronizedList(new java.util.ArrayList<>()));

     
        List<String> oyentesActuales = List.copyOf(oyentes);
        oyentes.add(nombreUsuario);
        return oyentesActuales;
    }

   
    public List<String> detenerReproduccion(String sessionId) {
        String idCancion = sessionCancion.remove(sessionId);
        if (idCancion == null) return Collections.emptyList();


        List<String> restantes = cancionUsuarios.getOrDefault(idCancion, Collections.emptyList());
        return List.copyOf(restantes);
    }

    
    public String getCancionActual(String sessionId) {
        return sessionCancion.get(sessionId);
    }

    
    public List<String> getOyentes(String idCancion) {
        return cancionUsuarios.getOrDefault(idCancion, Collections.emptyList());
    }

    
}