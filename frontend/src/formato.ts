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
