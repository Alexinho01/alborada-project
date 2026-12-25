// Receso, retiro, vuelta y cambio de unidad: las formas y las frases
import { fechaBreve, hoyEnChile, mes, mesSolo, monto } from './formato'

export type Tipo = 'RECESO' | 'RETIRO' | 'VUELTA' | 'UNIDAD'
export type Situacion = 'PARTICIPA' | 'RECESO' | 'RETIRO' | 'INACTIVO'

export interface Efectos {
  meses: string[]
  monto: number
  credencial: number | null
  campamentos: string[]
  conSaldo: boolean
}

export interface CambiosPersona {
  situacion: Situacion
  desde: string | null
  siguiente: string | null
  pedido: { id: number; tipo: Tipo; desde: string; estado: 'PENDIENTE' | 'ACEPTADO'; unidadNueva: string | null; puedeCancelar: boolean } | null
  rechazo: { tipo: Tipo; respuesta: string } | null
  efectos: Efectos
}

export interface PorResponder {
  id: number
  tipo: Tipo
  desde: string | null
  nombre: string
  edad: number | null
  unidad: string
  unidadNueva: string | null
  // La unidad que recibe no ve quién lo pidió
  pidio: string | null
  cuotas: number | null
  monto: number | null
  saldo: number | null
  puedeResponder: boolean
  puedeCancelar: boolean
}

export interface Inactivo {
  id: number
  nombre: string
  unidad: string
  situacion: Situacion
  desde: string | null
}

export const queEs: Record<Tipo, string> = { RECESO: 'Receso', RETIRO: 'Retiro', VUELTA: 'Vuelta', UNIDAD: 'Cambio de unidad' }

export const dia = (iso: string) => fechaBreve(iso, hoyEnChile().slice(0, 4))

export function situacionEnPalabras(situacion: Situacion | undefined, desde?: string | null) {
  if (situacion === 'PARTICIPA') return 'Participa'
  if (situacion !== 'RECESO') return 'Ya no participa'
  return desde ? `En receso desde el ${dia(desde)}` : 'En receso'
}

// Lo que cada rol puede pedir, según cómo está la persona
export function opciones(rol: string, situacion: Situacion, siguiente: string | null): Tipo[] {
  const pide = ['ROLE_RESPONSABLE_UNIDAD', 'ROLE_TESORERO', 'ROLE_ADMIN'].includes(rol)
  const muda = ['ROLE_RESPONSABLE_UNIDAD', 'ROLE_RESPONSABLE_GRUPO', 'ROLE_ASISTENTE_GRUPO', 'ROLE_ADMIN'].includes(rol)
  if (situacion === 'PARTICIPA') return [...(pide ? (['RECESO', 'RETIRO'] as const) : []), ...(muda && siguiente ? (['UNIDAD'] as const) : [])]
  if (!pide) return []
  return situacion === 'RECESO' ? ['VUELTA', 'RETIRO'] : ['VUELTA']
}

export function mesDesdeElQueSeCobra(desde: string) {
  const [anio, numero, delMes] = desde.split('-').map(Number)
  return mesSolo(new Date(Date.UTC(anio, numero - (delMes <= 15 ? 1 : 0))).toISOString().slice(0, 7))
}

function mesesEnPalabras(meses: string[]) {
  const actual = hoyEnChile().slice(0, 4)
  return new Intl.ListFormat('es-CL').format(meses.map((m) => (m.startsWith(actual) ? mesSolo(m) : mes(m))))
}

export interface Frase {
  si: boolean
  texto: string
}

export function loQuePasara(tipo: Tipo, e: Efectos, desde: string, unidad: string, siguiente: string | null): Frase[] {
  const si = (texto: string) => ({ si: true, texto })
  const no = (texto: string) => ({ si: false, texto })
  if (tipo === 'UNIDAD') {
    return [
      si(`${siguiente} tiene que aceptar. Hasta entonces sigue en ${unidad}.`),
      si(`Lo que ya pagó se queda en ${unidad}. Lo que pague después cuenta para ${siguiente} (*).`),
      si('Sus datos, su asistencia y sus pagos también pasan.'),
      no(`Sale de su patrulla. ${siguiente} le pone su etapa.`),
    ]
  }
  const credencial = e.credencial ? monto(e.credencial) : ''
  if (tipo === 'VUELTA') {
    return [
      si('Vuelve a la lista de la unidad y a la asistencia.'),
      si('Se le cobran cuotas desde que vuelve. Si vuelve después del 15, desde el mes siguiente (*).'),
      ...(credencial ? [no(`Debe la credencial de este año: ${credencial}.`)] : []),
    ]
  }
  const receso = tipo === 'RECESO'
  return [
    si(`Desde el ${dia(desde)} no se le cobran cuotas.`),
    si(e.meses.length ? `Se perdona lo que debe en cuotas: ${mesesEnPalabras(e.meses)}, ${monto(e.monto)} (*).` : 'No debe cuotas.'),
    receso ? (e.conSaldo ? [si('Guarda su saldo para cuando vuelva.')] : []) : [si('Sus datos y pagos no se borran, por si algún día vuelve.')],
    !receso && e.conSaldo ? [no('Su saldo queda para el grupo.')] : [],
    no('No se devuelven las cuotas pagadas por adelantado.'),
    credencial ? [no(receso ? `Si vuelve este año, igual debe la credencial: ${credencial}.` : `La credencial no se perdona: ${credencial}.`)] : [],
    e.campamentos.length ? [no(`Ya pagó algo de ${new Intl.ListFormat('es-CL').format(e.campamentos)}. El campamento no cambia.`)] : [],
  ].flat()
}
