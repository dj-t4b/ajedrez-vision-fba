import { useState } from 'react'
import { Link } from 'react-router-dom'
import { LogIn, LayoutDashboard } from 'lucide-react'
import { useSesion } from '../sesion.jsx'
import { useDatos } from '../componentes/useDatos.js'
import Tablero from '../componentes/Tablero.jsx'
import Marca from '../componentes/Marca.jsx'
import { nombreTorneo } from './Partidas.jsx'

/**
 * Visor público: galería de los tableros de un torneo, en vivo y sin iniciar sesión.
 * Al tocar un tablero se abre en grande (/vivo/:id).
 */
export default function Visor() {
  const { sesion } = useSesion()
  const { datos: torneos, error } = useDatos('/api/v1/publico/torneos', 10000)
  const [elegido, setElegido] = useState('')
  // Por defecto, el primer torneo con partidas en curso
  const torneoId = elegido || torneos?.find((t) => t.enCurso > 0)?.id || torneos?.[0]?.id || ''

  return (
    <div className="visor">
      <header className="visor-cabecera">
        <div className="marca"><Marca tamano={30} /><div>FBA<small>Partidas en vivo</small></div></div>
        {sesion
          ? <Link className="boton primario" to="/panel"><LayoutDashboard size={18} aria-hidden /> Ir al panel</Link>
          : <Link className="boton primario" to="/login"><LogIn size={18} aria-hidden /> Iniciar sesión</Link>}
      </header>

      <main className="visor-contenido">
        <div className="cabecera">
          <div>
            <h1>Partidas en vivo</h1>
            <p>Los tableros se actualizan solos. Toque uno para verlo en grande.</p>
          </div>
          {torneos?.length > 0 && (
            <label className="selector-torneo">
              <span className="secundario">Torneo</span>
              <select value={torneoId} onChange={(e) => setElegido(e.target.value)}>
                {torneos.map((t) => <option key={t.id} value={t.id}>{nombreTorneo(t)}{t.enCurso ? ` · ${t.enCurso} en curso` : ''}</option>)}
              </select>
            </label>
          )}
        </div>
        {error && <div className="error" role="alert">{error}</div>}
        {torneos?.length === 0 && <div className="vacio">Todavía no hay torneos.</div>}
        {torneoId && <Galeria torneoId={torneoId} />}
      </main>
    </div>
  )
}

function Galeria({ torneoId }) {
  const { datos: partidas, error } = useDatos(`/api/v1/publico/torneos/${torneoId}/partidas`, 3000)
  if (error) return <div className="error" role="alert">{error}</div>
  if (partidas?.length === 0) return <div className="vacio">Este torneo todavía no tiene partidas.</div>
  return (
    <div className="galeria">
      {partidas?.map((p) => (
        <Link key={p.id} to={`/vivo/${p.id}`} className="viva" aria-label={`Mesa ${p.mesa ?? '–'}: ${p.blancas} contra ${p.negras}`}>
          <div className="viva-arriba">
            <span className="mesa">Mesa {p.mesa ?? '–'}</span>
            {p.estado === 'EN_CURSO' ? <span className="etiqueta vivo">En vivo</span> : <span className="etiqueta">{p.resultado}</span>}
          </div>
          <div className="tablero"><Tablero id={`g-${p.id}`} fen={p.fenActual} /></div>
          <div className="jugadores">
            <span><span className="ficha blanca" aria-hidden /> {p.blancas}</span>
            <span><span className="ficha negra" aria-hidden /> {p.negras}</span>
          </div>
        </Link>
      ))}
    </div>
  )
}
