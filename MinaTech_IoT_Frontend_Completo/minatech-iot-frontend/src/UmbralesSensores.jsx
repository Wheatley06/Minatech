const { useState: useStateUmb, useEffect: useEffectUmb } = React;

/**
 * Umbrales de alerta por sensor (Jefe de Operaciones y Administrador). Si un sensor tiene umbrales, cada
 * lectura nueva se clasifica con ellos: >= crítico o <= mínimo = CRÍTICO; >= advertencia = ADVERTENCIA.
 * Sin ningún umbral, el sensor sigue usando el estado que manda el simulador.
 */
function UmbralesSensores() {
  const [sensores, setSensores] = useStateUmb([]);
  const [valores, setValores] = useStateUmb({}); // id -> { adv, crit, min } como texto
  const [cargando, setCargando] = useStateUmb(true);
  const [error, setError] = useStateUmb("");
  const [aviso, setAviso] = useStateUmb("");
  const [guardandoId, setGuardandoId] = useStateUmb(null);

  function aFormulario(lista) {
    const v = {};
    lista.forEach((s) => {
      v[s.id] = {
        adv: s.umbralAdvertencia ?? "",
        crit: s.umbralCritico ?? "",
        min: s.umbralMinimo ?? "",
      };
    });
    return v;
  }

  useEffectUmb(() => {
    Api.listarSensores()
      .then((lista) => {
        setSensores(lista);
        setValores(aFormulario(lista));
      })
      .catch((e) => setError(e.message))
      .finally(() => setCargando(false));
  }, []);

  function cambiar(id, campo, texto) {
    setValores((prev) => ({ ...prev, [id]: { ...prev[id], [campo]: texto } }));
  }

  const num = (t) => (t === "" || t === null || t === undefined ? null : Number(t));

  function hayCambios(s) {
    const v = valores[s.id];
    if (!v) return false;
    return (
      num(v.adv) !== (s.umbralAdvertencia ?? null) ||
      num(v.crit) !== (s.umbralCritico ?? null) ||
      num(v.min) !== (s.umbralMinimo ?? null)
    );
  }

  async function guardar(s) {
    const v = valores[s.id];
    setGuardandoId(s.id);
    setError("");
    setAviso("");
    try {
      const actualizado = await Api.actualizarUmbrales(s.id, {
        umbralAdvertencia: num(v.adv),
        umbralCritico: num(v.crit),
        umbralMinimo: num(v.min),
      });
      setSensores((prev) => prev.map((x) => (x.id === s.id ? actualizado : x)));
      setAviso(`Umbrales de «${s.nombre}» (${s.equipoNombre || "sin equipo"}) guardados. Aplican a las lecturas nuevas.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setGuardandoId(null);
    }
  }

  const puede = tienePermiso("gestionarUmbrales");

  return (
    <div>
      <div className="contenido-header">
        <h1>Umbrales de alerta</h1>
        <p>
          Define desde qué valor una lectura es advertencia o crítica. Si dejas los tres campos vacíos, el sensor usa el
          estado que manda el simulador. Los cambios aplican a las lecturas nuevas.
        </p>
      </div>

      {error && <div className="mensaje-error">{error}</div>}
      {aviso && <div className="mensaje-exito">{aviso}</div>}

      <div className="tarjeta">
        {cargando ? (
          <div className="cargando">Cargando...</div>
        ) : sensores.length === 0 ? (
          <div className="texto-vacio">Aún no hay sensores registrados.</div>
        ) : (
          <div className="tabla-wrap">
            <table className="tabla">
              <thead>
                <tr>
                  <th>Equipo</th>
                  <th>Sensor</th>
                  <th>Mínimo crítico (≤)</th>
                  <th>Advertencia (≥)</th>
                  <th>Crítico (≥)</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {sensores.map((s) => {
                  const v = valores[s.id] || { adv: "", crit: "", min: "" };
                  return (
                    <tr key={s.id}>
                      <td>{s.equipoNombre || "—"}</td>
                      <td>{s.nombre}</td>
                      {[["min", "Mínimo"], ["adv", "Advertencia"], ["crit", "Crítico"]].map(([campo, etiqueta]) => (
                        <td key={campo}>
                          <input
                            type="number"
                            step="any"
                            style={{ width: 110 }}
                            aria-label={`${etiqueta} de ${s.nombre}`}
                            value={v[campo]}
                            disabled={!puede}
                            onChange={(e) => cambiar(s.id, campo, e.target.value)}
                          />
                        </td>
                      ))}
                      <td>
                        {puede && (
                          <button
                            className="boton-mini"
                            disabled={!hayCambios(s) || guardandoId === s.id}
                            onClick={() => guardar(s)}
                          >
                            {guardandoId === s.id ? "Guardando..." : "Guardar"}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

window.UmbralesSensores = UmbralesSensores;
