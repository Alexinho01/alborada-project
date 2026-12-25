import { useEffect, useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import { pedirArchivo, type ErrorApi } from '../../api'
import { Boleta } from '../Iconos'
import { Cargando, Fallo } from '../Estados'

// La dirección del blob se libera al cerrar
function Archivo({ id, que }: { id: number; que: string }) {
  const [archivo, setArchivo] = useState<{ url: string; foto: boolean }>()
  const [error, setError] = useState('')
  const [intento, setIntento] = useState(0)

  useEffect(() => {
    let url = ''
    let vigente = true
    setError('')
    pedirArchivo(`/api/boletas/${id}`).then(
      (blob) => {
        if (!vigente) return
        url = URL.createObjectURL(blob)
        setArchivo({ url, foto: blob.type.startsWith('image/') })
      },
      (e: ErrorApi) => vigente && setError(e.message),
    )
    return () => {
      vigente = false
      if (url) URL.revokeObjectURL(url)
    }
  }, [id, intento])

  if (error) return <Fallo mensaje={error} reintentar={() => setIntento((n) => n + 1)} />
  if (!archivo) return <Cargando />
  if (archivo.foto) return <img className="foto-boleta" src={archivo.url} alt={`Boleta de ${que}`} />
  return (
    <>
      <p>La boleta es un PDF.</p>
      <div className="acc">
        <Button className="borde" label="Abrir PDF" href={archivo.url} target="_blank" />
        <a className="lk" href={archivo.url} download={`boleta-${id}.pdf`}>
          Descargar
        </a>
      </div>
    </>
  )
}

export default function VerBoleta({ id, que }: { id: number; que: string }) {
  const [abierta, setAbierta] = useState(false)
  return (
    <>
      <button type="button" className="comp" aria-label={`Ver la boleta de ${que}`} onClick={() => setAbierta(true)}>
        <Boleta aria-hidden />
        Boleta
      </button>
      {abierta && (
        <Dialog isOpen onOpenChange={(si) => setAbierta(si)} width={560} maxHeight="90vh" aria-label={`Boleta de ${que}`}>
          <div className="dialogo">
            <h2>Boleta: {que}</h2>
            <Archivo id={id} que={que} />
            <div className="acc">
              <Button variant="ghost" label="Cerrar" onClick={() => setAbierta(false)} />
            </div>
          </div>
        </Dialog>
      )}
    </>
  )
}
