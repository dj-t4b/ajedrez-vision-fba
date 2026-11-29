import { test } from 'node:test'
import assert from 'node:assert/strict'
import { tiempos } from './reloj.js'

test('descuenta a cada bando su tiempo y suma el incremento', () => {
  const inicio = '2026-11-29T10:00:00'
  const jugadas = [{ registradaEn: '2026-11-29T10:01:00' }, { registradaEn: '2026-11-29T10:03:00' }]
  const { quedan, turno } = tiempos('90+30', inicio, jugadas, new Date('2026-11-29T10:04:00').getTime())
  assert.equal(turno, 0)
  assert.deepEqual(quedan, [90 * 60 - 60 + 30 - 60, 90 * 60 - 120 + 30])
})

test('no baja de cero', () => {
  assert.deepEqual(tiempos('1+0', '2026-11-29T10:00:00', [], new Date('2026-11-29T11:00:00').getTime()).quedan, [0, 60])
})
