export interface Sesion {
  id: number
  nombre: string
  correo: string | null
  telefono: string | null
  rol: string
  roles: string[]
  unidad: string | null
  // El apoderado no puede usar la app hasta completarlos
  faltanDatos?: boolean
}

export interface Beneficiario {
  id: number
  nombre: string
  unidad: string
  activo: boolean
  // Para un inactivo: en receso o retirado, y desde cuándo
  situacion?: 'PARTICIPA' | 'RECESO' | 'RETIRO' | 'INACTIVO'
  desde?: string | null
  credencialPagada: boolean
  // El backend no la manda a un Asistente de Unidad
  deudaPendiente: number | null
}

export interface Deuda {
  id: number
  tipo: 'REGISTRO' | 'CUOTA_MENSUAL' | 'BENEFICIOS'
  motivo: string
  mes: string | null
  monto: number
  // Lo pagado de a poco en un campamento
  abonado?: number
  campamentoId?: number | null
  estado: 'PENDIENTE' | 'PAGADO' | 'ANULADA' | 'VENCIDA' | 'PERDONADA'
  vence: string
  atrasada: boolean
  fechaPago: string | null
}

export const nombreRol: Record<string, string> = {
  ROLE_ADMIN: 'Administrador',
  ROLE_TESORERO: 'Tesorero',
  ROLE_RESPONSABLE_GRUPO: 'Responsable de Grupo',
  ROLE_ASISTENTE_GRUPO: 'Asistente de Grupo',
  ROLE_RESPONSABLE_UNIDAD: 'Responsable de Unidad',
  ROLE_ASISTENTE_UNIDAD: 'Asistente de Unidad',
  ROLE_APODERADO: 'Apoderado',
  ROLE_COMITE: 'Comité de apoderados',
}

export interface Noticia {
  id: number
  titulo: string
  texto: string
  // Sin unidad es para todo el grupo
  unidad: string | null
  autor: string
  fecha: string
  puedeCorregir: boolean
  puedeQuitar: boolean
}
