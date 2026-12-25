import { rutValido } from '../../rut'

// Los datos que se piden al inscribir y que después se pueden corregir
export interface DatosBeneficiario {
  nombre: string
  rut: string
  nacimiento: string
  direccion: string
}

export const sinDatos: DatosBeneficiario = { nombre: '', rut: '', nacimiento: '', direccion: '' }

export const problemasBeneficiario = (d: DatosBeneficiario, hoy: string) => ({
  nombre: d.nombre.trim() ? '' : 'Escribe el nombre.',
  rut: rutValido(d.rut) ? '' : 'El RUT no es válido. Revisa el número y el dígito final.',
  nacimiento: !d.nacimiento || d.nacimiento > hoy ? 'Elige la fecha de nacimiento.' : '',
  direccion: '',
})

export const cuerpoBeneficiario = (d: DatosBeneficiario) => ({
  nombre: d.nombre.trim(),
  rut: d.rut.trim(),
  fechaNacimiento: d.nacimiento,
  direccion: d.direccion.trim() || null,
})
