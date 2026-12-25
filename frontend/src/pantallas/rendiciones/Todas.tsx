import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Pendientes from '../../componentes/rendiciones/Pendientes'
import SelectorMes from '../../componentes/rendiciones/SelectorMes'
import SolicitudesPorRevisar from '../../componentes/rendiciones/SolicitudesPorRevisar'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { haceMeses, nombreMes, type Rendicion } from '../../rendiciones'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../rendiciones.css'

const Unidad = ({ nombre }: { nombre: string }) => (
  <span className="un">
    <LogoUnidad unidad={nombre} />
    {nombre}
  </span>
)

function estadoDe(r: Rendicion, hoy: string) {
  if (r.transferencia) return r.transferencia.monto ? `Transferida el ${fechaBreve(r.transferencia.fecha, hoy.slice(0, 4))}` : 'Cerrada sin transferir'
  const cuantas = `${r.compras.length} ${r.compras.length === 1 ? 'compra' : 'compras'}`
  if (r.porRevisar) return `${cuantas}, ${r.porRevisar} por revisar`
  return `${cuantas}, ${hoy > r.plazo ? 'lista para transferir' : 'se transfiere después del plazo'}`
}

function Mes({ mes }: { mes: string }) {
  const { datos, error, reintentar } = useCarga<Rendicion[]>(`/api/rendiciones?mes=${mes}`)
  const hoy = hoyEnChile()

  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  const conAporte = datos.some((r) => r.aporte)
  const con = datos.filter((r) => r.compras.length || r.transferencia)
  return (
    <>
      <section className="caja">
        {con.length ? (
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Unidad</th>
                <th scope="col">Estado</th>
                <th scope="col" className="r">
                  Total
                </th>
                <th scope="col">
                  <span className="solo-lector">Abrir</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {con.map((r) => {
                const revisar = !r.transferencia && (r.porRevisar > 0 || hoy > r.plazo)
                return (
                  <tr key={r.unidadId}>
                    <td className="a">
                      <b>
                        <Unidad nombre={r.unidad} />
                      </b>
                      <span className="s bloque">{r.tesorero ? `Tesorero de unidad: ${r.tesorero.nombre}` : 'Sin tesorero de unidad'}</span>
                    </td>
                    <td className="s iz">{estadoDe(r, hoy)}</td>
                    <td className="r mto">
                      <b>{monto(r.transferencia ? r.transferencia.monto : r.total)}</b>
                    </td>
                    <td className="r de">
                      <Link className="lk" to={`/rendiciones/${r.unidadId}/${mes}`} aria-label={`${revisar ? 'Revisar' : 'Ver'} la rendición de ${r.unidad}`}>
                        {revisar ? 'Revisar' : 'Ver'}
                      </Link>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        ) : (
          <p>No hay compras en {nombreMes(mes)}.</p>
        )}
      </section>
      <section className="abajo-rend">
        <div className="cab">
          <h2>Dinero de cada unidad</h2>
        </div>
        <div className="caja">
          <table className="tabla montos">
            <thead>
              <tr>
                <th scope="col">Unidad</th>
                <th scope="col" className="r">
                  De las cuotas
                </th>
                {conAporte && (
                  <th scope="col" className="r">
                    Puso el grupo
                  </th>
                )}
                <th scope="col" className="r">
                  Ya se devolvió
                </th>
                <th scope="col" className="r">
                  Queda
                </th>
              </tr>
            </thead>
            <tbody>
              {datos.map((r) => (
                <tr key={r.unidadId}>
                  <td className="a">
                    <Unidad nombre={r.unidad} />
                  </td>
                  <td className="r" data-l="De las cuotas">
                    {monto(r.recaudado ?? 0)}
                  </td>
                  {conAporte && (
                    <td className="r" data-l="Puso el grupo">
                      {monto(r.aporte ?? 0)}
                    </td>
                  )}
                  <td className="r" data-l="Ya se devolvió">
                    {monto(r.gastado ?? 0)}
                  </td>
                  <td className="r" data-l="Queda">
                    <b>{monto(r.queda ?? 0)}</b>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  )
}

export default function Todas() {
  const [parametros, setParametros] = useSearchParams()
  const [aviso] = useAviso()
  // Aceptar una solicitud cambia el dinero de la unidad
  const [version, setVersion] = useState(0)
  // El mes anterior es el que toca revisar y transferir
  const mes = parametros.get('mes') || haceMeses(1)

  return (
    <>
      <Tope titulo="Rendiciones" detalle="Las compras de cada unidad en un mes, cada una con su boleta. Se devuelven en una sola transferencia a su tesorero de unidad" aviso={aviso} />
      <SolicitudesPorRevisar respondida={() => setVersion((v) => v + 1)} />
      <Pendientes />
      <div className="cab">
        <h2>Por mes</h2>
      </div>
      <SelectorMes valor={mes} cambiar={(m) => setParametros({ mes: m }, { replace: true })} />
      <Mes key={`${mes}-${version}`} mes={mes} />
    </>
  )
}
