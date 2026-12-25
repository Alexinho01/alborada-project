import { useRef, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import { TextInput } from '@astryxdesign/core/TextInput'
import type { ErrorApi } from '../../api'

interface Props {
  titulo: string
  texto: string
  accion: string
  enviar: (motivo: string) => Promise<unknown>
  cerrar: () => void
  maximo?: number
}

// Confirmar una acción delicada escribiendo el motivo
export default function DialogoMotivo({ titulo, texto, accion, enviar, cerrar, maximo = 500 }: Props) {
  const [motivo, setMotivo] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)
  const problema = !motivo.trim() ? 'Escribe el motivo.' : motivo.trim().length > maximo ? `El motivo puede tener hasta ${maximo} letras.` : ''

  async function confirmar(evento: React.FormEvent) {
    evento.preventDefault()
    setRevisado(true)
    setError('')
    if (problema || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      await enviar(motivo.trim())
      cerrar()
    } catch (e) {
      setError((e as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <Dialog isOpen onOpenChange={(abierto) => !abierto && cerrar()} purpose="form" width={440} aria-label={titulo}>
      <form className="dialogo" onSubmit={confirmar} noValidate>
        <h2>{titulo}</h2>
        <p>{texto}</p>
        <TextInput label="Motivo" value={motivo} onChange={setMotivo} hasAutoFocus status={revisado && problema ? { type: 'error', message: problema } : undefined} />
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
