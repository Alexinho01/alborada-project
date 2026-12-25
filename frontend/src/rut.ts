// El mismo módulo 11 que revisa el servidor
export function rutValido(rut: string) {
  const limpio = rut.replace(/[.\s-]/g, '').toUpperCase()
  if (!/^0*[1-9]\d{6,7}[\dK]$/.test(limpio)) return false
  const cuerpo = limpio.slice(0, -1).replace(/^0+/, '')
  const suma = [...cuerpo].reverse().reduce((total, d, i) => total + Number(d) * ((i % 6) + 2), 0)
  return limpio.endsWith('0K987654321'[suma % 11])
}
