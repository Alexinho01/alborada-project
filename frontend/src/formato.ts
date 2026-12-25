const dinero = new Intl.NumberFormat('es-CL', { style: 'currency', currency: 'CLP' })
// En UTC de ida y vuelta, para que la fecha no se corra de día
const dia = new Intl.DateTimeFormat('es-CL', { dateStyle: 'long', timeZone: 'UTC' })
const corta = new Intl.DateTimeFormat('es-CL', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' })
const soloMes = new Intl.DateTimeFormat('es-CL', { month: 'long', timeZone: 'UTC' })
const mesLargo = new Intl.DateTimeFormat('es-CL', { month: 'long', year: 'numeric', timeZone: 'UTC' })

export const monto = (valor: number) => dinero.format(valor)
// Sirve para "2027-01-15" y para "2027-01-15T10:30:00"
export const fecha = (iso: string) => dia.format(new Date(iso.slice(0, 10)))
export const mes = (anioMes: string) => mesLargo.format(new Date(anioMes + '-01'))
export const fechaCorta = (iso: string) => corta.format(new Date(iso.slice(0, 10)))
export const mesSolo = (anioMes: string) => soloMes.format(new Date(anioMes + '-01'))
// "sept." queda en "sep", para que las cinco cuotas quepan en el celular
export const mesCorto = (anioMes: string) => mesSolo(anioMes).slice(0, 3)
// "3 de diciembre"; con el año solo si no es el actual
export const fechaBreve = (iso: string, anioActual: string) =>
  iso.startsWith(anioActual) ? `${Number(iso.slice(8, 10))} de ${mesSolo(iso.slice(0, 7))}` : fecha(iso)

const diaEnChile = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Santiago' })
// "2026-12-24"
export const hoyEnChile = () => diaEnChile.format(new Date())

export const diasDesde = (iso: string) => Math.round((Date.parse(hoyEnChile()) - Date.parse(iso.slice(0, 10))) / 86_400_000)
// "hoy", "ayer", "hace 5 días"; pasada una semana, la fecha
export function hace(iso: string) {
  const dias = diasDesde(iso)
  if (dias <= 0) return 'hoy'
  if (dias === 1) return 'ayer'
  return dias <= 7 ? `hace ${dias} días` : fecha(iso)
}

// El servidor lo guarda sin puntos: "12345678-5"
export const rutConPuntos = (rut: string) => rut.replace(/^\d+/, (n) => Number(n).toLocaleString('es-CL'))
// "+56912345678" queda en "+56 9 1234 5678"
export const celular = (telefono: string) => telefono.replace(/^(\+56)(9)(\d{4})(\d{4})$/, '$1 $2 $3 $4')
// "24-09-13"
export const diaMesAnio = (iso: string) => `${iso.slice(8, 10)}-${iso.slice(5, 7)}-${iso.slice(2, 4)}`
// Solo los 9 números de un celular: el +56 va puesto aparte
export const soloNumeros = (texto: string) => texto.replace(/\D/g, '').replace(/^56(?=9)/, '').slice(0, 9)
