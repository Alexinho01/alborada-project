import { useEffect, useState } from 'react'
import { api, ErrorApi } from './api'

export function useCarga<T>(ruta: string) {
  const [datos, setDatos] = useState<T>()
  const [error, setError] = useState('')
  const [intento, setIntento] = useState(0)

  useEffect(() => {
    let vigente = true
    setError('')
    api<T>('GET', ruta)
      .then((d) => vigente && setDatos(d))
      .catch((e: ErrorApi) => vigente && setError(e.message))
    return () => {
      vigente = false
    }
  }, [ruta, intento])

  return { datos, error, reintentar: () => setIntento((n) => n + 1) }
}
