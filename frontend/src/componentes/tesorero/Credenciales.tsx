import { useState } from 'react'
import { Link } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import { Selector } from '@astryxdesign/core/Selector'
import { api, type ErrorApi } from '../../api'
import { hoyEnChile, monto } from '../../formato'
import { clave, pagado, type Persona } from '../../planilla'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'
import DialogoMotivo from './DialogoMotivo'

interface Props {
  personas: Persona[]
  temporada: string
  // Vuelve a pedir la planilla y muestra el aviso
  listo: (aviso: string) => void
}

function Agregar({ cerrar, listo }: { cerrar: () => void; listo: (aviso: string) => void }) {
  const { datos, error, reintentar } = useCarga<{ id: number; nombre: string }[]>('/api/credenciales/posibles')
  const [elegido, setElegido] = useState('')
  const [fallo, setFallo] = useState('')
  const [enviando, setEnviando] = useState(false)

  async function agregar(evento: React.FormEvent) {
    evento.preventDefault()
    if (!elegido) return setFallo('Elige a un apoderado.')
    if (enviando) return
    setEnviando(true)
    try {
      await api('POST', '/api/credenciales', { usuarioId: Number(elegido) })
      cerrar()
      listo(`Credencial agregada a ${datos?.find((a) => String(a.id) === elegido)?.nombre}.`)
    } catch (e) {
      setFallo((e as ErrorApi).message)
      setEnviando(false)
    }
  }

  return (
    <Dialog isOpen onOpenChange={(abierto) => !abierto && cerrar()} purpose="form" width={440} aria-label="Agregar credencial">
      <form className="dialogo" onSubmit={agregar} noValidate>
        <h2>Agregar credencial</h2>
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos ? (
          <Cargando />
        ) : !datos.length ? (
          <p>Todos los apoderados ya tienen su credencial.</p>
        ) : (
          <>
            <Selector label="Apoderado" placeholder="Elige a un apoderado" options={datos.map((a) => ({ value: String(a.id), label: a.nombre }))} value={elegido || undefined} onChange={(v) => setElegido(v ?? '')} />
            <p>Se le cobrará la credencial de esta temporada.</p>
          </>
        )}
        {fallo && (
          <div role="alert">
            <Banner status="error" title={fallo} />
          </div>
        )}
        <div className="acc">
          {!!datos?.length && <Button type="submit" variant="primary" label="Agregar credencial" isLoading={enviando} />}
          <Button variant="ghost" label={datos && !datos.length ? 'Entendido' : 'Cancelar'} onClick={cerrar} />
        </div>
      </form>
    </Dialog>
  )
}

export default function Credenciales({ personas, temporada, listo }: Props) {
  const [agregando, setAgregando] = useState(false)
  const [anulando, setAnulando] = useState<Persona>()
  const anio = temporada.slice(0, 4)
  const credencial = (p: Persona) => p.deudas.find((d) => d.tipo === 'REGISTRO')!
  const lista = personas.filter((p) => credencial(p))
  const pagadas = lista.filter((p) => credencial(p).estado === 'PAGADO')
  // En febrero y marzo no se cobra
  const seCobra = !['02', '03'].includes(hoyEnChile().slice(5, 7))

  const tabla = (titulo: string, filas: Persona[]) => (
    <>
      <h3>{titulo}</h3>
      {filas.length ? (
        <table className="tabla fija">
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Credencial {anio}</th>
              <th scope="col" className="r">
                Valor
              </th>
              <th scope="col">
                <span className="solo-lector">Acciones</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {filas.map((p) => {
              const d = credencial(p)
              return (
                <tr key={clave(p)}>
                  <th scope="row" className="a">
                    <b>{p.nombre}</b>
                  </th>
                  <td className="iz">
                    <span className={`et ${d.estado === 'PAGADO' ? 'ok' : ''}`}>{d.estado === 'PAGADO' ? 'Pagada' : d.estado === 'VENCIDA' ? 'Vencida' : 'Por pagar'}</span>
                  </td>
                  <td className="r mto">
                    <b>{monto(d.monto)}</b>
                  </td>
                  <td className="r de">
                    {d.estado === 'PENDIENTE' && (
                      <span className="acc">
                        <Link className="lk" to={`/pagos/registrar?${clave(p)}`} aria-label={`Registrar pago de ${p.nombre}`}>
                          Registrar pago
                        </Link>
                        {p.tipo === 'APODERADO' && (
                          <button type="button" className="lk" onClick={() => setAnulando(p)} aria-label={`Anular la credencial de ${p.nombre}`}>
                            Anular
                          </button>
                        )}
                      </span>
                    )}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      ) : (
        <p className="s">Nadie por ahora.</p>
      )}
    </>
  )

  return (
    <>
      <section className="caja">
        <div className="filtros">
          <p>
            <b>
              {pagadas.length} de {lista.length} pagadas
            </b>
            , {monto(pagado(pagadas.map(credencial)))} para la Asociación
          </p>
          {seCobra && <Button className="borde" label="Agregar credencial a un apoderado" onClick={() => setAgregando(true)} />}
        </div>
        {tabla(
          'Apoderados',
          lista.filter((p) => p.tipo === 'APODERADO'),
        )}
        {tabla(
          'Dirigentes de grupo',
          lista.filter((p) => p.tipo === 'DIRIGENTE'),
        )}
      </section>
      <p className="s nota">Los dirigentes de unidad están en la pestaña de su unidad.</p>
      {agregando && <Agregar cerrar={() => setAgregando(false)} listo={listo} />}
      {anulando && (
        <DialogoMotivo
          titulo="¿Anular esta credencial?"
          texto={`${anulando.nombre}, ${monto(credencial(anulando).monto)}. Dejará de cobrarse.`}
          accion="Anular"
          enviar={async (motivo) => {
            await api('POST', `/api/credenciales/${credencial(anulando).id}/anular`, { motivo })
            listo('Credencial anulada.')
          }}
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
