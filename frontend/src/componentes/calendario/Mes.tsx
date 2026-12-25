import { Button } from '@astryxdesign/core/Button'
import { Text } from '@astryxdesign/core/Text'
import type { Evento } from '../../eventos'
import { termina } from '../../eventos'
import { mes as nombreMes } from '../../formato'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'
import { colorDe, DeQuien, FilaEvento, Logo, type Acciones } from './Eventos'

export interface PropsMes {
  mes: string
  hoy: string
  // Las que se cuentan al lado
  unidades: string[]
  proximos: Evento[]
  acciones?: Acciones
  avisarCoincidencias: boolean
  cambiar: (mes: string) => void
}

const mover = (anioMes: string, pasos: number) => {
  const d = new Date(`${anioMes}-15`)
  d.setUTCMonth(d.getUTCMonth() + pasos)
  return d.toISOString().slice(0, 7)
}
const dias = (anioMes: string) => new Date(Date.UTC(Number(anioMes.slice(0, 4)), Number(anioMes.slice(5)), 0)).getUTCDate()
const enDia = (anioMes: string, d: number) => `${anioMes}-${String(d).padStart(2, '0')}`

export default function Mes({ mes, hoy, unidades, proximos, acciones, avisarCoincidencias, cambiar }: PropsMes) {
  const total = dias(mes)
  const { datos, error, reintentar } = useCarga<Evento[]>(`/api/eventos?desde=${mes}-01&hasta=${enDia(mes, total)}`)
  // La semana parte el lunes
  const antes = (new Date(`${mes}-01`).getUTCDay() + 6) % 7
  const titulo = nombreMes(mes)
  const sinFecha = proximos.filter((e) => !e.fecha)
  const vienen = proximos.filter((e) => e.fecha).slice(0, 3)

  return (
    <>
      <section className="caja">
        <div className="cab">
          <h2 aria-live="polite">{titulo[0].toUpperCase() + titulo.slice(1)}</h2>
          <div className="mes-cab">
            <Button label="Mes anterior" onClick={() => cambiar(mover(mes, -1))}>
              Anterior
            </Button>
            <Button label="Mes siguiente" onClick={() => cambiar(mover(mes, 1))}>
              Siguiente
            </Button>
          </div>
        </div>
        {/* Para quien no la ve, los mismos eventos van en la lista de abajo */}
        <div className="cale" aria-hidden>
          {['lun', 'mar', 'mié', 'jue', 'vie', 'sáb', 'dom'].map((d) => (
            <span key={d} className="s dn">{d}</span>
          ))}
          {Array.from({ length: antes }, (_, i) => (
            <i key={i} />
          ))}
          {Array.from({ length: total }, (_, i) => {
            const fecha = enDia(mes, i + 1)
            return (
              <div key={fecha} className={fecha === hoy ? 'd hoy' : 'd'}>
                <span>{i + 1}</span>
                {datos?.filter((e) => e.fecha! <= fecha && termina(e)! >= fecha).map((e) => (
                  <b key={e.id} className="ev" style={{ '--c': colorDe(e.unidad) } as React.CSSProperties}>
                    <Logo unidad={e.unidad} />
                    <span>{e.nombre}</span>
                  </b>
                ))}
              </div>
            )
          })}
        </div>
      </section>
      <div className="plani con-lado" style={{ marginTop: 24 }}>
        <div>
          <section>
            <div className="cab">
              <h2>Eventos del mes</h2>
            </div>
            <div className="caja">
              {error ? (
                <Fallo mensaje={error} reintentar={reintentar} />
              ) : !datos ? (
                <Cargando />
              ) : !datos.length ? (
                <>
                  <Text display="block">No hay eventos este mes.</Text>
                  {vienen.length > 0 && (
                    <>
                      <h3 className="vienen">Los que vienen</h3>
                      <div className="evs">
                        {vienen.map((e) => (
                          <FilaEvento key={e.id} evento={e} hoy={hoy} acciones={acciones} />
                        ))}
                      </div>
                    </>
                  )}
                </>
              ) : (
                <div className="evs">
                  {datos.map((e) => (
                    <FilaEvento key={e.id} evento={e} hoy={hoy} acciones={acciones}>
                      {!e.unidad && e.encargado && <span className="s">Organiza: {e.encargado}</span>}
                      {avisarCoincidencias && e.coincide.length > 0 && (
                        <span className="s">Coincide con {e.coincide.map((c) => `${c.nombre} (${c.unidad ?? 'todo el grupo'})`).join(', ')}</span>
                      )}
                    </FilaEvento>
                  ))}
                </div>
              )}
            </div>
          </section>
        </div>
        <div>
          <section>
            <div className="cab">
              <h2>Unidades</h2>
            </div>
            <div className="caja">
              {[null, ...unidades].map((u) => {
                const n = proximos.filter((e) => e.unidad === u && e.fecha && e.fecha >= hoy).length
                return (
                  <div key={u ?? ''} className="li">
                    <DeQuien unidad={u} />
                    <span className="s">{n ? `${n} ${n > 1 ? 'próximos' : 'próximo'}` : 'Sin próximos'}</span>
                  </div>
                )
              })}
            </div>
          </section>
          {sinFecha.length > 0 && (
            <section>
              <div className="cab">
                <h2>Sin fecha</h2>
              </div>
              <div className="caja">
                <div>
                  {sinFecha.map((e) => (
                    <FilaEvento key={e.id} evento={e} hoy={hoy} acciones={acciones} />
                  ))}
                </div>
              </div>
            </section>
          )}
        </div>
      </div>
    </>
  )
}
