/**
 * Tiempo restante de cada bando [blancas, negras] en segundos, según el ritmo (90+30 = 90 min + 30 s por
 * jugada), la hora de inicio y la hora en que se registró cada jugada. Es una estimación: la cámara
 * registra la jugada uno o dos segundos después de hecha.
 * shortcut: las horas del servidor vienen sin zona y se leen como hora local; vale si el navegador está en Bolivia como el servidor.
 */
export function tiempos(ritmo, iniciadaEn, jugadas, ahora) {
  const [min, inc] = ritmo.split('+').map(Number)
  const quedan = [min * 60, min * 60]
  let desde = new Date(iniciadaEn).getTime()
  jugadas.forEach((j, i) => {
    const t = new Date(j.registradaEn).getTime()
    quedan[i % 2] += inc - Math.max(0, t - desde) / 1000
    desde = t
  })
  const turno = jugadas.length % 2
  if (ahora != null) quedan[turno] -= Math.max(0, ahora - desde) / 1000
  return { quedan: quedan.map((s) => Math.max(0, s)), turno }
}
