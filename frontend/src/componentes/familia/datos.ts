import { rutConPuntos, soloNumeros } from '../../formato'
import { rutValido } from '../../rut'
import type { DatosBeneficiario } from '../dirigente/beneficiario'

// Lo que entrega GET /api/mis-datos
export interface MisDatos {
  nombre: string
  rut: string | null
  correo: string | null
  telefono: string | null
  beneficiarios: {
    id: number
    nombre: string
    rut: string | null
    fechaNacimiento: string | null
    nacionalidad: string | null
    genero: string | null
    nombreSocial: string | null
    direccion: string | null
    completo: boolean
  }[]
}

export interface Hijo extends DatosBeneficiario {
  id: number
  nacionalidad: string
  genero: string
  nombreSocial: string
}

export interface Formulario {
  nombre: string
  rut: string
  celular: string
  correo: string
  hijos: Hijo[]
}

export const formulario = (d: MisDatos, soloIncompletos: boolean): Formulario => ({
  nombre: d.nombre,
  rut: d.rut ? rutConPuntos(d.rut) : '',
  celular: soloNumeros(d.telefono ?? ''),
  correo: d.correo ?? '',
  hijos: d.beneficiarios
    .filter((b) => !soloIncompletos || !b.completo)
    .map((b) => ({
      id: b.id,
      nombre: b.nombre,
      rut: b.rut ? rutConPuntos(b.rut) : '',
      nacimiento: b.fechaNacimiento ?? '',
      nacionalidad: b.nacionalidad ?? '',
      genero: b.genero ?? '',
      nombreSocial: b.nombreSocial ?? '',
      direccion: b.direccion ?? '',
    })),
})

const faltaNombre = (texto: string, vacio: string) => (/\S\s+\S/.test(texto.trim()) ? '' : texto.trim() ? 'Falta el apellido.' : vacio)
const faltaRut = (rut: string, vacio: string) => (rutValido(rut) ? '' : rut.trim() ? 'El RUT no es válido. Revisa el número y el dígito final.' : vacio)

export const problemasMios = ({ nombre, rut, celular, correo }: Formulario) => ({
  nombre: faltaNombre(nombre, 'Escribe tu nombre y apellido.'),
  rut: faltaRut(rut, 'Escribe tu RUT.'),
  celular: celular ? (/^9\d{8}$/.test(celular) ? '' : 'Escribe los 9 números del celular. El primero es un 9.') : correo.trim() ? '' : 'Escribe tu celular o tu correo.',
  correo: !correo.trim() || /^\S+@\S+\.\S+$/.test(correo.trim()) ? '' : 'Escribe el correo completo, por ejemplo nombre@correo.cl',
})

export const problemasHijo = (h: Hijo, hoy: string) => ({
  nombre: faltaNombre(h.nombre, 'Escribe su nombre completo.'),
  rut: faltaRut(h.rut, 'Escribe su RUT.'),
  nacimiento: h.nacimiento && h.nacimiento <= hoy ? '' : 'Elige su fecha de nacimiento.',
  direccion: '',
  nacionalidad: h.nacionalidad.trim() ? '' : 'Escribe su nacionalidad.',
  genero: h.genero.trim() ? '' : 'Escribe su género.',
})

// Con otro celular o correo se pide la contraseña
export const cambioContacto = (antes: Formulario, ahora: Formulario) =>
  antes.celular !== ahora.celular || antes.correo.trim().toLowerCase() !== ahora.correo.trim().toLowerCase()

export const cuerpo = (f: Formulario, contrasena: string | null) => ({
  nombre: f.nombre.trim(),
  rut: f.rut.trim(),
  correo: f.correo.trim() || null,
  telefono: f.celular ? `+56${f.celular}` : null,
  contrasena,
  beneficiarios: f.hijos.map((h) => ({
    id: h.id,
    nombre: h.nombre.trim(),
    rut: h.rut.trim(),
    fechaNacimiento: h.nacimiento,
    nacionalidad: h.nacionalidad.trim(),
    genero: h.genero.trim(),
    nombreSocial: h.nombreSocial.trim() || null,
    direccion: h.direccion.trim() || null,
  })),
})
