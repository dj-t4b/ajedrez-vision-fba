import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, ChevronFirst, ChevronLast, ChevronLeft, ChevronRight, FileText, LogIn } from 'lucide-react'
import { BASE } from '../api.js'
import { useSesion } from '../sesion.jsx'
import { useDatos } from '../componentes/useDatos.js'
import Tablero from '../componentes/Tablero.jsx'
import Marca from '../componentes/Marca.jsx'
import Relojes from '../componentes/Relojes.jsx'

const FEN_INICIAL = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1'

/** Un tablero del visor público, en grande, con sus jugadas y el PGN. Sin iniciar sesión. */
export default function VivoPartida() {
  const { id } = useParams()
  const { sesion } = useSesion()
  const { datos, error } = useDatos(`/api/v1/publico/partidas/${id}`, 3000)

  const jugadas = datos?.jugadas ?? []
  // Jugada que se está mirando (0 = posición inicial); null = en vivo, sigue a la última
  const [ver, setVer] = useState(null)
  const total = jugadas.length
  const actual = ver ?? total
  const ir = (n) => setVer(n >= total ? null : Math.max(0, n))
  useEffect(() => {
    const tecla = (e) => {
      if (e.target.closest('input, select, textarea')) return
      const destino = { ArrowLeft: actual - 1, ArrowRight: actual + 1, Home: 0, End: total }[e.key]
      if (destino === undefined) return
      e.preventDefault()
      setVer(destino >= total ? null : Math.max(0, destino))
    }
    window.addEventListener('keydown', tecla)
    return () => window.removeEventListener('keydown', tecla)
  }, [actual, total])

  const filas = []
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
              <div>
                <div className="tablero">
                  <Tablero fen={actual === 0 ? FEN_INICIAL : jugadas[actual - 1]?.fenResultante ?? p.fenActual} ultima={jugadas[actual - 1]?.uci} />
                </div>
                <div className="navegar" role="group" aria-label="Recorrer las jugadas (también con las flechas del teclado)">
                  <button onClick={() => ir(0)} disabled={actual === 0} aria-label="Posición inicial"><ChevronFirst size={18} aria-hidden /></button>
                  <button onClick={() => ir(actual - 1)} disabled={actual === 0} aria-label="Jugada anterior"><ChevronLeft size={18} aria-hidden /></button>
                  <span className="secundario num" aria-live="polite">{actual === 0 ? 'Inicio' : `${Math.ceil(actual / 2)}${actual % 2 ? '.' : '…'} ${jugadas[actual - 1].san}`}</span>
                  <button onClick={() => ir(actual + 1)} disabled={ver === null} aria-label="Jugada siguiente"><ChevronRight size={18} aria-hidden /></button>
                  <button onClick={() => ir(total)} disabled={ver === null} aria-label="Última jugada, en vivo"><ChevronLast size={18} aria-hidden /></button>
                  {ver !== null && p.estado === 'EN_CURSO' && <button className="primario" onClick={() => setVer(null)}>En vivo</button>}
                </div>
              </div>
              <div className="lado">
                <Relojes partida={p} jugadas={jugadas} />
                <div className="jugadas">
                  {jugadas.length === 0 ? <div className="vacio">Todavía no hay jugadas.</div> : (
                    <table aria-label="Jugadas">
                      <tbody>
                        {filas.map(([b, n], i) => (
                          <tr key={i}>
                            <td className="n">{i + 1}.</td>
                            {[b, n].map((j) => (
                              <td key={j?.numero ?? 'vacia'}>
                                {j && <button type="button" className={`san tocable${j.numero === actual ? ' activa' : ''}`} aria-pressed={j.numero === actual}
                                  onClick={() => ir(j.numero)}>{j.san}</button>}
                              </td>
                            ))}
                          </tr>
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
