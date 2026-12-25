import { useState } from 'react'
import { TextInput } from '@astryxdesign/core/TextInput'
import DialogoForma from '../DialogoForma'

interface Props {
  titulo: string
  texto?: string
  // El que hay que escribir para confirmar
  nombre: string
  accion: string
  enviar: () => Promise<unknown>
  cerrar: () => void
}

const igualar = (texto: string) => texto.trim().replace(/\s+/g, ' ').toLocaleLowerCase('es')

export default function DialogoNombre({ titulo, texto, nombre, accion, enviar, cerrar }: Props) {
  const [escrito, setEscrito] = useState('')
  const [revisado, setRevisado] = useState(false)
  const coincide = igualar(escrito) === igualar(nombre)

  return (
    <DialogoForma
      titulo={titulo}
      accion={accion}
      cerrar={cerrar}
      enviar={() => {
        setRevisado(true)
        return coincide && enviar()
      }}
    >
      {texto && <p>{texto}</p>}
      <p>
        Para confirmar, escribe el nombre completo: <b>{nombre}</b>
      </p>
      <TextInput label="Nombre" value={escrito} onChange={setEscrito} hasAutoFocus autoComplete="off" status={revisado && !coincide ? { type: 'error', message: 'El nombre no coincide.' } : undefined} />
    </DialogoForma>
  )
}
