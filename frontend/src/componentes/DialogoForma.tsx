import { useRef, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import type { ErrorApi } from '../api'

interface Props {
  titulo: string
  // Si devuelve false, el diálogo sigue abierto y no se envía
  enviar: () => Promise<unknown> | false
  cerrar: () => void
  children: React.ReactNode
  accion?: string
}

export default function DialogoForma({ titulo, enviar, cerrar, children, accion = 'Guardar' }: Props) {
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  async function guardar(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (enCurso.current) return
    const envio = enviar()
    if (!envio) return
    enCurso.current = true
    setEnviando(true)
    try {
      await envio
      cerrar()
    } catch (err) {
      setError((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <Dialog isOpen onOpenChange={(abierto) => !abierto && cerrar()} purpose="form" width={440} aria-label={titulo}>
      <form className="dialogo" onSubmit={guardar} noValidate>
        <h2>{titulo}</h2>
        {children}
        {error && (
          <div role="alert">
            <Banner status="error" title={error} />
          </div>
        )}
        <div className="acc">
          <Button type="submit" variant="primary" label={accion} isLoading={enviando} />
          <Button variant="ghost" label="Cancelar" onClick={cerrar} />
        </div>
      </form>
    </Dialog>
  )
}
