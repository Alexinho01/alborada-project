// Montos en palabras, para confirmar un cobro a todo el grupo
const hasta29 = 'cero un dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciseis diecisiete dieciocho diecinueve veinte veintiun veintidos veintitres veinticuatro veinticinco veintiseis veintisiete veintiocho veintinueve'.split(' ')
const decenas = '- - - treinta cuarenta cincuenta sesenta setenta ochenta noventa'.split(' ')
const centenas = '- ciento doscientos trescientos cuatrocientos quinientos seiscientos setecientos ochocientos novecientos'.split(' ')

function hasta999(n: number): string {
  if (n === 100) return 'cien'
  const resto = n % 100
  const unidad = resto % 10 ? ` y ${hasta29[resto % 10]}` : ''
  const final = !resto ? '' : resto < 30 ? hasta29[resto] : decenas[Math.floor(resto / 10)] + unidad
  return [n >= 100 ? centenas[Math.floor(n / 100)] : '', final].filter(Boolean).join(' ')
}

export function enPalabras(n: number) {
  const millones = Math.floor(n / 1_000_000)
  const miles = Math.floor(n / 1000) % 1000
  const partes = []
  if (millones) partes.push(millones === 1 ? 'un millon' : `${hasta999(millones)} millones`)
  if (miles) partes.push(miles === 1 ? 'mil' : `${hasta999(miles)} mil`)
  if (n % 1000) partes.push(hasta999(n % 1000))
  return partes.join(' ')
}

const limpiar = (texto: string) =>
  texto
    .toLowerCase()
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/\b(de )?pesos\b/g, '')
    .replace(/uno\b/g, 'un')
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/^un mil\b/, 'mil')

export const coincide = (texto: string, monto: number) => limpiar(texto) === enPalabras(monto)

// Para buscar por nombre sin fijarse en tildes ni mayúsculas
export const sinTildes = (texto: string) => texto.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '')
