
var cliente       = null;  
var cancionActual = null;  
var suscripciones = {};    


// ================================================
//  CONEXION
// ================================================

function conectar() {
  var nickname = document.getElementById('nicknameInput').value.trim();

  if (nickname === '' || nickname === null) {
    alert('Ingresa un nickname antes de conectar.');
    return;
  }

  // Crear conexion SockJS y envolverla con STOMP
  var socket = new SockJS('http://localhost:5000/ws');
  cliente = Stomp.over(socket);
  cliente.debug = null; // silenciar logs de STOMP en consola

  // Intentar conectar; pasar nickname en los headers
  cliente.connect({ nickname: nickname }, alConectarse, alFallarConexion);
}

function alConectarse(frame) {
  console.log('Conectado:', frame);
  actualizarInterfazConectado(true);
}

function alFallarConexion(error) {
  console.error('Error de conexion:', error);
  alert('No se pudo conectar al servidor.');
  actualizarInterfazConectado(false);
}

function desconectar() {
  
  if (cancionActual !== null) {
    detenerReproduccion();
  }

  if (cliente !== null) {
    cliente.disconnect(function () {
      console.log('Desconectado.');
      actualizarInterfazConectado(false);
      cancionActual = null;
    });
    cliente = null;
  }
}


// ================================================
//  SUSCRIPCIONES A LOS 3 CANALES
// ================================================

function suscribirseACancion(idCancion) {
  // Cancelar suscripciones anteriores si las hay
  Object.values(suscripciones).forEach(function (sub) {
    sub.unsubscribe();
  });
  suscripciones = {};

  // -- Canal 1: Reacciones --
  suscripciones.reacciones = cliente.subscribe(
    '/cancion/' + idCancion + '/reacciones',
    function (mensaje) {
      var datos = JSON.parse(mensaje.body);
      // Mostrar en el feed de reacciones
      agregarAlFeed(
        'feedReacciones',
        datos.nombreUsuario + ' reacciono: ' + datos.tipoReaccion,
        'reaccion'
      );
      // Mostrar burbuja visual (sube y desaparece)
      lanzarBurbuja('zonaReacciones', datos.tipoReaccion, 'burbuja-reaccion');
    }
  );

  // -- Canal 2: Usuarios que comienzan a reproducir --
  suscripciones.reproduciendo = cliente.subscribe(
    '/cancion/' + idCancion + '/reproduciendo',
    function (mensaje) {
      var datos = JSON.parse(mensaje.body);
      // Mostrar en el feed de actividad
      agregarAlFeed(
        'feedActividad',
        datos.nombreUsuario + ' comenzo a reproducir',
        'union'
      );
      // Actualizar lista de oyentes
      actualizarOyentes(datos.oyentesActuales);
      // Burbuja de nickname subiendo en S
      lanzarBurbuja('zonaNicknames', datos.nombreUsuario, 'burbuja-union');
    }
  );

  // -- Canal 3: Usuarios que detienen la reproduccion --
  suscripciones.pausas = cliente.subscribe(
    '/cancion/' + idCancion + '/pausas',
    function (mensaje) {
      var datos = JSON.parse(mensaje.body);
      // Mostrar en el feed de actividad
      agregarAlFeed(
        'feedActividad',
        datos.nombreUsuario + ' dejo de reproducir',
        'salida'
      );
      // Actualizar lista de oyentes
      actualizarOyentes(datos.oyentesActuales);
      // Burbuja de nickname bajando
      lanzarBurbuja('zonaNicknames', datos.nombreUsuario, 'burbuja-salida');
    }
  );
}


// ================================================
//  REPRODUCCION
// ================================================

function comenzarReproduccion() {
  var nickname  = document.getElementById('nicknameInput').value.trim();
  var idCancion = document.getElementById('songSelect').value;

  if (cliente === null || !cliente.connected) {
    alert('No estas conectado.');
    return;
  }

  cancionActual = idCancion;

  // Paso 1: suscribirse a los 3 canales de esta cancion
  suscribirseACancion(idCancion);

  // Paso 2: avisar al servidor que este usuario comenzo a reproducir (Canal 2)
  cliente.send('/app/reproducir', {}, JSON.stringify({
    nombreUsuario: nickname,
    idCancion:     idCancion
  }));

  // Actualizar la interfaz
  actualizarInterfazReproduciendo(true);

  console.log(nickname + ' comenzo a reproducir ' + idCancion);
}

function detenerReproduccion() {
  var nickname  = document.getElementById('nicknameInput').value.trim();
  var idCancion = cancionActual;

  if (cliente === null || !cliente.connected || idCancion === null) return;

  // Avisar al servidor que este usuario se detuvo (Canal 3)
  cliente.send('/app/detener', {}, JSON.stringify({
    nombreUsuario: nickname,
    idCancion:     idCancion
  }));

  // Cancelar suscripciones
  Object.values(suscripciones).forEach(function (sub) {
    sub.unsubscribe();
  });
  suscripciones = {};
  cancionActual = null;

  // Actualizar la interfaz
  actualizarInterfazReproduciendo(false);

  console.log(nickname + ' detuvo la reproduccion');
}


// ================================================
//  REACCIONES
// ================================================

function enviarReaccion(boton, tipoReaccion) {
  if (cliente === null || !cliente.connected || cancionActual === null) return;

  var nickname = document.getElementById('nicknameInput').value.trim();

  // Efecto visual en el boton
  boton.classList.add('activo');
  setTimeout(function () {
    boton.classList.remove('activo');
  }, 300);

  // Enviar al servidor (Canal 1)
  cliente.send('/app/reaccion', {}, JSON.stringify({
    nombreUsuario: nickname,
    idCancion:     cancionActual,
    tipoReaccion:  tipoReaccion
  }));
}


// ================================================
//  ANIMACIONES - BURBUJAS
// ================================================

/*
  Crea una burbuja con el texto dado dentro del contenedor indicado.
  La clase CSS define la animacion (sube recto, sube en S, o baja).
*/
function lanzarBurbuja(idContenedor, texto, claseBurbuja) {
  var contenedor = document.getElementById(idContenedor);

  var burbuja = document.createElement('div');
  burbuja.className = claseBurbuja;
  burbuja.textContent = texto;

  // Posicion horizontal aleatoria para que no se apilen
  burbuja.style.left = (10 + Math.random() * 60) + '%';

  contenedor.appendChild(burbuja);

  // Eliminar el elemento del DOM cuando termina la animacion
  setTimeout(function () {
    burbuja.remove();
  }, 2600);
}


// ================================================
//  ACTUALIZACION DE LA INTERFAZ
// ================================================

function actualizarInterfazConectado(estaConectado) {
  // Controles de conexion
  document.getElementById('btnConectar').disabled    = estaConectado;
  document.getElementById('nicknameInput').disabled  = estaConectado;
  document.getElementById('btnDesconectar').disabled = !estaConectado;

  // Controles del reproductor
  document.getElementById('songSelect').disabled = !estaConectado;
  document.getElementById('btnPlay').disabled    = !estaConectado;
  document.getElementById('btnStop').disabled    = true; // se activa al reproducir

  // Botones de reaccion
  document.querySelectorAll('.btn-reaccion').forEach(function (btn) {
    btn.disabled = !estaConectado;
  });

  // Texto de estado
  var estadoEl = document.getElementById('estadoConexion');
  if (estaConectado) {
    estadoEl.textContent = 'Conectado';
    estadoEl.classList.add('conectado');
  } else {
    estadoEl.textContent = 'Desconectado';
    estadoEl.classList.remove('conectado');
    // Si nos desconectamos, tambien detener indicador
    actualizarInterfazReproduciendo(false);
  }
}

function actualizarInterfazReproduciendo(estaReproduciendo) {
  document.getElementById('btnPlay').disabled    = estaReproduciendo;
  document.getElementById('btnStop').disabled    = !estaReproduciendo;
  document.getElementById('songSelect').disabled = estaReproduciendo;

  // Texto del indicador
  var textoEstado = document.getElementById('textoEstado');
  var discoBarra  = document.getElementById('discoBarra');

  if (estaReproduciendo) {
    textoEstado.textContent = 'Reproduciendo...';
    discoBarra.classList.remove('pausado');
  } else {
    textoEstado.textContent = 'En pausa';
    discoBarra.classList.add('pausado');
  }
}

function actualizarOyentes(listaOyentes) {
  var contenedor = document.getElementById('listaOyentes');
  
  // Limpiar y reconstruir la lista completa
  contenedor.innerHTML = '';

  if (listaOyentes.length === 0) {
    contenedor.innerHTML = '<span class="vacio">Sin oyentes aun</span>';
    return;
  }

  listaOyentes.forEach(function (nick) {
    var tag = document.createElement('span');
    tag.className   = 'tag-oyente';
    tag.textContent = nick;
    contenedor.appendChild(tag);
  });
}



function agregarAlFeed(idFeed, texto, tipo) {
  var feed = document.getElementById(idFeed);

  var entrada = document.createElement('div');
  entrada.className = 'entrada-feed' + (tipo ? ' ' + tipo : '');
  entrada.textContent = texto;

  feed.appendChild(entrada);

  // Hacer scroll al ultimo elemento
  feed.scrollTop = feed.scrollHeight;
}