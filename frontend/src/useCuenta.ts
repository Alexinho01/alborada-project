import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api, ErrorApi } from './api'
import { borrador, puedeSalir } from './borrador'
import type { Sesion } from './tipos'

export function useCuenta(cambiar: (sesion: Sesion | null) => void) {
  const irA = useNavigate()
  const [error, setError] = useState('')

  async function cambiarRol(rol: string) {
    if (!puedeSalir()) return
    setError('')
    try {
      const sesion = await api<Sesion>('PUT', '/api/sesion/rol', { rol })
      borrador.actual = null
      borrador.sinGuardar = ''
      borrador.familia = null
      cambiar(sesion)
      irA('/')
    } catch (e) {
      setError((e as ErrorApi).message)
    }
  }

  async function salir() {
    if (!puedeSalir()) return
    setError('')
    try {
      await api('DELETE', '/api/sesion')
    } catch (e) {
      // Sin sesión ya estamos fuera; con cualquier otro error la sesión sigue abierta
      if ((e as ErrorApi).status !== 401) return setError((e as ErrorApi).message)
    }
    borrador.actual = null
    borrador.sinGuardar = ''
    borrador.familia = null
    cambiar(null)
    irA('/entrar')
  }

  return { error, setError, cambiarRol, salir }
}
