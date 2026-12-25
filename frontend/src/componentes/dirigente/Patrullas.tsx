import { useState } from 'react'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { colorPatrulla, nombreColor, type Color, type Patrulla } from '../../dirigentes'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'

const colores = Object.entries(nombreColor).map(([value, label]) => ({ value, label }))

interface PropsFila {
  patrulla?: Patrulla
  guardar: (nombre: string, color: Color) => Promise<boolean>
  quitar?: () => void
}

// Sin patrulla es la fila para agregar una
function Fila({ patrulla, guardar, quitar }: PropsFila) {
  const [nombre, setNombre] = useState(patrulla?.nombre ?? '')
  const [color, setColor] = useState<Color>(patrulla?.color ?? 'VERDE')
  const [vacio, setVacio] = useState(false)
  const [enviando, setEnviando] = useState(false)

  async function enviar(e: React.FormEvent) {
    e.preventDefault()
    setVacio(!nombre.trim())
    if (!nombre.trim() || enviando) return
    setEnviando(true)
    if ((await guardar(nombre.trim(), color)) && !patrulla) setNombre('')
    setEnviando(false)
  }

  return (
    <form className="patrulla-fila" onSubmit={enviar} noValidate>
      <TextInput
        label={patrulla ? `Nombre de ${patrulla.nombre}` : 'Patrulla nueva'}
        value={nombre}
        onChange={setNombre}
        status={vacio ? { type: 'error', message: 'Escribe el nombre.' } : undefined}
      />
      <Selector label="Color" value={color} onChange={(v) => setColor(v as Color)} options={colores} />
      <i style={{ width: 14, height: 36, borderRadius: 4, background: colorPatrulla(color) }} aria-hidden />
      <Button type="submit" label={patrulla ? `Guardar ${patrulla.nombre}` : 'Agregar'} isLoading={enviando}>
        {patrulla ? 'Guardar' : 'Agregar'}
      </Button>
      {quitar && (
        <Button variant="ghost" label={`Quitar ${patrulla?.nombre}`} onClick={quitar}>
          Quitar
        </Button>
      )}
    </form>
  )
}

export default function Patrullas({ cerrar }: { cerrar: () => void }) {
  const { datos, error, reintentar } = useCarga<Patrulla[]>('/api/patrullas')
  const [fallo, setFallo] = useState('')
  const [aviso, setAviso] = useState('')
  const [quitando, setQuitando] = useState<Patrulla>()

  async function hacer(metodo: string, ruta: string, texto: string, cuerpo?: unknown) {
    setFallo('')
    setAviso('')
    try {
      await api(metodo, ruta, cuerpo)
      setAviso(texto)
      return true
    } catch (e) {
      setFallo((e as ErrorApi).message)
      return false
    } finally {
      reintentar()
    }
  }

  return (
    <>
      <Dialog isOpen onOpenChange={(abierto) => !abierto && cerrar()} purpose="form" width={520} maxHeight="90vh" aria-label="Administrar patrullas">
        <div className="dialogo">
          <h2>Administrar patrullas</h2>
          <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
          {fallo && (
            <div role="alert">
              <Banner status="error" title={fallo} />
            </div>
          )}
          {error ? (
            <Fallo mensaje={error} reintentar={reintentar} />
          ) : !datos ? (
            <Cargando />
          ) : (
            <div>
              {datos.map((p) => (
                <Fila
                  key={p.id}
                  patrulla={p}
                  guardar={(nombre, color) => hacer('PUT', `/api/patrullas/${p.id}`, 'Patrulla corregida.', { nombre, color })}
                  quitar={() => setQuitando(p)}
                />
              ))}
              <Fila guardar={(nombre, color) => hacer('POST', '/api/patrullas', 'Patrulla agregada.', { nombre, color })} />
            </div>
          )}
          <div className="acc">
            <Button variant="ghost" label="Cerrar" onClick={cerrar} />
          </div>
        </div>
      </Dialog>
      <AlertDialog
        isOpen={!!quitando}
        onOpenChange={(abierto) => !abierto && setQuitando(undefined)}
        title={`¿Quitar la patrulla ${quitando?.nombre}?`}
        description="Solo se puede quitar una patrulla sin integrantes."
        cancelLabel="Cancelar"
        actionLabel="Quitar patrulla"
        onAction={() => {
          if (quitando) hacer('DELETE', `/api/patrullas/${quitando.id}`, 'Patrulla quitada.')
          setQuitando(undefined)
        }}
      />
    </>
  )
}
