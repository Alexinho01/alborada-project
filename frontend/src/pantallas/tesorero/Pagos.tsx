import { useEffect, useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { nombreMedio, type Medio, type PagoHecho } from '../../planilla'
import { queSePago } from '../../resumen'
import { useAviso } from '../../useAviso'

const POR_PAGINA = 50
const filtros: [Medio | '', string][] = [['', 'Todos'], ['TRANSFERENCIA', 'Transferencia'], ['EFECTIVO', 'Efectivo'], ['SALDO', 'Saldo']]

const conQue = (p: PagoHecho) =>
  p.saldoUsado > 0 && p.medio !== 'SALDO' ? `${monto(p.saldoUsado)} con saldo y ${monto(p.total - p.saldoUsado)} en ${nombreMedio[p.medio].toLowerCase()}` : nombreMedio[p.medio]

export default function Pagos() {
  const [medio, setMedio] = useState<Medio | ''>('')
  const [lista, setLista] = useState<PagoHecho[]>()
  const [pagina, setPagina] = useState(0)
  const [hayMas, setHayMas] = useState(false)
  const [error, setError] = useState('')
  const [intento, setIntento] = useState(0)
  const [aviso, setAviso] = useAviso()
  const [anulando, setAnulando] = useState<PagoHecho>()
  const anio = hoyEnChile().slice(0, 4)

  useEffect(() => {
    let vigente = true
    setError('')
    api<PagoHecho[]>('GET', `/api/pagos?pagina=${pagina}${medio && `&medio=${medio}`}`)
      .then((nuevos) => {
        if (!vigente) return
        setLista((antes = []) => (pagina ? [...antes, ...nuevos.filter((n) => !antes.some((a) => a.id === n.id))] : nuevos))
        setHayMas(nuevos.length === POR_PAGINA)
      })
      .catch((e: ErrorApi) => vigente && setError(e.message))
    return () => {
      vigente = false
    }
  }, [medio, pagina, intento])

  function desdeElPrincipio() {
    setLista(undefined)
    setPagina(0)
    setIntento((n) => n + 1)
  }

  return (
    <>
      <Tope titulo="Pagos" detalle="Lo más nuevo primero" aviso={aviso}>
        <Button variant="primary" label="Registrar pago" href="/pagos/registrar" />
      </Tope>
      <div className="filtros">
        <div className="tabs" role="group" aria-label="Filtrar por medio de pago">
          {filtros.map(([valor, texto]) => (
            <button
              key={texto}
              type="button"
              aria-pressed={medio === valor}
              onClick={() => {
                if (medio === valor) return
                setMedio(valor)
                desdeElPrincipio()
              }}
            >
              {texto}
            </button>
          ))}
        </div>
      </div>
      <section className="caja">
        {error && <Fallo mensaje={error} reintentar={() => setIntento((n) => n + 1)} />}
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
            <Button className="borde" label="Ver más pagos" onClick={() => setPagina((n) => n + 1)} />
          </p>
        )}
      </section>
      {anulando && (
        <DialogoMotivo
          titulo="¿Anular este pago?"
          texto={`${anulando.nombre}, ${monto(anulando.total)}. Lo que pagó vuelve a quedar pendiente. El pago sale de esta lista y queda en el registro de cambios.`}
          accion="Anular"
          enviar={async (motivo) => {
            await api('POST', `/api/pagos/${anulando.id}/anular`, { motivo })
            setAviso('Pago anulado.')
            desdeElPrincipio()
          }}
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
