import { useEffect } from 'react'
import { useBlocker } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { borrador } from '../borrador'

interface Props {
  hay: boolean
  // Qué se pierde
  aviso: string
  seguir: string
  alSalir?: () => void
}

// Pregunta antes de salir de un formulario con cosas sin guardar
export default function SinGuardar({ hay, aviso, seguir, alSalir }: Props) {
  borrador.sinGuardar = hay ? aviso : ''
  const salida = useBlocker(({ currentLocation, nextLocation }) => !!borrador.sinGuardar && currentLocation.pathname !== nextLocation.pathname && nextLocation.pathname !== '/entrar')

  // Si la pantalla se vuelve a armar, la limpieza de la anterior corre después del primer dibujo
  useEffect(() => {
    borrador.sinGuardar = hay ? aviso : ''
  })

  useEffect(() => {
    const avisar = (e: BeforeUnloadEvent) => borrador.sinGuardar && e.preventDefault()
    addEventListener('beforeunload', avisar)
    return () => {
      removeEventListener('beforeunload', avisar)
      borrador.sinGuardar = ''
    }
  }, [])

  return (
    <AlertDialog
      isOpen={salida.state === 'blocked'}
      onOpenChange={(abierto) => !abierto && salida.reset?.()}
      title="¿Salir sin guardar?"
      description={aviso}
      cancelLabel={seguir}
      actionLabel="Salir sin guardar"
      onAction={() => {
        borrador.sinGuardar = ''
        alSalir?.()
        salida.proceed?.()
      }}
    />
  )
}
