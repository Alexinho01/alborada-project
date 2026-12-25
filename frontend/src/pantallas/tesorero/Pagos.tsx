import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { api } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import Anulados from '../../componentes/tesorero/Anulados'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import { usePaginas } from '../../componentes/tesorero/usePaginas'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { nombreMedio, type Medio, type PagoHecho } from '../../planilla'
import { queSePago } from '../../resumen'
import { useAviso } from '../../useAviso'

const filtros: [Medio | '', string][] = [['', 'Todos'], ['TRANSFERENCIA', 'Transferencia'], ['EFECTIVO', 'Efectivo'], ['SALDO', 'Saldo']]

const conQue = (p: PagoHecho) =>
  p.saldoUsado > 0 && p.medio !== 'SALDO' ? `${monto(p.saldoUsado)} con saldo y ${monto(p.total - p.saldoUsado)} en ${nombreMedio[p.medio].toLowerCase()}` : nombreMedio[p.medio]

export default function Pagos() {
  const [medio, setMedio] = useState<Medio | ''>('')
  const [anulados, setAnulados] = useState(false)
  const { lista, hayMas, error, reintentar, verMas, recargar } = usePaginas<PagoHecho>(`/api/pagos${medio && `?medio=${medio}`}`)
  const [aviso, setAviso] = useAviso()
  const [anulando, setAnulando] = useState<PagoHecho>()
  const anio = hoyEnChile().slice(0, 4)

  return (
    <>
      <Tope titulo="Pagos" detalle="Lo más nuevo primero" aviso={aviso}>
        <Button variant="primary" label="Registrar pago" href="/pagos/registrar" />
      </Tope>
      {anulados ? (
        <>
          <div className="filtros">
            <button type="button" className="lk" onClick={() => setAnulados(false)}>
              Volver a los pagos
            </button>
          </div>
          <Anulados />
        </>
      ) : (
        <>
          <div className="filtros">
            <div className="tabs" role="group" aria-label="Filtrar por medio de pago">
              {filtros.map(([valor, texto]) => (
                <button key={texto} type="button" aria-pressed={medio === valor} onClick={() => setMedio(valor)}>
                  {texto}
                </button>
              ))}
            </div>
            <button type="button" className="lk" onClick={() => setAnulados(true)}>
              Ver anulados
            </button>
          </div>
          <section className="caja">
            {error && <Fallo mensaje={error} reintentar={reintentar} />}
            {!lista ? (
              !error && <Cargando />
            ) : !lista.length ? (
              <p>No hay pagos aquí.</p>
            ) : (
              <table className="tabla">
                <thead>
                  <tr>
                    <th scope="col">Persona</th>
                    <th scope="col">Qué se pagó</th>
                    <th scope="col">Fecha</th>
                    <th scope="col">Medio</th>
                    <th scope="col" className="r">
                      Monto
                    </th>
                    <th scope="col">
                      <span className="solo-lector">Acciones</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {lista.map((p) => (
                    <tr key={p.id}>
                      <th scope="row" className="a">
                        <b>{p.nombre}</b>
                        {p.unidad && <span className="s">{p.unidad}</span>}
                      </th>
                      <td>{queSePago(p.deudas as Parameters<typeof queSePago>[0], anio)}</td>
                      <td className="s">{fechaBreve(p.fecha, anio)}</td>
                      <td className="s iz">{conQue(p)}</td>
                      <td className="r mto">
                        <b>{monto(p.total)}</b>
                      </td>
                      <td className="r de">
                        <button type="button" className="lk" onClick={() => setAnulando(p)} aria-label={`Anular el pago de ${p.nombre}, ${monto(p.total)}`}>
                          Anular
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
            {hayMas && !error && (
              <p className="mas">
                <Button className="borde" label="Ver más pagos" onClick={verMas} />
              </p>
            )}
          </section>
        </>
      )}
      {anulando && (
        <DialogoMotivo
          titulo="¿Anular este pago?"
          texto={`${anulando.nombre}, ${monto(anulando.total)}. Lo que pagó vuelve a quedar pendiente. El pago queda en “Ver anulados”.`}
          accion="Anular"
          enviar={async (motivo) => {
            await api('POST', `/api/pagos/${anulando.id}/anular`, { motivo })
            setAviso('Pago anulado.')
            recargar()
          }}
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
