import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import type { Movimiento, Saldo } from '../../beneficios'
import { monto } from '../../formato'
import { sumar } from '../../planilla'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'
import Movimientos from '../Movimientos'
import { NombreUnidad } from './Planilla'

function Detalle({ beneficiarioId }: { beneficiarioId: number }) {
  const { datos, error, reintentar } = useCarga<{ movimientos: Movimiento[] }>(`/api/beneficiarios/${beneficiarioId}/saldo`)
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  return <Movimientos lista={datos.movimientos} />
}

interface Props {
  datos: Saldo[] | undefined
  error: string
  reintentar: () => void
}

export default function Saldos({ datos, error, reintentar }: Props) {
  const [abierto, setAbierto] = useState<number>()
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />

  return (
    <section className="caja">
      <div className="cab guardado">
        <p>
          <b>{monto(sumar(datos.map((s) => s.saldo)))} guardados</b> <span className="s">para los pagos de los beneficiarios</span>
        </p>
        <Button className="borde" label="Cargar saldo anterior" href="/beneficios/saldos/cargar" />
      </div>
      {!datos.length && <p>Todavía nadie tiene saldo.</p>}
      {datos.map((s) => (
        <div className="saldo-fila" key={s.beneficiarioId}>
          <button type="button" aria-expanded={abierto === s.beneficiarioId} onClick={() => setAbierto(abierto === s.beneficiarioId ? undefined : s.beneficiarioId)}>
            <span>
              <b>{s.nombre}</b>
              <span className="s">
                <NombreUnidad nombre={s.unidad} />
              </span>
            </span>
            <span className="n">{monto(s.saldo)}</span>
          </button>
          {abierto === s.beneficiarioId && <Detalle beneficiarioId={s.beneficiarioId} />}
        </div>
      ))}
    </section>
  )
}
