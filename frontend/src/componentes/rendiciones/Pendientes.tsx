import { Link } from 'react-router'
import { fecha, hoyEnChile, monto } from '../../formato'
import { nombreMes, type Pendiente } from '../../rendiciones'
import type { Solicitud } from '../../solicitudes'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'
import LogoUnidad from '../LogoUnidad'
import '../../rendiciones.css'

const RUTA = '/api/rendiciones/pendientes'

const sePuedeTransferir = (p: Pendiente) => hoyEnChile() >= p.seTransfiereDesde

const cuantas = (n: number, una: string, varias: string) => (n ? `${n} ${n === 1 ? una : varias}` : '')

// La barra del Inicio: lo que falla no se cuenta y el Inicio sigue igual
export function BarraPendientes() {
  const rendiciones = useCarga<Pendiente[]>(RUTA)
  const solicitudes = useCarga<Solicitud[]>('/api/solicitudes')
  const texto = [
    cuantas(rendiciones.datos?.filter((p) => p.porRevisar > 0 || sePuedeTransferir(p)).length ?? 0, 'rendición', 'rendiciones'),
    cuantas(solicitudes.datos?.filter((s) => s.estado === 'POR_REVISAR').length ?? 0, 'solicitud', 'solicitudes'),
  ]
    .filter(Boolean)
    .join(' y ')
  if (!texto) return null
  return (
    <div className="barra-pendientes">
      <span>{texto} por revisar</span>
      <Link className="lk" to="/rendiciones">
        Revisar
      </Link>
    </div>
  )
}

export default function Pendientes() {
  const { datos, error, reintentar } = useCarga<Pendiente[]>(RUTA)
  return (
    <section className="pendientes">
      <div className="cab">
        <h2>Por revisar</h2>
      </div>
      <div className="caja">
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos ? (
          <Cargando />
        ) : !datos.length ? (
          <p>No hay rendiciones pendientes.</p>
        ) : (
          datos.map((p) => {
            const accion = p.porRevisar > 0 || sePuedeTransferir(p) ? 'Revisar' : 'Ver'
            return (
              <div className="compra" key={`${p.unidadId}-${p.mes}`}>
                <div className="t">
                  <b>
                    <LogoUnidad unidad={p.unidad} />
                    {p.unidad}, {nombreMes(p.mes)}
                  </b>
                  <span className="s">
                    {p.compras} {p.compras === 1 ? 'compra' : 'compras'}
                    {p.porRevisar > 0 && `, ${p.porRevisar} por revisar`}
                  </span>
                  <span className="s">{sePuedeTransferir(p) ? (p.porRevisar ? 'Ya pasó el plazo' : 'Lista para transferir') : `Se transfiere desde el ${fecha(p.seTransfiereDesde)}`}</span>
                </div>
                <div className="est">
                  <b>{monto(p.total)}</b>
                  <Link className="lk" to={`/rendiciones/${p.unidadId}/${p.mes}`} aria-label={`${accion} la rendición de ${p.unidad} de ${nombreMes(p.mes)}`}>
                    {accion}
                  </Link>
                </div>
              </div>
            )
          })
        )}
      </div>
    </section>
  )
}
