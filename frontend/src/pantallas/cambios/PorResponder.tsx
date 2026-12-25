import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { dia, mesDesdeElQueSeCobra, queEs, type PorResponder as Pedido } from '../../cambios'
import DialogoNombre from '../../componentes/cambios/DialogoNombre'
import Dibujo from '../../componentes/cambios/Dibujos'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import Tope from '../../componentes/Tope'
import { deUnidad } from '../../dirigentes'
import { monto } from '../../formato'
import type { Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../cambios.css'

function queCambia(c: Pedido) {
  if (c.tipo === 'VUELTA') return c.desde ? `Se le cobran cuotas desde ${mesDesdeElQueSeCobra(c.desde)} (*).` : ''
  const cuotas = c.cuotas ? `Se ${c.cuotas === 1 ? 'perdona 1 cuota' : `perdonan ${c.cuotas} cuotas`}: ${monto(c.monto ?? 0)} (*).` : 'No debe cuotas.'
  return c.tipo === 'RETIRO' && c.saldo ? `${cuotas} Su saldo de ${monto(c.saldo)} pasa al grupo.` : cuotas
}

export default function PorResponder({ sesion }: { sesion: Sesion }) {
  const { datos, error, reintentar } = useCarga<Pedido[]>('/api/cambios')
  const [aviso, setAviso] = useState('')
  const [fallo, setFallo] = useState('')
  const [enviando, setEnviando] = useState<number>()
  const [confirmando, setConfirmando] = useState<Pedido>()
  const [rechazando, setRechazando] = useState<Pedido>()
  const lista = datos?.filter((c) => c.puedeResponder) ?? []
  const salidas = lista.filter((c) => c.tipo !== 'UNIDAD')
  const llegan = lista.filter((c) => c.tipo === 'UNIDAD')
  const conPlata = sesion.rol === 'ROLE_TESORERO' || sesion.rol === 'ROLE_ADMIN'
  const propia = deUnidad(sesion.rol) ? sesion.unidad : null

  const responder = (c: Pedido, aceptar: boolean, respuesta: string | null) => api('PUT', `/api/cambios/${c.id}/respuesta`, { aceptar, respuesta })

  function listo(texto: string) {
    setFallo('')
    setAviso(texto)
    reintentar()
  }

  async function recibir(c: Pedido) {
    setFallo('')
    setEnviando(c.id)
    try {
      await responder(c, true, null)
      listo(`${c.nombre} ya está en ${c.unidadNueva}. Falta ponerle su etapa en la ficha.`)
    } catch (e) {
      setFallo((e as ErrorApi).message)
      reintentar()
    }
    setEnviando(undefined)
  }

  return (
    <>
      <Tope titulo={propia ?? 'Personas'} pestana="Pedidos" aviso={aviso} />
      {fallo && (
        <p className="rojo" role="alert">
          {fallo}
        </p>
      )}
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : (
        <div className="cb">
          {!lista.length && <p className="caja">No hay nada por responder.</p>}
          {!!salidas.length && (
            <section className="pila">
              <h2>Recesos, retiros y vueltas por confirmar</h2>
              {salidas.map((c) => (
                <article key={c.id} className="caja cb-fila">
                  <Dibujo tipo={c.tipo} />
                  <div>
                    <p className="s">
                      {queEs[c.tipo]}
                      {c.desde && ` desde el ${dia(c.desde)}`}
                    </p>
                    <h3>{c.nombre}</h3>
                    <p>
                      <LogoUnidad unidad={c.unidad} />
                      {c.unidad}. Lo pidió {c.pidio}.
                    </p>
                    <p>{queCambia(c)}</p>
                    <div className="acc">
                      <Button variant="primary" label={`Confirmar ${queEs[c.tipo].toLowerCase()} de ${c.nombre}`} onClick={() => setConfirmando(c)}>
                        Confirmar
                      </Button>
                      <Button className="borde" label={`Rechazar ${queEs[c.tipo].toLowerCase()} de ${c.nombre}`} onClick={() => setRechazando(c)}>
                        Rechazar
                      </Button>
                    </div>
                  </div>
                </article>
              ))}
            </section>
          )}
          {!!llegan.length && (
            <section className="pila">
              <h2>{propia ? 'Quienes quieren pasar a tu unidad' : 'Quienes quieren pasar de unidad'}</h2>
              {llegan.map((c) => (
                <article key={c.id} className="caja cb-fila">
                  <Dibujo tipo="UNIDAD" />
                  <div>
                    <h3>{c.nombre}</h3>
                    {c.edad !== null && <p>{c.edad} años</p>}
                    <p className="cb-ruta">
                      <LogoUnidad unidad={c.unidad} />
                      <b>{c.unidad}</b>
                      <span aria-hidden>→</span>
                      <span className="solo-lector">pasa a</span>
                      <LogoUnidad unidad={c.unidadNueva!} />
                      <b>{c.unidadNueva}</b>
                    </p>
                    <p className="s">
                      {c.pidio && `Lo pidió ${c.pidio}. `}
                      {!conPlata && 'Verás su ficha completa cuando aceptes.'}
                    </p>
                    <div className="acc">
                      <Button variant="primary" label={`Recibir a ${c.nombre} en ${c.unidadNueva}`} isLoading={enviando === c.id} onClick={() => recibir(c)}>
                        Recibir en {c.unidadNueva}
                      </Button>
                      <Button className="borde" label={`Todavía no recibir a ${c.nombre}`} onClick={() => setRechazando(c)}>
                        Todavía no
                      </Button>
                    </div>
                  </div>
                </article>
              ))}
            </section>
          )}
          {salidas.some((c) => queCambia(c).includes('(*)')) && <p className="s">(*) Lo define el Consejo.</p>}
        </div>
      )}
      {confirmando && (
        <DialogoNombre
          titulo={`¿Confirmar ${queEs[confirmando.tipo].toLowerCase()} de ${confirmando.nombre}?`}
          texto={confirmando.tipo === 'RETIRO' ? 'El saldo que pasa al grupo no vuelve solo.' : 'Queda guardado en el registro de cambios.'}
          nombre={confirmando.nombre}
          accion="Confirmar"
          enviar={async () => {
            await responder(confirmando, true, null)
            listo(`Listo. ${queEs[confirmando.tipo]} de ${confirmando.nombre} confirmado.`)
          }}
          cerrar={() => setConfirmando(undefined)}
        />
      )}
      {rechazando && (
        <DialogoMotivo
          titulo={rechazando.tipo === 'UNIDAD' ? `¿Todavía no recibir a ${rechazando.nombre}?` : '¿Rechazar este pedido?'}
          texto={rechazando.pidio ? `El motivo lo verá quien lo pidió: ${rechazando.pidio}.` : 'El motivo lo verá quien lo pidió.'}
          accion="Enviar respuesta"
          enviar={async (motivo) => {
            await responder(rechazando, false, motivo)
            listo('Respuesta enviada.')
          }}
          cerrar={() => setRechazando(undefined)}
        />
      )}
    </>
  )
}
