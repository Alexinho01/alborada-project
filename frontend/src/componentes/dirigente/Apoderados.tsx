import { useState } from 'react'
import { useNavigate } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'

interface Persona {
  id: number
  nombre: string
}

// Los cambian solo los dirigentes de la unidad; el servidor lo revisa
export default function Apoderados({ id, nombre, edita }: { id: number; nombre: string; edita: boolean }) {
  const irA = useNavigate()
  const { datos, error, reintentar } = useCarga<{ apoderados: Persona[] }>(`/api/beneficiarios/${id}`)
  const [quitando, setQuitando] = useState<Persona>()
  const [enviando, setEnviando] = useState(false)
  const [aviso, setAviso] = useState('')
  const [fallo, setFallo] = useState('')

  async function quitar(a: Persona) {
    setEnviando(true)
    setAviso('')
    setFallo('')
    try {
      await api('DELETE', `/api/beneficiarios/${id}/apoderados/${a.id}`)
      setAviso('Apoderado quitado.')
    } catch (e) {
      setFallo((e as ErrorApi).message)
    }
    reintentar()
    setEnviando(false)
    setQuitando(undefined)
  }

  return (
    <section className="caja">
      <h2>Apoderados</h2>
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
        <>
          {!datos.apoderados.length && <p>No tiene apoderados.</p>}
          {datos.apoderados.map((a) => (
            <div key={a.id} className="li">
              <b>{a.nombre}</b>
              {edita && datos.apoderados.length > 1 && (
                <button type="button" className="lk" aria-label={`Quitar a ${a.nombre}`} onClick={() => setQuitando(a)}>Quitar</button>
              )}
            </div>
          ))}
          {!edita ? (
            <p className="s">Los cambia un dirigente de su unidad.</p>
          ) : datos.apoderados.length < 2 ? (
            <Button className="borde" label="Agregar segundo apoderado" onClick={() => irA(`/beneficiarios/${id}/apoderado`)} />
          ) : (
            <p className="s">Pueden ser hasta dos, con los mismos permisos.</p>
          )}
        </>
      )}
      <AlertDialog
        isOpen={!!quitando}
        onOpenChange={(abierto) => !abierto && setQuitando(undefined)}
        title={`¿Quitar a ${quitando?.nombre}?`}
        description={`Dejará de ver a ${nombre}. Su cuenta sigue activa.`}
        cancelLabel="Cancelar"
        actionLabel="Quitar apoderado"
        isActionLoading={enviando}
        onAction={() => quitando && !enviando && quitar(quitando)}
      />
    </section>
  )
}
