/**
 * Avisos de alertas CRÍTICAS nuevas: una tarjeta emergente dentro de la aplicación (en cualquier pantalla) y,
 * si la persona lo permitió, una notificación del navegador (aparece aunque esté en otra pestaña).
 * Se alimenta del tiempo real: cuando el backend avisa de una alerta nueva se consultan las pendientes.
 */
function AvisosAlertas({ irA }) {
  const [avisos, setAvisos] = React.useState([]);
  const [permiso, setPermiso] = React.useState(
    typeof Notification === "undefined" ? "no-soportado" : Notification.permission
  );
  const ultimoId = React.useRef(null); // mayor id de alerta ya conocido; null = aun no se cargo la primera vez

  const revisar = React.useCallback(async () => {
    try {
      const pendientes = await Api.listarAlertas(true);
      const maxId = pendientes.reduce((m, a) => Math.max(m, a.id), 0);
      if (ultimoId.current === null) {
        ultimoId.current = maxId; // lo que ya existia al abrir no se avisa
        return;
      }
      const nuevas = pendientes.filter((a) => a.id > ultimoId.current && a.nivelRiesgo === "CRITICO");
      ultimoId.current = Math.max(ultimoId.current, maxId);
      if (nuevas.length === 0) return;

      setAvisos((prev) => [...nuevas.map((a) => ({ ...a, clave: a.id })), ...prev].slice(0, 3));
      nuevas.forEach((a) => {
        setTimeout(() => setAvisos((prev) => prev.filter((x) => x.clave !== a.id)), 15000);
      });
      if (typeof Notification !== "undefined" && Notification.permission === "granted") {
        nuevas.slice(0, 3).forEach((a) => {
          try {
            new Notification("Alerta crítica — " + (a.equipoNombre || "equipo"), {
              body: `${a.sensorNombre || "Sensor"}: ${a.valorLectura ?? "—"} ${a.unidadMedida || ""}`.trim(),
              tag: "minatech-alerta-" + a.id,
            });
          } catch (e) {
            // algunos navegadores solo permiten Notification desde un service worker: se ignora
          }
        });
      }
    } catch (e) {
      // sin red o sin sesion: se reintenta con el siguiente aviso
    }
  }, []);

  React.useEffect(() => {
    revisar();
  }, [revisar]);
  useTiempoReal(["alerta"], revisar, 30000);

  async function activarNavegador() {
    try {
      setPermiso(await Notification.requestPermission());
    } catch (e) {
      setPermiso("denied");
    }
  }

  return (
    <>
      {permiso === "default" && (
        <button className="boton-mini aviso-activar" type="button" onClick={activarNavegador}>
          Activar avisos del navegador
        </button>
      )}
      <div className="avisos-alerta" role="status" aria-live="assertive">
        {avisos.map((a) => (
          <div key={a.clave} className="aviso-alerta">
            <div className="aviso-alerta-titulo">Alerta crítica · {a.equipoNombre || "equipo"}</div>
            <div>
              {a.sensorNombre || "Sensor"}: <strong>{a.valorLectura ?? "—"} {a.unidadMedida || ""}</strong>
            </div>
            <div className="aviso-alerta-acciones">
              <button
                className="boton-mini"
                onClick={() => {
                  setAvisos((prev) => prev.filter((x) => x.clave !== a.clave));
                  irA("alertas");
                }}
              >
                Ver alertas
              </button>
              <button className="boton-mini" onClick={() => setAvisos((prev) => prev.filter((x) => x.clave !== a.clave))}>
                Cerrar
              </button>
            </div>
          </div>
        ))}
      </div>
    </>
  );
}

window.AvisosAlertas = AvisosAlertas;
