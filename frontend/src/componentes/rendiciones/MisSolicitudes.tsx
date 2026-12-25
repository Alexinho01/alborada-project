import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { estados, type Solicitud } from '../../solicitudes'
import { useCarga } from '../../useCarga'
import { Fallo } from '../Estados'

// Sin solicitudes no aparece
export default function MisSolicitudes() {
  const { datos, error, reintentar } = useCarga<Solicitud[]>('/api/solicitudes/unidad')
  const anio = hoyEnChile().slice(0, 4)
  if (!error && !datos?.length) return null
  return (
    <section className="caja tus-solicitudes">
      <h2>Tus solicitudes</h2>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : (
        <div>
          {datos!.map((s) => (
            <div className="compra" key={s.id}>
              <div className="t">
                <b>{s.motivo}</b>
                <span className="s">
                  {s.pedidaPor}, {fechaBreve(s.fecha, anio)}
                </span>
                {s.estado === 'ACEPTADA' && <span className="s">{s.aporte ? `El grupo puso ${monto(s.aporte)}` : 'La unidad tenía lo suficiente: el grupo no puso dinero'}</span>}
                {s.estado === 'RECHAZADA' && s.respuesta && <span className="rojo">{s.respuesta}</span>}
              </div>
              <div className="est">
                <b>{monto(s.monto)}</b>
                <span className={estados[s.estado].clase}>{estados[s.estado].texto}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
