import { useEffect, useState } from 'react'
import { tiempos } from './reloj.js'

const formato = (s) => {
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), seg = Math.floor(s % 60)
  const dos = (n) => String(n).padStart(2, '0')
  return h ? `${h}:${dos(m)}:${dos(seg)}` : `${m}:${dos(seg)}`
}

/** Relojes estimados de la partida; no se muestran si el torneo no tiene ritmo o la partida no se inició. */
export default function Relojes({ partida, jugadas }) {
  const [ahora, setAhora] = useState(() => Date.now())
  const enMarcha = partida.estado === 'EN_CURSO'
  useEffect(() => {
    if (!enMarcha) return
    const t = setInterval(() => setAhora(Date.now()), 1000)
    return () => clearInterval(t)
  }, [enMarcha])

  if (!partida.ritmo || !partida.iniciadaEn) return null
  const { quedan, turno } = tiempos(partida.ritmo, partida.iniciadaEn, jugadas, enMarcha ? ahora : null)
  return (
    <div className="relojes" role="group" aria-label={`Relojes estimados, ritmo ${partida.ritmo}`}>
      {[partida.blancas, partida.negras].map((nombre, i) => (
        <div key={i} className={`reloj${enMarcha && turno === i ? ' activo' : ''}`}>
          <span className="secundario">{i === 0 ? '♔' : '♚'} {nombre}</span>
          <span className="num">{formato(quedan[i])}</span>
        </div>
      ))}
      <p className="ayuda">Tiempo estimado con la hora de cada jugada (ritmo {partida.ritmo}); no reemplaza al reloj oficial.</p>
    </div>
  )
}
