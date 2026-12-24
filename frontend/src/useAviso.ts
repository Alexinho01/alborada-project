import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'

// El aviso que deja la pantalla anterior; no vuelve a salir al recargar
export function useAviso() {
  const { pathname, search, state } = useLocation()
  const irA = useNavigate()
  const [aviso, setAviso] = useState('')

  useEffect(() => {
    if (!state?.aviso) return
    setAviso(state.aviso)
    irA(pathname + search, { replace: true })
  }, [state, pathname, search, irA])

  return [aviso, setAviso] as const
}
