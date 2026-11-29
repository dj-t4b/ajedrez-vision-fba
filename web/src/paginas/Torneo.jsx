import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, Plus, Trash2 } from 'lucide-react'
import { api } from '../api.js'
import { useDatos } from '../componentes/useDatos.js'
import { ROLES_TORNEO } from '../Estructura.jsx'
import { nombreTorneo, PartidasDelTorneo } from './Partidas.jsx'
import { ListaCelulares } from './Celulares.jsx'

const PESTANAS = [['partidas', 'Partidas'], ['equipo', 'Equipo'], ['celulares', 'Celulares']]

/** Un torneo: sus partidas por mesa, su equipo (roles por torneo) y los celulares de las mesas. */
export default function Torneo() {
  const { id } = useParams()
  const { datos: torneo, error } = useDatos(`/api/v1/torneos/${id}`, 5000)
  const [pestana, setPestana] = useState('partidas')

  if (error && !torneo) return <div className="error" role="alert">{error}</div>
  if (!torneo) return <p className="secundario">Cargando torneo…</p>

  return (
    <>
      <div className="cabecera">
        <div>
          <Link to="/torneos" className="secundario" style={{ display: 'inline-flex', gap: 6, alignItems: 'center' }}>
            <ArrowLeft size={16} aria-hidden /> Torneos
          </Link>
          <h1 style={{ marginTop: 8 }}>{nombreTorneo(torneo)}</h1>
          <p>{[torneo.ciudad, torneo.ritmo && `Ritmo ${torneo.ritmo}`, ROLES_TORNEO[torneo.miRol] && `Su rol: ${ROLES_TORNEO[torneo.miRol]}`].filter(Boolean).join(' · ')}</p>
        </div>
      </div>
      <div className="filtros" role="tablist" aria-label="Secciones del torneo">
        {PESTANAS.map(([v, t]) => (
          <button key={v} role="tab" aria-selected={pestana === v} aria-pressed={pestana === v} onClick={() => setPestana(v)}>{t}</button>
        ))}
      </div>
      {pestana === 'partidas' && <PartidasDelTorneo torneo={torneo} />}
      {pestana === 'equipo' && <Equipo torneo={torneo} />}
      {pestana === 'celulares' && <ListaCelulares torneos={[torneo]} torneoId={torneo.id} />}
    </>
  )
}

/** Qué roles puede asignar cada uno: admin → todos; organizador → principal y adjunto; principal → adjunto y árbitros; adjunto → árbitros. */
function rolesAsignables(miRol) {
  if (miRol === 'ADMIN') return ['ORGANIZADOR', 'ARBITRO_PRINCIPAL', 'ADJUNTO_PRINCIPAL', 'ARBITRO']
  if (miRol === 'ORGANIZADOR') return ['ARBITRO_PRINCIPAL', 'ADJUNTO_PRINCIPAL']
  if (miRol === 'ARBITRO_PRINCIPAL') return ['ADJUNTO_PRINCIPAL', 'ARBITRO']
  if (miRol === 'ADJUNTO_PRINCIPAL') return ['ARBITRO']
  return []
}

const textoMesas = (mesas) => (mesas.length ? [...mesas].sort((a, b) => a - b).join(', ') : 'Todas')
const leerMesas = (texto) => [...new Set(texto.split(/[\s,;]+/).filter(Boolean).map(Number).filter((n) => n > 0))]

function Equipo({ torneo }) {
  const { datos: equipo, error, recargar } = useDatos(`/api/v1/torneos/${torneo.id}/asignaciones`)
  const [errorAccion, setErrorAccion] = useState('')
  const asignables = rolesAsignables(torneo.miRol)
  const editaMesas = asignables.includes('ARBITRO')

  async function accion(promesa) {
    setErrorAccion('')
    try {
      await promesa
      recargar()
    } catch (e) {
      setErrorAccion(e.message)
    }
  }

  return (
    <>
      {asignables.length > 0 && <NuevaAsignacion torneo={torneo} roles={asignables} onHecho={recargar} />}
      {(error || errorAccion) && <div className="error" role="alert" style={{ marginBottom: 16 }}>{error || errorAccion}</div>}
      {equipo?.length === 0 ? (
        <div className="vacio">Todavía no hay nadie asignado a este torneo.</div>
      ) : (
        <table className="tabla">
          <thead><tr><th>Nombre</th><th>Email</th><th>Rol en el torneo</th><th>Mesas</th><th><span className="sr-only">Acciones</span></th></tr></thead>
          <tbody>
            {equipo?.map((a) => (
              <tr key={a.id}>
                <td>{a.nombre}</td>
                <td className="secundario">{a.email}</td>
                <td>{ROLES_TORNEO[a.rol]}</td>
                <td>
                  {a.rol !== 'ARBITRO' ? <span className="secundario">{a.rol === 'ORGANIZADOR' ? '–' : 'Todas'}</span>
                    : editaMesas ? (
                      <input aria-label={`Mesas de ${a.nombre}`} defaultValue={a.mesas.join(', ')} placeholder="Todas" style={{ width: 140 }}
                        onBlur={(e) => accion(api(`/api/v1/asignaciones/${a.id}/mesas`, { metodo: 'PUT', cuerpo: { mesas: leerMesas(e.target.value) } }))} />
                    ) : textoMesas(a.mesas)}
                </td>
                <td style={{ textAlign: 'right' }}>
                  {asignables.includes(a.rol) && (
                    <button className="fantasma peligro" aria-label={`Quitar a ${a.nombre}`}
                      onClick={() => accion(api(`/api/v1/asignaciones/${a.id}`, { metodo: 'DELETE' }))}><Trash2 size={16} aria-hidden /></button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {editaMesas && <p className="ayuda" style={{ marginTop: 12 }}>Mesas de cada árbitro: números separados por comas. Vacío = todas las mesas.</p>}
    </>
  )
}

function NuevaAsignacion({ torneo, roles, onHecho }) {
  const { datos: personas } = useDatos('/api/v1/usuarios/directorio')
  const [f, setF] = useState({ usuarioId: '', rol: roles[roles.length - 1], mesas: '' })
  const [error, setError] = useState('')

  async function enviar(e) {
    e.preventDefault()
    setError('')
    try {
      await api(`/api/v1/torneos/${torneo.id}/asignaciones`, {
        metodo: 'POST',
        cuerpo: { usuarioId: Number(f.usuarioId), rol: f.rol, mesas: f.rol === 'ARBITRO' ? leerMesas(f.mesas) : [] },
      })
      setF({ ...f, usuarioId: '', mesas: '' })
      onHecho()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <form className="formulario" onSubmit={enviar}>
      <h2>Agregar al equipo</h2>
      {error && <div className="error" role="alert">{error}</div>}
      <div className="campos">
        <label>Persona
          <select required value={f.usuarioId} onChange={(e) => setF({ ...f, usuarioId: e.target.value })}>
            <option value="">Elegir…</option>
            {personas?.map((u) => <option key={u.id} value={u.id}>{u.nombre} ({u.email})</option>)}
          </select>
        </label>
        <label>Rol
          <select value={f.rol} onChange={(e) => setF({ ...f, rol: e.target.value })}>
            {roles.map((r) => <option key={r} value={r}>{ROLES_TORNEO[r]}</option>)}
          </select>
        </label>
        {f.rol === 'ARBITRO' && (
          <label>Mesas<input placeholder="Todas (o 1, 2, 5)" value={f.mesas} onChange={(e) => setF({ ...f, mesas: e.target.value })} /></label>
        )}
      </div>
      <div className="acciones"><button className="primario"><Plus size={18} aria-hidden /> Agregar</button></div>
    </form>
  )
}
