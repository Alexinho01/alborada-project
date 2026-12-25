// La noticia a medio escribir queda en memoria: aguanta el cambio de ancho y una sesión vencida
export const borrador = {
  actual: null as { clave: string; titulo: string; texto: string; destino: string } | null,
  abierto: false,
  // Hay una lista de asistencia marcada y sin guardar
  marcas: false,
}

export const puedeSalir = () => {
  if (borrador.marcas) return window.confirm('Las marcas sin guardar se van a perder. ¿Salir igual?')
  return !borrador.abierto || !borrador.actual || window.confirm('Lo que escribiste se va a perder. ¿Salir igual?')
}
