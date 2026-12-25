import { Button } from '@astryxdesign/core/Button'
import { Table, TableBody, TableCell, TableHeader, TableHeaderCell, TableRow } from '@astryxdesign/core/Table'
import MisCampamentos from '../componentes/campamentos/MisCampamentos'
import ConPersonas from '../componentes/ConPersonas'
import Franja from '../componentes/Franja'
import ListaPorPagar from '../componentes/ListaPorPagar'
import { useApoderado } from '../componentes/MarcoApoderado'
import SaldoAFavor from '../componentes/SaldoAFavor'
import { fechaBreve, monto } from '../formato'
import { estadoDeCuenta, historial, mesEnChile, queSePago, suma, type Pago } from '../resumen'
import { TodosLosCobros } from './Pagos'

function Filtro() {
  const { personas, persona, elegir } = useApoderado()
  const lista = personas.datos
  if (!lista || lista.length < 2) return null
  return (
    <div className="pc-filtro" role="group" aria-label="Elegir beneficiario">
      {[{ id: null, nombre: 'Todos' }, ...lista].map((p) => {
        const marcado = (persona?.id ?? null) === p.id
        return <Button key={p.id ?? 'todos'} variant={marcado ? 'primary' : 'secondary'} label={p.nombre} aria-pressed={marcado} onClick={() => elegir(p.id)} />
      })}
    </div>
  )
}

function Historial({ pagos, anio }: { pagos: Pago[]; anio: string }) {
  if (!pagos.length) return <p className="pc-vacio">Todavía no hay pagos.</p>
  return (
    <Table className="pc-historial">
      <TableHeader>
        <TableRow>
          <TableHeaderCell scope="col">Fecha</TableHeaderCell>
          <TableHeaderCell scope="col">Qué se pagó</TableHeaderCell>
          <TableHeaderCell scope="col">Monto</TableHeaderCell>
        </TableRow>
      </TableHeader>
      <TableBody>
        {pagos.map((pago) => (
          <TableRow key={`${pago.persona.id} ${pago.fechaPago}`}>
            <TableCell>{fechaBreve(pago.fechaPago, anio)}</TableCell>
            <TableHeaderCell scope="row">
              <b>{queSePago(pago.deudas, anio)}</b>
              <span className="pc-nota">{pago.persona.nombre}</span>
            </TableHeaderCell>
            <TableCell>
              <b>{monto(pago.total)}</b>
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}

export default function PagosAncho() {
  const anio = mesEnChile().slice(0, 4)
  return (
    <>
      <Franja titulo="Pagos">
        <Filtro />
      </Franja>
      <ConPersonas envolver={(estado) => <div className="pc-sec">{estado}</div>}>
        {(vistas, todas, conPropio) => {
          const cuentas = conPropio(vistas)
          const pagos = historial(cuentas)
          const { tipo, total } = estadoDeCuenta(cuentas.flatMap((p) => p.deudas))
          const delAnio = pagos.filter((p) => p.fechaPago.startsWith(anio)).flatMap((p) => p.deudas)
          return (
            <div className="pc-sec pc-pagos">
              <div>
                <MisCampamentos personas={vistas} />
                <SaldoAFavor personas={vistas} />
                <div className="pc-cab">
                  <h2>Lo que has pagado</h2>
                  {pagos.length > 0 && (
                    <span className="pc-nota">
                      {monto(suma(delAnio))} en {anio}
                    </span>
                  )}
                </div>
                <Historial pagos={pagos} anio={anio} />
                <div className="pc-cobros">
                  <TodosLosCobros vistas={vistas} todas={todas} />
                </div>
              </div>
              <aside className="pc-panel">
                <h2>Por pagar</h2>
                {tipo === 'alDia' ? (
                  <p>No hay nada pendiente.</p>
                ) : (
                  <>
                    <p className="pc-panel-monto">{monto(total)}</p>
                    <ListaPorPagar personas={cuentas} anio={anio} enPanel />
                  </>
                )}
              </aside>
            </div>
          )
        }}
      </ConPersonas>
    </>
  )
}
