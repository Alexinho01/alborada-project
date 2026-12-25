import type { EnvioCorreo } from '../../cuentas'

// Los datos del apoderado, al inscribir o al agregar el segundo
export interface DatosApoderado {
  nombre: string
  correo: string
  telefono: string
}

export const sinApoderado: DatosApoderado = { nombre: '', correo: '', telefono: '' }

export interface Apoderado {
  id: number
  nombre: string
  cuentaNueva: boolean
  // Solo para cuentas nuevas. No se guarda en ninguna parte
  enlace: string | null
  whatsapp: string | null
  correo?: EnvioCorreo
  aviso: string | null
}

// Las mismas reglas del servidor, para avisar antes de enviar
export function problemasApoderado({ nombre, correo, telefono }: DatosApoderado) {
  const sinContacto = !correo.trim() && !telefono.trim()
  return {
    nombre: nombre.trim() ? '' : 'Escribe el nombre.',
    correo: sinContacto ? 'Escribe el correo o el teléfono.' : correo.trim() && !/^\S+@\S+\.\S+$/.test(correo.trim()) ? 'Revisa el correo.' : '',
    telefono: telefono.trim() && !/^(\+?56)?9\d{8}$/.test(telefono.replace(/[\s()-]/g, '')) ? 'Son 9 dígitos y empieza con 9.' : '',
  }
}

export const cuerpoApoderado = ({ nombre, correo, telefono }: DatosApoderado) => ({
  nombre: nombre.trim(),
  correo: correo.trim() || null,
  telefono: telefono.trim() || null,
})
