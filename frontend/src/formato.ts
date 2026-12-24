const dinero = new Intl.NumberFormat('es-CL', { style: 'currency', currency: 'CLP' })
// En UTC de ida y vuelta, para que la fecha no se corra de día
const dia = new Intl.DateTimeFormat('es-CL', { dateStyle: 'long', timeZone: 'UTC' })
const mesLargo = new Intl.DateTimeFormat('es-CL', { month: 'long', year: 'numeric', timeZone: 'UTC' })

export const monto = (valor: number) => dinero.format(valor)
// Sirve para "2027-01-15" y para "2027-01-15T10:30:00"
export const fecha = (iso: string) => dia.format(new Date(iso.slice(0, 10)))
export const mes = (anioMes: string) => mesLargo.format(new Date(anioMes + '-01'))
