import { useEffect, useState } from 'react'
import { Link2, Smartphone, X } from 'lucide-react'
import QRCode from 'qrcode'
import { api } from '../api.js'
import { useDatos } from '../componentes/useDatos.js'
import { gestiona } from '../Estructura.jsx'
import { nombreTorneo } from './Partidas.jsx'

const DETECCION = {
  BUSCANDO: ['Buscando el tablero', 'aviso'],
  DETECTADO: ['Tablero detectado', 'ok'],
  LEYENDO: ['Leyendo jugadas', 'vivo'],
  DESCONECTADO: ['Desconectado', 'apagado'],
}

/** Qué está haciendo la cámara del celular de una mesa. */
export function EstadoCelular({ deteccion }) {
  const [texto, clase] = DETECCION[deteccion] ?? ['Sin celular', 'apagado']
  return <span className={`etiqueta ${clase}`}>{texto}</span>
}

const haceCuanto = (iso) => {
  if (!iso) return 'nunca'
  const s = Math.round((Date.now() - new Date(iso)) / 1000)
  return s < 60 ? `hace ${s} s` : s < 3600 ? `hace ${Math.round(s / 60)} min` : new Date(iso).toLocaleString('es-BO')
}

/** Pestaña Celulares: todos los celulares de los torneos de la persona. */
export default function Celulares() {
  const { datos: torneos } = useDatos('/api/v1/torneos')
  return (
    <>
      <div className="cabecera">
        <div>
          <h1>Celulares</h1>
          <p>Vincule los celulares de las mesas, páselos a otro torneo o mesa, o desvincúlelos.</p>
        </div>
      </div>
      {torneos && <ListaCelulares torneos={torneos} />}
    </>
  )
}

/**
 * Celulares con su estado de detección. Con torneoId muestra solo los de ese torneo. El árbitro principal,
 * su adjunto y el administrador vinculan, mueven y desvinculan; los demás solo ven.
 */
export function ListaCelulares({ torneos, torneoId }) {
  const { datos, error, recargar } = useDatos('/api/v1/dispositivos', 3000)
  const celulares = datos?.filter((c) => !torneoId || c.torneoId === torneoId)
  const rol = Object.fromEntries(torneos.map((t) => [t.id, t.miRol]))
  const gestionables = torneos.filter((t) => gestiona(t.miRol))
  const [destino, setDestino] = useState(torneoId ?? gestionables[0]?.id ?? '')
  const [vinculacion, setVinculacion] = useState(null)
  const [errorAccion, setErrorAccion] = useState('')

  async function accion(promesa, despues) {
    setErrorAccion('')
    try {
      despues?.(await promesa)
      recargar()
    } catch (e) {
      setErrorAccion(e.message)
    }
  }
  const mover = (c, cambios) => accion(api(`/api/v1/dispositivos/${c.id}/mesa`, { metodo: 'PUT', cuerpo: { mesa: c.mesa, torneoId: c.torneoId, ...cambios } }))
  const unTorneo = torneos.find((t) => t.id === Number(destino))

  return (
    <>
      {gestionables.length > 0 && (
        vinculacion
          ? <PanelVinculacion vinculacion={vinculacion} torneo={unTorneo}
              onCerrar={() => accion(api(`/api/v1/torneos/${destino}/vinculacion`, { metodo: 'DELETE' }), () => setVinculacion(null))} />
          : (
            <div className="formulario" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 16, flexWrap: 'wrap' }}>
              <div>
                <h2>Vincular celulares</h2>
                <p className="ayuda">Un solo QR por torneo. Cada celular que lo escanee recibe un código (C-01, C-02…) y la siguiente mesa libre.</p>
              </div>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                {!torneoId && (
                  <select aria-label="Torneo para vincular" value={destino} onChange={(e) => setDestino(e.target.value)}>
                    {gestionables.map((t) => <option key={t.id} value={t.id}>{nombreTorneo(t)}</option>)}
                  </select>
                )}
                <button className="primario" onClick={() => accion(api(`/api/v1/torneos/${destino}/vinculacion`, { metodo: 'POST' }), setVinculacion)}>
                  <Link2 size={18} aria-hidden /> Abrir vinculación
                </button>
              </div>
            </div>
          )
      )}
      {(error || errorAccion) && <div className="error" role="alert" style={{ marginBottom: 16 }}>{error || errorAccion}</div>}
      {celulares?.length === 0 ? (
        <div className="vacio">Todavía no hay celulares vinculados.</div>
      ) : (
        <table className="tabla">
          <thead>
            <tr><th>Celular</th>{!torneoId && <th>Torneo</th>}<th>Mesa</th><th>Cámara</th><th>Último contacto</th><th><span className="sr-only">Acciones</span></th></tr>
          </thead>
          <tbody>
            {celulares?.map((c) => {
              const puede = gestiona(rol[c.torneoId])
              return (
                <tr key={c.id}>
                  <td><span style={{ display: 'inline-flex', gap: 8, alignItems: 'center', fontWeight: 600 }}><Smartphone size={16} aria-hidden /> {c.codigo}</span></td>
                  {!torneoId && (
                    <td>
                      {puede && gestionables.length > 1 ? (
                        <select aria-label={`Torneo de ${c.codigo}`} value={c.torneoId} onChange={(e) => mover(c, { torneoId: Number(e.target.value) })}>
                          {gestionables.map((t) => <option key={t.id} value={t.id}>{nombreTorneo(t)}</option>)}
                        </select>
                      ) : c.torneo}
                    </td>
                  )}
                  <td>
                    {puede ? (
                      <input type="number" min={1} aria-label={`Mesa de ${c.codigo}`} defaultValue={c.mesa} key={`${c.torneoId}-${c.mesa}`} style={{ width: 80 }}
                        onBlur={(e) => Number(e.target.value) !== c.mesa && mover(c, { mesa: Number(e.target.value) })} />
                    ) : c.mesa}
                  </td>
                  <td><EstadoCelular deteccion={c.deteccion} /></td>
                  <td className="secundario">{haceCuanto(c.ultimoContacto)}</td>
                  <td style={{ textAlign: 'right' }}>
                    {puede && (
                      <button className="fantasma peligro" onClick={() => accion(api(`/api/v1/dispositivos/${c.id}`, { metodo: 'DELETE' }))}>
                        <X size={16} aria-hidden /> Desvincular
                      </button>
                    )}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      )}
    </>
  )
}

const CLAVE_SERVIDOR = 'ajedrez.servidorPublico'

function PanelVinculacion({ vinculacion, torneo, onCerrar }) {
  const [servidor, setServidor] = useState(() => localStorage.getItem(CLAVE_SERVIDOR) || vinculacion.servidor)
  const [qr, setQr] = useState('')
  // Abierta por el túnel (o cualquier dirección pública), esa va primero en el QR; la red local queda de respaldo
  const publica = /^(localhost|127\.|10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(location.hostname)
    ? '' : `i=${encodeURIComponent(location.origin + import.meta.env.BASE_URL.replace(/\/$/, ''))}&`
  const contenido = `ajedrezfba://vincular?${publica}s=${encodeURIComponent(servidor)}&p=${vinculacion.pin}`

  useEffect(() => {
    QRCode.toDataURL(contenido, { width: 280, margin: 1 }).then(setQr)
  }, [contenido])

  return (
    <div className="formulario" style={{ display: 'grid', gridTemplateColumns: 'auto 1fr', gap: 24, alignItems: 'center' }}>
      {qr && <img src={qr} width={280} height={280} alt={`QR de vinculación, PIN ${vinculacion.pin}`} />}
      <div style={{ display: 'grid', gap: 12 }}>
        <h2>Escanee con la app de cada mesa{torneo && ` · ${nombreTorneo(torneo)}`}</h2>
        <div>
          <div className="secundario">o escriba el PIN</div>
          <div className="num" style={{ fontSize: '2.75rem', fontWeight: 600, letterSpacing: '0.08em' }}>{vinculacion.pin}</div>
          <div className="ayuda">Válido hasta las {new Date(vinculacion.venceEn).toLocaleTimeString('es-BO', { hour: '2-digit', minute: '2-digit' })}</div>
        </div>
        <label>Dirección del servidor para los celulares
          <input value={servidor} onChange={(e) => { setServidor(e.target.value); localStorage.setItem(CLAVE_SERVIDOR, e.target.value) }} />
        </label>
        <p className="ayuda">Con el cable USB es http://localhost:8080/ajedrez; por Wi-Fi, la IP de esta computadora.</p>
        <div><button onClick={onCerrar}>Cerrar vinculación</button></div>
      </div>
    </div>
  )
}
