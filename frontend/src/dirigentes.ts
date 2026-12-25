import type { Inactivo } from './cambios'
import type { Deuda } from './tipos'

export type Marca = 'VINO' | 'FALTO' | 'JUSTIFICO'
export type Color = 'VERDE' | 'AMARILLO' | 'ROJO' | 'AZUL' | 'NARANJO' | 'MORADO'

export interface Contacto {
  nombre: string
  telefono: string
}

export interface Persona {
  id: number
  nombre: string
  unidad: string
  rut: string | null
  faltanDatos: boolean
  fechaNacimiento: string | null
  edad: number | null
  direccion: string | null
  patrulla: { id: number; nombre: string; color: Color } | null
  etapa: string | null
  etapaCorresponde: string | null
  credencialPagada: boolean
  fichaMedica: boolean
  autorizaImagen: boolean
  contacto: Contacto | null
  // El backend no manda montos a un Asistente de Unidad
  atrasado: number | null
  pagos: { cobroId: number; pagado: boolean | null }[]
}

export interface Lista {
  cobros: { id: number; motivo: string; monto: number | null }[]
  beneficiarios: Persona[]
  inactivos?: Inactivo[]
}

export interface Patrulla {
  id: number
  nombre: string
  color: Color
  unidadId: number
  unidad: string
  total: number
}

export interface Asistencia {
  unidadId: number
  reuniones: { fecha: string; huboActividad: boolean }[]
  beneficiarios: { id: number; nombre: string; marcas: { fecha: string; marca: Marca }[]; total: number; porcentaje: number | null }[]
}

export interface Atrasado {
  beneficiarioId: number
  nombre: string
  unidad: string
  total: number
  deudas: Deuda[]
}

export const cuantos = (n: number, cosa: string) => `${n} ${cosa}${n === 1 ? '' : 's'}`

export const deUnidad = (rol: string) => rol === 'ROLE_RESPONSABLE_UNIDAD' || rol === 'ROLE_ASISTENTE_UNIDAD'
export const deGrupo = (rol: string) => rol === 'ROLE_RESPONSABLE_GRUPO' || rol === 'ROLE_ASISTENTE_GRUPO'
export const veAtrasados = (rol: string) => rol === 'ROLE_RESPONSABLE_UNIDAD' || deGrupo(rol)
export const esDirigente = (rol?: string) => !!rol && (deUnidad(rol) || deGrupo(rol))

// Fondo en claro y en oscuro
const colores: Record<Color, [string, string]> = {
  VERDE: ['#b6d7a8', '#4c6b3f'],
  AMARILLO: ['#ffe599', '#6d5a1c'],
  ROJO: ['#ea9999', '#7c3b3b'],
  AZUL: ['#c9d7f2', '#3d5180'],
  NARANJO: ['#f3cda5', '#74492a'],
  MORADO: ['#d9c6ee', '#553f7d'],
}
export const nombreColor: Record<Color, string> = { VERDE: 'Verde', AMARILLO: 'Amarillo', ROJO: 'Rojo', AZUL: 'Azul', NARANJO: 'Naranjo', MORADO: 'Morado' }
export const colorPatrulla = (color: Color) => `light-dark(${colores[color][0]}, ${colores[color][1]})`

export const conPatrullas = (unidad: string | null) => unidad === 'Scouts' || unidad === 'Guías'

// Las mismas de Etapas.java; el servidor revisa que sea de la unidad
export const etapas: Record<string, string[]> = {
  Golondrinas: ['Pichón', 'Aprendiz', 'Viajera', 'Guía de Vuelo'],
  Lobatos: ['Lobezno', 'Saltador', 'Diestro', 'Cazador'],
  Guías: ['Alba', 'Amanecer', 'Luz', 'Resplandor'],
  Scouts: ['Cernícalo', 'Halcón', 'Águila', 'Cóndor'],
  Pioneros: ['Sendero', 'Cumbre'],
  Caminantes: ['Fuego', 'Antorcha'],
}
// Aquí se avanza por objetivos, no por edad
export const porObjetivos = (unidad: string) => unidad === 'Pioneros' || unidad === 'Caminantes'

const sumarDias = (iso: string, dias: number) => new Date(Date.parse(iso) + dias * 86_400_000).toISOString().slice(0, 10)
// 0 es domingo y 6 sábado
export const ultimoSabado = (hoy: string) => sumarDias(hoy, -((new Date(hoy).getUTCDay() + 1) % 7))

export function sabados(desde: string, hasta: string) {
  const lista = []
  for (let f = sumarDias(ultimoSabado(desde), 7); f <= hasta; f = sumarDias(f, 7)) lista.push(f)
  return ultimoSabado(desde) === desde ? [desde, ...lista] : lista
}

// La temporada va de abril a marzo
export const temporada = (hoy: string) => Number(hoy.slice(0, 4)) - (Number(hoy.slice(5, 7)) <= 3 ? 1 : 0)

// Las dos hojas de asistencia. Las columnas son los sábados de los meses que dice el nombre
export function periodos(hoy: string) {
  const anio = temporada(hoy)
  return [
    { nombre: 'Mayo a septiembre', desde: `${anio}-04-01`, hasta: `${anio}-09-30`, sabados: sabados(`${anio}-05-01`, `${anio}-09-30`) },
    { nombre: 'Octubre a enero', desde: `${anio}-10-01`, hasta: `${anio + 1}-03-31`, sabados: sabados(`${anio}-10-01`, `${anio + 1}-01-31`) },
  ]
}
export const periodoDe = (hoy: string) => (hoy.slice(5, 7) >= '04' && hoy.slice(5, 7) <= '09' ? 0 : 1)
