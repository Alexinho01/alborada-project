import { useCallback } from 'react'
import { api } from '../api'
import type { Movimiento } from '../beneficios'
import { monto } from '../formato'
import type { ConDeudas } from '../resumen'
import { useCarga } from '../useCarga'
import { Fallo } from './Estados'
import Movimientos from './Movimientos'
import Unidad from './Unidad'

interface DeUno {
  saldo: number
  movimientos: Movimiento[]
}

// El saldo de cada beneficiario a la vista; no aparece si nunca tuvo
export default function SaldoAFavor({ personas }: { personas: ConDeudas[] }) {
  const ids = personas.map((p) => p.id).join()
  const pedir = useCallback(async () => {
    const lista = ids.split(',').map(async (id) => [id, await api<DeUno>('GET', `/api/beneficiarios/${id}/saldo`)] as const)
    return new Map(await Promise.all(lista))
  }, [ids])
  const { datos, error, reintentar } = useCarga(pedir)

  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  const conSaldo = personas.filter((p) => datos?.get(String(p.id))?.movimientos.length)
  if (!conSaldo.length) return null

  return (
    <section className="sf">
      <h2>Saldo a favor</h2>
      <p className="sf-nota">Lo que juntaron al vender más de lo obligatorio. Pídele al tesorero usarlo en un pago.</p>
      <div className="sf-cajas">
        {conSaldo.map((p) => {
          const { saldo, movimientos } = datos!.get(String(p.id))!
          return (
            <div className="sf-caja" key={p.id}>
              <h3>{p.nombre}</h3>
              <Unidad nombre={p.unidad} />
              <p className="sf-monto">{monto(saldo)}</p>
              <Movimientos lista={movimientos} />
            </div>
          )
        })}
      </div>
    </section>
  )
}
