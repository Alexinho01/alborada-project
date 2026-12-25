export class ErrorApi extends Error {
  status: number
  constructor(status: number, mensaje: string) {
    super(mensaje)
    this.status = status
  }
}

// Qué hacer si la sesión se venció mientras se usaba la app
let alVencer = () => {}
export function cuandoVenzaLaSesion(accion: () => void) {
  alVencer = accion
}

// El servidor bloquea al apoderado si le inscriben a alguien mientras usa la app
let alFaltarDatos = () => {}
export function cuandoFaltenDatos(accion: () => void) {
  alFaltarDatos = accion
}

function mensajeGeneral(status: number) {
  if (status === 401) return 'Tu sesión terminó. Vuelve a entrar.'
  if (status === 403) return 'No tienes permiso para hacer esto. Recarga la página y, si sigue igual, avisa al administrador.'
  if (status === 413) return 'La boleta pesa demasiado. El máximo es 5 MB.'
  if (status >= 500) return 'El sistema no está respondiendo. Espera un momento y vuelve a intentar.'
  return 'No pudimos completar lo que pediste. Recarga la página y vuelve a intentar.'
}

async function pedir(metodo: string, ruta: string, cuerpo?: unknown) {
  const headers: Record<string, string> = {}
  // Con archivos, el navegador pone su propio Content-Type
  const conArchivos = cuerpo instanceof FormData
  if (cuerpo !== undefined && !conArchivos) headers['Content-Type'] = 'application/json'
  if (metodo !== 'GET') {
    const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1]
    if (token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token)
  }

  let respuesta: Response
  try {
    respuesta = await fetch(ruta, { method: metodo, headers, body: conArchivos ? cuerpo : cuerpo === undefined ? undefined : JSON.stringify(cuerpo) })
  } catch {
    throw new ErrorApi(0, 'No pudimos conectarnos. Revisa tu internet y vuelve a intentar.')
  }

  if (!respuesta.ok) {
    // Entrar y ver la sesión manejan su propio 401
    if (respuesta.status === 401 && ruta !== '/api/sesion') alVencer()
    const error = await respuesta.json().catch(() => null)
    // Los detalles que pone Spring por su cuenta vienen en inglés
    const detalle: string | undefined = /^(Invalid|Failed)\b/.test(error?.detail) ? undefined : error?.detail
    if (respuesta.status === 403 && detalle === 'Completa tus datos para seguir') alFaltarDatos()
    throw new ErrorApi(respuesta.status, detalle ?? mensajeGeneral(respuesta.status))
  }

  return respuesta
}

export const pedirArchivo = async (ruta: string) => (await pedir('GET', ruta)).blob()

export async function api<T = void>(metodo: string, ruta: string, cuerpo?: unknown): Promise<T> {
  const texto = await (await pedir(metodo, ruta, cuerpo)).text()
  return (texto ? JSON.parse(texto) : undefined) as T
}
