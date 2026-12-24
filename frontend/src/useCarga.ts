import { useEffect, useState } from 'react'
import { api, ErrorApi } from './api'

// pedir: una ruta, o una función definida fuera del componente
export function useCarga<T>(pedir: string | (() => Promise<T>)) {
  const [datos, setDatos] = useState<T>()
  const [error, setError] = useState('')
  const [intento, setIntento] = useState(0)

  useEffect(() => {
    let vigente = true
    setError('')
    ;(typeof pedir === 'string' ? api<T>('GET', pedir) : pedir())
      .then((d) => vigente && setDatos(d))
      .catch((e: ErrorApi) => vigente && setError(e.message))
    return () => {
      vigente = false
    }
  }, [pedir, intento])

  return { datos, error, reintentar: () => setIntento((n) => n + 1) }
}
