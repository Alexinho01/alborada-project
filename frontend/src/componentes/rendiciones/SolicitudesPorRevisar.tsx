import { useState } from 'react'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { monto } from '../../formato'
import type { Solicitud } from '../../solicitudes'
import { useCarga } from '../../useCarga'
import DialogoMotivo from '../tesorero/DialogoMotivo'
import { Fallo } from '../Estados'
import LogoUnidad from '../LogoUnidad'

export default function SolicitudesPorRevisar({ respondida }: { respondida: () => void }) {
  const { datos, error, reintentar } = useCarga<Solicitud[]>('/api/solicitudes')
  const [aceptando, setAceptando] = useState<Solicitud>()
  const [rechazando, setRechazando] = useState<Solicitud>()
  const [aviso, setAviso] = useState('')
  const [falla, setFalla] = useState('')
  const [enviando, setEnviando] = useState(false)
  const porRevisar = datos?.filter((s) => s.estado === 'POR_REVISAR') ?? []

  const listo = (texto: string) => {
    setAviso(texto)
    reintentar()
    respondida()
  }

  async function aceptar(s: Solicitud) {
    setAceptando(undefined)
    setFalla('')
    setEnviando(true)
    try {
      // Se recalcula al aceptar: se avisa lo que salió de verdad
      const { aporte } = await api<Solicitud>('PUT', `/api/solicitudes/${s.id}/respuesta`, { aceptar: true })
      listo(aporte ? `Solicitud aceptada. Salieron ${monto(aporte)} del dinero del grupo.` : 'Solicitud aceptada. No salió dinero del grupo.')
    } catch (e) {
      setFalla((e as ErrorApi).message)
      // Puede que otra persona ya la haya respondido
      reintentar()
    }
    setEnviando(false)
  }

  if (!error && !porRevisar.length && !aviso && !falla) return null
  return (
    <section className="pendientes">
      <div className="cab">
        <h2>Solicitudes para gastar más</h2>
      </div>
      <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
      {falla && (
        <div role="alert" className="falla-solicitud">
          <Banner status="error" title={falla} />
        </div>
      )}
      {error ? (
        <div className="caja">
          <Fallo mensaje={error} reintentar={reintentar} />
        </div>
      ) : (
        !!porRevisar.length && (
          <div className="caja">
            {porRevisar.map((s) => (
              <div className="compra" key={s.id}>
                <div className="t">
                  <b>{s.motivo}</b>
                  <span className="s">
                    <LogoUnidad unidad={s.unidad} />
                    {s.unidad}, {s.pedidaPor}
                  </span>
                  <span>
                    Pide <b>{monto(s.monto)}</b>. La unidad tiene {monto(s.tiene ?? 0)}
                    {!!s.comprado && ` y lleva ${monto(s.comprado)} comprados sin devolver`}. {s.falta ? <>Le faltan <b>{monto(s.falta)}</b>.</> : 'Le alcanza.'}
                  </span>
                </div>
                <div className="acc">
                  <Button variant="primary" label={`Aceptar la solicitud de ${s.unidad}`} isDisabled={enviando} onClick={() => setAceptando(s)}>
                    Aceptar
                  </Button>
                  <Button className="borde" label={`Rechazar la solicitud de ${s.unidad}`} isDisabled={enviando} onClick={() => setRechazando(s)}>
                    Rechazar
                  </Button>
                </div>
              </div>
            ))}
          </div>
        )
      )}
      <AlertDialog
        isOpen={!!aceptando}
        onOpenChange={(abierto) => !abierto && setAceptando(undefined)}
        title={`¿Aceptar la solicitud de ${aceptando?.unidad}?`}
        description={aceptando?.falta ? `Salen ${monto(aceptando.falta)} del dinero del grupo.` : 'A la unidad le alcanza: no sale dinero del grupo.'}
        cancelLabel="Cancelar"
        actionLabel="Aceptar"
        actionVariant="primary"
        onAction={() => aceptando && aceptar(aceptando)}
      />
      {rechazando && (
        <DialogoMotivo
          titulo="¿Rechazar esta solicitud?"
          texto={`${rechazando.motivo}, ${monto(rechazando.monto)}. La unidad verá el motivo.`}
          accion="Rechazar"
          maximo={300}
          enviar={(motivo) => api('PUT', `/api/solicitudes/${rechazando.id}/respuesta`, { aceptar: false, motivo }).then(() => listo('Solicitud rechazada.'))}
          cerrar={() => setRechazando(undefined)}
        />
      )}
    </section>
  )
}
