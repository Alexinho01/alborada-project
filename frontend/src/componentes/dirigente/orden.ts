import type { Persona } from '../../dirigentes'
import { unidades } from '../../tema/unidades'

// Por unidad y patrulla, con quien no tiene patrulla al final
export const porPatrulla = (a: Persona, b: Persona) =>
  unidades.indexOf(a.unidad) - unidades.indexOf(b.unidad) ||
  Number(!a.patrulla) - Number(!b.patrulla) ||
  (a.patrulla?.nombre ?? '').localeCompare(b.patrulla?.nombre ?? '') ||
  a.nombre.localeCompare(b.nombre)

// La asistencia no trae la patrulla: se toma de la lista
export function ordenar<T extends { id: number; nombre: string }>(filas: T[], personas: Persona[]) {
  const orden = [...personas].sort(porPatrulla).map((p) => p.id)
  const patrullas = new Map(personas.map((p) => [p.id, p.patrulla]))
  const lugar = (id: number) => (orden.includes(id) ? orden.indexOf(id) : orden.length)
  return [...filas].sort((a, b) => lugar(a.id) - lugar(b.id)).map((f) => ({ ...f, patrulla: patrullas.get(f.id) ?? null }))
}
