import { hoyEnChile, mes } from './formato'

export interface Compra {
  id: number
  fecha: string
  que: string
  paraQue: string | null
  monto: number
  estado: 'POR_REVISAR' | 'ACEPTADO' | 'RECHAZADO' | 'ANULADO'
  motivo: string | null
  subidaPor: string
}

export interface Rendicion {
  unidadId: number
  unidad: string
  mes: string
  plazo: string
  abierto: boolean
  tesorero: { id: number; nombre: string; vigente: boolean } | null
  dirigentes: { id: number; nombre: string }[]
  compras: Compra[]
  total: number
  aceptado: number
  porRevisar: number
  transferencia: { fecha: string; monto: number; recibe: string | null } | null
  // No llegan a un Asistente
  recaudado: number | null
  gastado: number | null
  queda: number | null
  // Lo que puso el grupo
  aporte: number | null
}

export interface Pendiente {
  unidadId: number
  unidad: string
  mes: string
  plazo: string
  compras: number
  total: number
  porRevisar: number
  seTransfiereDesde: string
}

export const estados: Record<Compra['estado'], { texto: string; clase: string }> = {
  POR_REVISAR: { texto: 'Por revisar', clase: 'et' },
  ACEPTADO: { texto: 'Aceptada', clase: 'et ok' },
  RECHAZADO: { texto: 'Rechazada', clase: 'et debe' },
  ANULADO: { texto: 'Anulada', clase: 'et' },
}

// "2026-12" y los meses de antes; 0 es el actual
export function haceMeses(n: number) {
  const [anio, m] = hoyEnChile().split('-').map(Number)
  return new Date(Date.UTC(anio, m - 1 - n)).toISOString().slice(0, 7)
}

// "diciembre"; con el año solo si no es el actual
export const nombreMes = (anioMes: string) => (anioMes.startsWith(hoyEnChile().slice(0, 4)) ? mes(anioMes).split(' ')[0] : mes(anioMes))
export const conMayuscula = (texto: string) => texto.charAt(0).toUpperCase() + texto.slice(1)
