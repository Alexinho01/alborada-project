import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { Table, TableBody, TableCell, TableHeader, TableHeaderCell, TableRow } from '@astryxdesign/core/Table'
import { VisuallyHidden } from '@astryxdesign/core/VisuallyHidden'
import { mes, mesCorto, monto } from '../formato'
import { aniosConCuotas, casilla, credencialDeTemporada, cuotaDelMes, estadoDeCuenta, temporada, type ConDeudas } from '../resumen'
import { coloresDeUnidad } from '../tema/unidades'
import type { Deuda } from '../tipos'
import { Visto } from './Iconos'

const textos = { pagada: 'Pagada', debe: 'Debe', porPagar: 'Por pagar', vencida: 'Vencida', sinCobro: 'Sin cobro' }
const meses = Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0'))

function Casilla({ deuda, periodo }: { deuda: Deuda | undefined; periodo: string }) {
  const estado = casilla(deuda)
  return (
    <span className={`casilla ${estado}`}>
      <VisuallyHidden>
        {periodo}: {textos[estado]}
      </VisuallyHidden>
      <span aria-hidden>
        {estado === 'pagada' ? <Visto width={20} height={20} strokeWidth={2.5} /> : estado === 'sinCobro' ? '–' : textos[estado]}
      </span>
    </span>
  )
}

export function Persona({ persona }: { persona: ConDeudas }) {
  const { fondo, borde } = coloresDeUnidad(persona.unidad)
  return (
    <>
      <span className="pc-quien">{persona.nombre}</span>
      <span className="pc-unidad">
        <span aria-hidden className="pc-punto" style={{ background: fondo, borderColor: borde }} />
        {persona.unidad}
        {!persona.activo && ' (inactivo)'}
      </span>
    </>
  )
}

export default function TablaCuotas({ personas, hoy }: { personas: ConDeudas[]; hoy: string }) {
  const actual = hoy.slice(0, 4)
  const [elegido, setAnio] = useState(actual)
  const anios = aniosConCuotas(personas, actual)
  const anio = anios.includes(elegido) ? elegido : actual
  const i = anios.indexOf(anio)
  const vigente = temporada(hoy)
  const credencial = vigente === anio ? 'Credencial' : `Credencial ${vigente}`

  return (
    <section className="pc-sec">
      <div className="pc-cab">
        <h2>Cuotas de {anio}</h2>
        {anios.length > 1 && (
          <span className="pc-anios">
            <Button label="Año anterior" isDisabled={i === 0} onClick={() => setAnio(anios[i - 1])} />
            <Button label="Año siguiente" isDisabled={i === anios.length - 1} onClick={() => setAnio(anios[i + 1])} />
          </span>
        )}
        <span className="pc-nota">Cada cuota se puede pagar al día hasta el 15 de su mes.</span>
      </div>
      <Table className="pc-cuotas">
        <TableHeader>
          <TableRow>
            <TableHeaderCell scope="col">Beneficiario</TableHeaderCell>
            {meses.map((m) => (
              <TableHeaderCell key={m} scope="col">
                {mesCorto(`${anio}-${m}`)}
              </TableHeaderCell>
            ))}
            <TableHeaderCell scope="col">{credencial}</TableHeaderCell>
            <TableHeaderCell scope="col">Debe</TableHeaderCell>
          </TableRow>
        </TableHeader>
        <TableBody>
          {personas.map((p) => (
            <TableRow key={p.id}>
              <TableHeaderCell scope="row">
                <Persona persona={p} />
              </TableHeaderCell>
              {meses.map((m) => (
                <TableCell key={m}>
                  <Casilla deuda={cuotaDelMes(p.deudas, `${anio}-${m}`)} periodo={mes(`${anio}-${m}`)} />
                </TableCell>
              ))}
              <TableCell>
                <Casilla deuda={credencialDeTemporada(p.deudas, vigente)} periodo={`Credencial ${vigente}`} />
              </TableCell>
              <TableCell>
                <b className="pc-quien">{monto(estadoDeCuenta(p.deudas).total)}</b>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </section>
  )
}
