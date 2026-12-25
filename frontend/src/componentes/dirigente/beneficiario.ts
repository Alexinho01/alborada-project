import { rutValido } from '../../rut'

// Los datos de un beneficiario que se corrigen en su ficha
export interface DatosBeneficiario {
  nombre: string
  rut: string
  nacimiento: string
  direccion: string
}

// RUT y fecha pueden quedar vacíos solo si todavía no los tiene
export const problemasBeneficiario = (d: DatosBeneficiario, hoy: string, tenia: { rut: boolean; nacimiento: boolean }) => ({
  nombre: d.nombre.trim() ? '' : 'Escribe el nombre.',
  rut: (!d.rut.trim() && !tenia.rut) || rutValido(d.rut) ? '' : 'El RUT no es válido. Revisa el número y el dígito final.',
  nacimiento: (!d.nacimiento && !tenia.nacimiento) || (d.nacimiento && d.nacimiento <= hoy) ? '' : 'Elige la fecha de nacimiento.',
  direccion: '',
})

export const cuerpoBeneficiario = (d: DatosBeneficiario) => ({
  nombre: d.nombre.trim(),
  rut: d.rut.trim() || null,
  fechaNacimiento: d.nacimiento || null,
  direccion: d.direccion.trim() || null,
})
