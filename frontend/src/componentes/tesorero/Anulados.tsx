import { Button } from '@astryxdesign/core/Button'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import type { PagoHecho } from '../../planilla'
import { queSePago } from '../../resumen'
import { Cargando, Fallo } from '../Estados'
import { usePaginas } from './usePaginas'

interface Anulado extends Pick<PagoHecho, 'id' | 'total' | 'deudas'> {
  nombre: string | null
  unidad: string | null
  anuladoPor: string | null
  anuladoFecha: string | null
  motivo: string | null
}

export default function Anulados() {
  const { lista, hayMas, error, reintentar, verMas } = usePaginas<Anulado>('/api/pagos/anulados')
  const anio = hoyEnChile().slice(0, 4)

  return (
    <section className="caja" aria-labelledby="anulados">
      <h2 id="anulados">Pagos anulados</h2>
      {error && <Fallo mensaje={error} reintentar={reintentar} />}
      {!lista ? (
        !error && <Cargando />
      ) : !lista.length ? (
        <p>No hay pagos anulados.</p>
      ) : (
        lista.map((p) => (
          <div key={p.id} className="li">
            <span>
              <b>{p.nombre ?? 'Sin datos'}</b>
              <span className="s">
                {p.deudas.length ? queSePago(p.deudas as Parameters<typeof queSePago>[0], anio) : 'Sin datos'}
              </span>
              <span className="s">
                Lo anuló {p.anuladoPor ?? 'alguien sin datos'}
                {p.anuladoFecha && ` el ${fechaBreve(p.anuladoFecha, anio)}`}: {p.motivo ?? 'sin motivo anotado'}
              </span>
            </span>
            <b>{monto(p.total)}</b>
          </div>
        ))
      )}
      {hayMas && !error && (
        <p className="mas">
          <Button className="borde" label="Ver más anulados" onClick={verMas} />
        </p>
      )}
    </section>
  )
}
