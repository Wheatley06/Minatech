// ===========================================================================
// Tiempo real: el backend avisa por /api/tiempo-real (Server-Sent Events) cuando
// llega telemetria, se genera/atiende una alerta, se programa un plan o cambia
// el catalogo de equipos/sensores. El aviso solo trae el TIPO de cambio; cada
// pantalla vuelve a pedir sus datos por la API de siempre.
//
// Se usa fetch con lectura en streaming (y no EventSource) porque EventSource no
// permite enviar el header "Authorization: Bearer <token>", y asi el token no
// viaja en la URL.
//
// Si la conexion se cae, se reintenta sola, y mientras tanto las pantallas
// consultan cada pocos segundos (respaldo), para no quedarse congeladas.
// ===========================================================================
const TiempoReal = (() => {
  const oyentes = new Set(); // { tipos: Set<string>, cb: () => void }
  const observadoresEstado = new Set(); // (conectado: boolean) => void
  let conectado = false;
  let activo = false;
  let abortador = null;
  let temporizadorReintento = null;
  let temporizadorApagado = null;
  let esperaReintento = 2000;

  function fijarConectado(valor) {
    if (conectado !== valor) {
      conectado = valor;
      observadoresEstado.forEach((f) => f(valor));
    }
  }

  function avisar(tipo) {
    oyentes.forEach((o) => {
      if (o.tipos.has(tipo)) o.cb();
    });
  }

  function procesarBloque(bloque) {
    let nombre = "message";
    let dato = "";
    bloque.split("\n").forEach((linea) => {
      if (linea.startsWith("event:")) nombre = linea.slice(6).trim();
      else if (linea.startsWith("data:")) dato += linea.slice(5).trim();
    });
    if (nombre === "conectado") {
      esperaReintento = 2000;
      fijarConectado(true);
      // Al (re)conectar, ponerse al dia con lo que pudo pasar mientras no habia conexion.
      oyentes.forEach((o) => o.cb());
    } else if (nombre === "cambio" && dato) {
      avisar(dato);
    }
  }

  async function conectar() {
    if (!activo) return;
    const sesion = obtenerSesion();
    if (!sesion || !sesion.token) {
      programarReintento(5000);
      return;
    }
    abortador = new AbortController();
    try {
      const resp = await fetch(`${BASE_URL}/api/tiempo-real`, {
        headers: { Authorization: `Bearer ${sesion.token}`, Accept: "text/event-stream" },
        signal: abortador.signal,
      });
      if (!resp.ok || !resp.body) throw new Error("HTTP " + resp.status);
      const lector = resp.body.getReader();
      const decodificador = new TextDecoder();
      let buffer = "";
      for (;;) {
        const { value, done } = await lector.read();
        if (done) break;
        buffer += decodificador.decode(value, { stream: true }).replace(/\r\n/g, "\n");
        let corte;
        while ((corte = buffer.indexOf("\n\n")) !== -1) {
          procesarBloque(buffer.slice(0, corte));
          buffer = buffer.slice(corte + 2);
        }
      }
    } catch (e) {
      // desconexion o error de red: se reintenta abajo
    }
    fijarConectado(false);
    programarReintento(esperaReintento);
    esperaReintento = Math.min(esperaReintento * 2, 15000);
  }

  function programarReintento(ms) {
    if (!activo) return;
    clearTimeout(temporizadorReintento);
    temporizadorReintento = setTimeout(conectar, ms);
  }

  function iniciar() {
    clearTimeout(temporizadorApagado);
    if (activo) return;
    activo = true;
    esperaReintento = 2000;
    conectar();
  }

  function detener() {
    activo = false;
    clearTimeout(temporizadorReintento);
    if (abortador) abortador.abort();
    fijarConectado(false);
  }

  /** Se apaga solo cuando ya nadie lo usa (con un margen, para no reconectar al cambiar de pantalla). */
  function revisarApagado() {
    if (oyentes.size === 0 && observadoresEstado.size === 0) {
      clearTimeout(temporizadorApagado);
      temporizadorApagado = setTimeout(() => {
        if (oyentes.size === 0 && observadoresEstado.size === 0) detener();
      }, 5000);
    }
  }

  return {
    /** Llama cb() cada vez que ocurre alguno de los tipos indicados. Devuelve la funcion para darse de baja. */
    suscribir(tipos, cb) {
      const oyente = { tipos: new Set(tipos), cb };
      oyentes.add(oyente);
      iniciar();
      return () => {
        oyentes.delete(oyente);
        revisarApagado();
      };
    },
    /** Avisa cuando la conexion en vivo se abre o se cae. */
    observarEstado(f) {
      observadoresEstado.add(f);
      iniciar();
      f(conectado);
      return () => {
        observadoresEstado.delete(f);
        revisarApagado();
      };
    },
    conectado: () => conectado,
  };
})();

/**
 * Hook: vuelve a ejecutar "callback" (normalmente la funcion que carga datos de la pantalla) cuando
 * el backend avisa de un cambio de alguno de los "tipos". Ademas hace de respaldo: consulta cada
 * 2 s si no hay conexion en vivo, o cada "respaldoMs" aunque la haya (por ejemplo, para que el
 * Dashboard vuelva a evaluar que un sensor dejo de enviar datos).
 */
function useTiempoReal(tipos, callback, respaldoMs = 30000) {
  const ref = React.useRef(callback);
  ref.current = callback;
  React.useEffect(() => {
    let ultimo = Date.now();
    const llamar = () => {
      ultimo = Date.now();
      ref.current();
    };
    const baja = TiempoReal.suscribir(tipos, llamar);
    const reloj = setInterval(() => {
      if (!TiempoReal.conectado() || Date.now() - ultimo >= respaldoMs) llamar();
    }, 2000);
    return () => {
      baja();
      clearInterval(reloj);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
}
