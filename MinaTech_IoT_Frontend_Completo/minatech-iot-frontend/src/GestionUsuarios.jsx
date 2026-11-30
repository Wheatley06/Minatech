const { useState: useStateUsr, useEffect: useEffectUsr } = React;

const ROLES_TEXTO = {
  MINERO_OPERADOR: "Minero / Operador",
  JEFE_OPERACIONES: "Jefe de Operaciones",
  ADMINISTRADOR: "Administrador",
};

function fechaCorta(valor) {
  if (!valor) return "—";
  try {
    return new Date(valor).toLocaleString("es-PE");
  } catch (e) {
    return valor;
  }
}

function estadoInvitacion(inv) {
  if (inv.usada) return { clase: "badge-normal", texto: "Usada" };
  if (inv.vigente) return { clase: "badge-alerta", texto: "Pendiente" };
  return { clase: "badge-critico", texto: "Vencida" };
}

/** Pantalla "Usuarios" (solo Administrador): usuarios, roles e invitaciones de un solo uso. */
function GestionUsuarios() {
  const [usuarios, setUsuarios] = useStateUsr([]);
  const [invitaciones, setInvitaciones] = useStateUsr([]);
  const [recuperacion, setRecuperacion] = useStateUsr(null);
  const [cargando, setCargando] = useStateUsr(true);
  const [error, setError] = useStateUsr("");
  const [aviso, setAviso] = useStateUsr("");
  const [ocupadoId, setOcupadoId] = useStateUsr(null);

  const [emailInv, setEmailInv] = useStateUsr("");
  const [rolInv, setRolInv] = useStateUsr("JEFE_OPERACIONES");
  const [generando, setGenerando] = useStateUsr(false);
  const [ultima, setUltima] = useStateUsr(null);
  const [copiado, setCopiado] = useStateUsr(false);

  const miEmail = (() => {
    const s = obtenerSesion();
    return s && s.usuario ? s.usuario.email : null;
  })();

  async function cargar() {
    try {
      const [u, i] = await Promise.all([Api.listarUsuarios(), Api.listarInvitaciones()]);
      setUsuarios(u);
      setInvitaciones(i);
    } catch (err) {
      setError(err.message);
    } finally {
      setCargando(false);
    }
  }

  useEffectUsr(() => {
    cargar();
  }, []);

  async function ejecutar(id, accion) {
    setOcupadoId(id);
    setError("");
    setAviso("");
    try {
      await accion();
      await cargar();
    } catch (err) {
      setError(err.message);
    } finally {
      setOcupadoId(null);
    }
  }

  async function generar(e) {
    e.preventDefault();
    setError("");
    setAviso("");
    setCopiado(false);
    setGenerando(true);
    try {
      const inv = await Api.crearInvitacion(emailInv.trim(), rolInv);
      setUltima(inv);
      setEmailInv("");
      await cargar();
    } catch (err) {
      setError(err.message);
    } finally {
      setGenerando(false);
    }
  }

  async function reenviar(inv) {
    setOcupadoId(inv.id);
    setError("");
    setAviso("");
    try {
      const r = await Api.reenviarInvitacion(inv.id);
      setAviso(r.mensajeCorreo || "Listo.");
    } catch (err) {
      setError(err.message);
    } finally {
      setOcupadoId(null);
    }
  }

  async function generarCodigoRecuperacion(u) {
    if (!window.confirm(`¿Generar un código para que ${u.email} restablezca su contraseña?`)) return;
    setOcupadoId(u.id);
    setError("");
    setAviso("");
    try {
      const r = await Api.codigoRecuperacionUsuario(u.id);
      setRecuperacion(r);
    } catch (err) {
      setError(err.message);
    } finally {
      setOcupadoId(null);
    }
  }

  async function copiar(texto) {
    try {
      await navigator.clipboard.writeText(texto);
      setCopiado(true);
    } catch (e) {
      setAviso("No se pudo copiar automáticamente; selecciona el código y cópialo a mano.");
    }
  }

  return (
    <div>
      <div className="contenido-header">
        <h1>Usuarios</h1>
        <p>
          Invita personas con un código de un solo uso (válido 48 horas, atado a su correo y a un rol), cambia roles
          y desactiva cuentas. El rol Administrador solo se otorga promoviendo a un usuario existente.
        </p>
      </div>

      {error && <div className="mensaje-error">{error}</div>}
      {aviso && <div className="mensaje-error">{aviso}</div>}
      {recuperacion && (
        <div className="mensaje-exito" style={{ marginBottom: 16 }}>
          <div>Código de recuperación para <strong>{recuperacion.email}</strong> (vale {recuperacion.minutosVigencia} min, un solo uso):</div>
          <div style={{ fontFamily: "var(--fuente-mono)", fontSize: 20, margin: "8px 0", letterSpacing: 1 }}>
            {recuperacion.codigo}
          </div>
          <div style={{ fontSize: 12 }}>
            {recuperacion.correoEnviado ? "También se envió por correo." : "Entrégaselo: lo usa en «¿Olvidaste tu contraseña?» al iniciar sesión."}{" "}
            <button className="boton-mini" type="button" onClick={() => setRecuperacion(null)}>Cerrar</button>
          </div>
        </div>
      )}

      <div className="dos-columnas-formulario">
        <div className="tarjeta">
          <div className="barra-acciones">
            <strong>Nueva invitación</strong>
          </div>
          <form onSubmit={generar}>
            <div className="campo">
              <label>Correo de la persona</label>
              <input type="email" value={emailInv} onChange={(e) => setEmailInv(e.target.value)} required />
            </div>
            <div className="campo">
              <label>Rol que tendrá</label>
              <select value={rolInv} onChange={(e) => setRolInv(e.target.value)}>
                <option value="JEFE_OPERACIONES">Jefe de Operaciones</option>
                <option value="MINERO_OPERADOR">Minero / Operador</option>
              </select>
            </div>
            <button className="boton-primario" type="submit" disabled={generando}>
              {generando ? "Generando..." : "Generar código"}
            </button>
          </form>

          {ultima && (
            <div className="mensaje-exito" style={{ marginTop: 16 }}>
              <div>Código para <strong>{ultima.email}</strong> ({ROLES_TEXTO[ultima.rol]}):</div>
              <div style={{ fontFamily: "var(--fuente-mono)", fontSize: 20, margin: "8px 0", letterSpacing: 1 }}>
                {ultima.codigo}
              </div>
              <button className="boton-mini" type="button" onClick={() => copiar(ultima.codigo)}>
                {copiado ? "Copiado" : "Copiar código"}
              </button>
              <div style={{ fontSize: 12, marginTop: 8 }}>
                {ultima.mensajeCorreo ? ultima.mensajeCorreo + " " : ""}Vence el {fechaCorta(ultima.fechaExpiracion)}.
              </div>
            </div>
          )}
        </div>

        <div className="tarjeta">
          <div className="barra-acciones">
            <strong>Invitaciones</strong>
          </div>
          {cargando ? (
            <div className="cargando">Cargando...</div>
          ) : invitaciones.length === 0 ? (
            <div className="texto-vacio">Todavía no hay invitaciones.</div>
          ) : (
            <div className="tabla-wrap">
              <table className="tabla">
                <thead>
                  <tr>
                    <th>Correo</th>
                    <th>Rol</th>
                    <th>Código</th>
                    <th>Vence</th>
                    <th>Estado</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  {invitaciones.map((inv) => {
                    const est = estadoInvitacion(inv);
                    return (
                      <tr key={inv.id}>
                        <td>{inv.email}</td>
                        <td>{ROLES_TEXTO[inv.rol]}</td>
                        <td style={{ fontFamily: "var(--fuente-mono)" }}>{inv.usada ? "—" : inv.codigo}</td>
                        <td>{fechaCorta(inv.fechaExpiracion)}</td>
                        <td><span className={`badge ${est.clase}`}>{est.texto}</span></td>
                        <td>
                          {!inv.usada && (
                            <>
                              {inv.vigente && (
                                <button
                                  className="boton-mini"
                                  style={{ marginRight: 6 }}
                                  disabled={ocupadoId === inv.id}
                                  onClick={() => reenviar(inv)}
                                >
                                  Reenviar correo
                                </button>
                              )}
                              <button
                                className="boton-mini"
                                disabled={ocupadoId === inv.id}
                                onClick={() => ejecutar(inv.id, () => Api.anularInvitacion(inv.id))}
                              >
                                Anular
                              </button>
                            </>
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

      <div className="tarjeta" style={{ marginTop: 24 }}>
        <div className="barra-acciones">
          <strong>Usuarios registrados</strong>
        </div>
        {cargando ? (
          <div className="cargando">Cargando...</div>
        ) : (
          <div className="tabla-wrap">
            <table className="tabla">
              <thead>
                <tr>
                  <th>Nombre</th>
                  <th>Correo</th>
                  <th>Rol</th>
                  <th>Estado</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {usuarios.map((u) => {
                  const esYo = u.email === miEmail;
                  return (
                    <tr key={u.id}>
                      <td>{u.nombres} {u.apellidos}{esYo ? " (tú)" : ""}</td>
                      <td>{u.email}</td>
                      <td>
                        <select
                          value={u.rol}
                          disabled={esYo || ocupadoId === u.id}
                          onChange={(e) => ejecutar(u.id, () => Api.cambiarRolUsuario(u.id, e.target.value))}
                        >
                          <option value="MINERO_OPERADOR">Minero / Operador</option>
                          <option value="JEFE_OPERACIONES">Jefe de Operaciones</option>
                          <option value="ADMINISTRADOR">Administrador</option>
                        </select>
                      </td>
                      <td>
                        <span className={`badge ${u.activo ? "badge-normal" : "badge-critico"}`}>
                          {u.activo ? "Activo" : "Desactivado"}
                        </span>
                      </td>
                      <td>
                        {!esYo && (
                          <button
                            className="boton-mini"
                            disabled={ocupadoId === u.id}
                            onClick={() => ejecutar(u.id, () => Api.cambiarActivoUsuario(u.id, !u.activo))}
                          >
                            {u.activo ? "Desactivar" : "Activar"}
                          </button>
                        )}{" "}
                        <button
                          className="boton-mini"
                          disabled={ocupadoId === u.id}
                          title="Genera un código para que esta persona cambie su contraseña"
                          onClick={() => generarCodigoRecuperacion(u)}
                        >
                          Restablecer contraseña
                        </button>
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

window.GestionUsuarios = GestionUsuarios;
