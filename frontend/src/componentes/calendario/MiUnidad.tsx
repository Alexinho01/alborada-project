import { Text } from '@astryxdesign/core/Text'
import { colorPatrulla, conPatrullas, temporada, type Patrulla } from '../../dirigentes'
import { cuando, nombreTipo, yaPaso, type Evento } from '../../eventos'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'
import { BotonesEvento, FilaEvento, type Acciones } from './Eventos'

function Patrullas() {
  const { datos, error, reintentar } = useCarga<Patrulla[]>('/api/patrullas')
  return (
    <div>
      <section>
        <div className="cab">
          <h2>Patrullas</h2>
        </div>
        <div className="caja">
          {error ? (
            <Fallo mensaje={error} reintentar={reintentar} />
          ) : !datos ? (
            <Cargando />
          ) : !datos.length ? (
            <Text display="block">Todavía no hay patrullas.</Text>
          ) : (
            datos.map((p) => (
              <div key={p.id} className="li">
                <span>
                  <i className="cua" style={{ background: colorPatrulla(p.color) }} />
                  {p.nombre}
                </span>
                <b>{p.total}</b>
              </div>
            ))
          )}
        </div>
      </section>
    </div>
  )
}

interface Props {
  unidad: string
  hoy: string
  proximos: Evento[]
  acciones: Acciones
}

export default function MiUnidad({ unidad, hoy, proximos, acciones }: Props) {
  const anio = temporada(hoy)
  const delAnio = useCarga<Evento[]>(`/api/eventos?desde=${anio}-04-01&hasta=${anio + 1}-03-31`)
  const mios = (lista: Evento[]) => lista.filter((e) => e.unidad === null || e.unidad === unidad)
  const vienen = mios(proximos)
  const pasados = mios(delAnio.datos ?? []).filter((e) => yaPaso(e, hoy))

  return (
    <div className={conPatrullas(unidad) ? 'plani con-lado' : 'plani'}>
      <div>
        <section>
          <div className="cab">
            <h2>Próximos</h2>
          </div>
          <div className="caja">
            {!vienen.length ? (
              <Text display="block">No hay eventos por venir.</Text>
            ) : (
              <div className="evs">
                {vienen.map((e, i) => (
                  <FilaEvento key={e.id} evento={e} hoy={hoy} grande={!i && !!e.fecha} acciones={acciones}>
                    <span className="s">
                      {nombreTipo[e.tipo]}
                      {e.encargado && `. Organiza: ${e.encargado}`}
                    </span>
                  </FilaEvento>
                ))}
              </div>
            )}
          </div>
        </section>
        <section>
          <div className="cab">
            <h2>Ya pasaron</h2>
          </div>
          <div className="caja">
            {delAnio.error ? (
              <Fallo mensaje={delAnio.error} reintentar={delAnio.reintentar} />
            ) : !delAnio.datos ? (
              <Cargando />
            ) : !pasados.length ? (
              <Text display="block">Todavía no ha pasado ninguno.</Text>
            ) : (
              <table className="tabla tk">
                <thead>
                  <tr>
                    <th>Evento</th>
                    <th>Tipo</th>
                    <th>Fecha</th>
                    <th>Encargado</th>
                  </tr>
                </thead>
                <tbody>
                  {pasados.map((e) => (
                    <tr key={e.id}>
                      <td className="a">
                        <b>{e.nombre}</b>
                        {e.puedeCorregir && <div><BotonesEvento evento={e} {...acciones} /></div>}
                      </td>
                      <td data-l="Tipo">{nombreTipo[e.tipo]}</td>
                      <td data-l="Fecha">{cuando(e, hoy)}</td>
                      <td data-l="Encargado">{e.encargado ?? 'Sin encargado'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </section>
      </div>
      {conPatrullas(unidad) && <Patrullas />}
    </div>
  )
}
