import { api } from './api'
import { nombreRol } from './tipos'

export interface Cuenta {
  id: number
  nombre: string
  correo: string | null
  telefono: string | null
  roles: string[]
  unidadId: number | null
  unidad: string | null
  estado: 'ACTIVA' | 'SIN_CONTRASENA' | 'DESACTIVADA'
}

// Sin correo en la cuenta, o sin servidor de correo, llega null
export type EnvioCorreo = 'ENVIADO' | 'FALLO' | null

export interface Enlace {
  enlace: string
  whatsapp: string | null
  correo?: EnvioCorreo
}

export const estados: Record<Cuenta['estado'], { texto: string; clase: string }> = {
  ACTIVA: { texto: 'Activa', clase: 'et ok' },
  SIN_CONTRASENA: { texto: 'Falta crear su contraseña', clase: 'et' },
  DESACTIVADA: { texto: 'Desactivada', clase: 'et debe' },
}

// En el orden en que se ofrecen
export const roles: [string, string][] = [
  ['ROLE_ADMIN', 'Maneja las cuentas y ve todo.'],
  ['ROLE_TESORERO', 'Cobros, pagos, beneficios y planilla.'],
  ['ROLE_RESPONSABLE_GRUPO', 'Ve todas las unidades.'],
  ['ROLE_ASISTENTE_GRUPO', 'Ve todas las unidades.'],
  ['ROLE_RESPONSABLE_UNIDAD', 'Su unidad, con quién debe y cuánto.'],
  ['ROLE_ASISTENTE_UNIDAD', 'Su unidad, sin montos.'],
  ['ROLE_COMITE', 'Solo el calendario. Ingresa actividades de todo el grupo.'],
  ['ROLE_APODERADO', 'Lo ve quien tiene un beneficiario a cargo. Se da al inscribir.'],
]

export const rolesEnPalabras = (lista: string[]) => lista.map((r) => nombreRol[r] ?? r).join(', ')
export const conUnidad = (lista: string[]) => lista.some((r) => r.endsWith('_UNIDAD'))

export const grupos: [string, (c: Cuenta) => boolean][] = [
  ['Dirigentes', (c) => c.roles.some((r) => /_(GRUPO|UNIDAD)$/.test(r))],
  ['Tesorería, comité y administración', (c) => c.roles.some((r) => ['ROLE_TESORERO', 'ROLE_COMITE', 'ROLE_ADMIN'].includes(r))],
  ['Apoderados', (c) => c.roles.includes('ROLE_APODERADO')],
]

export const crearEnlace = (id: number) => api<Enlace>('POST', `/api/usuarios/${id}/enlace`)
