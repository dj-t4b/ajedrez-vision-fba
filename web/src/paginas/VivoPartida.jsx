import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, FileText, LogIn } from 'lucide-react'
import { BASE } from '../api.js'
import { useSesion } from '../sesion.jsx'
import { useDatos } from '../componentes/useDatos.js'
import Tablero from '../componentes/Tablero.jsx'
import Marca from '../componentes/Marca.jsx'

/** Un tablero del visor público, en grande, con sus jugadas y el PGN. Sin iniciar sesión. */
export default function VivoPartida() {
  const { id } = useParams()
  const { sesion } = useSesion()
  const { datos, error } = useDatos(`/api/v1/publico/partidas/${id}`, 3000)

  const filas = []
  const jugadas = datos?.jugadas ?? []
  for (let i = 0; i < jugadas.length; i += 2) filas.push([jugadas[i], jugadas[i + 1]])
  const p = datos?.partida

  return (
    <div className="visor">
      <header className="visor-cabecera">
        <Link to="/" className="marca" style={{ color: 'inherit', textDecoration: 'none' }}><Marca tamano={30} /><div>FBA<small>Partidas en vivo</small></div></Link>
        {!sesion && <Link className="boton primario" to="/login"><LogIn size={18} aria-hidden /> Iniciar sesión</Link>}
      </header>
      <main className="visor-contenido">
        <Link to="/" className="secundario" style={{ display: 'inline-flex', gap: 6, alignItems: 'center' }}>
          <ArrowLeft size={16} aria-hidden /> Todos los tableros
        </Link>
        {error && !datos && <div className="error" role="alert" style={{ marginTop: 16 }}>{error}</div>}
        {p && (
          <>
            <div className="cabecera" style={{ marginTop: 12 }}>
              <div>
                <h1>{p.blancas} – {p.negras}</h1>
                <p>{[p.categoria ? `${p.torneo} · ${p.categoria}` : p.torneo, p.mesa && `Mesa ${p.mesa}`, p.ronda && `Ronda ${p.ronda}`].filter(Boolean).join(' · ')}</p>
              </div>
              {p.estado === 'EN_CURSO' ? <span className="etiqueta vivo">En vivo</span> : <span className="etiqueta">Finalizada {p.resultado}</span>}
            </div>
            <div className="partida">
              <div className="tablero"><Tablero fen={p.fenActual} ultima={jugadas.at(-1)?.uci} /></div>
              <div className="lado">
                <div className="jugadas">
                  {jugadas.length === 0 ? <div className="vacio">Todavía no hay jugadas.</div> : (
                    <table aria-label="Jugadas">
                      <tbody>
                        {filas.map(([b, n], i) => (
                          <tr key={i}><td className="n">{i + 1}.</td><td className="san">{b.san}</td><td className="san">{n?.san}</td></tr>
                        ))}
                      </tbody>
                    </table>
                  )}
                </div>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
                    <h2>PGN</h2>
                    <a className="boton" href={`${BASE}/api/v1/publico/partidas/${id}/pgn`} download><FileText size={16} aria-hidden /> Descargar PGN</a>
                  </div>
                  <p className="pgn mono">{datos.pgn}</p>
                </div>
              </div>
            </div>
          </>
        )}
      </main>
    </div>
  )
}
