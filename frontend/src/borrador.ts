// La noticia a medio escribir queda en memoria: aguanta el cambio de ancho y una sesión vencida
export const borrador = {
  actual: null as { clave: string; titulo: string; texto: string; destino: string } | null,
  abierto: false,
  // Lo que se perdería al salir de otro formulario (lista marcada, inscripción a medias)
  sinGuardar: '',
}

export const puedeSalir = () => {
  if (borrador.sinGuardar) return window.confirm(`${borrador.sinGuardar} ¿Salir igual?`)
  return !borrador.abierto || !borrador.actual || window.confirm('Lo que escribiste se va a perder. ¿Salir igual?')
}
