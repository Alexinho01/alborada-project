// La noticia a medio escribir queda en memoria: aguanta el cambio de ancho y una sesión vencida
export const borrador = {
  actual: null as { clave: string; titulo: string; texto: string; destino: string } | null,
  abierto: false,
}

export const puedeSalir = () => !borrador.abierto || !borrador.actual || window.confirm('Lo que escribiste se va a perder. ¿Salir igual?')
