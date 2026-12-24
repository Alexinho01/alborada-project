import type { Saldo } from '../../beneficios'
import { monto } from '../../formato'

interface Props {
  persona: number
  saldos: Omit<Saldo, 'unidad'>[]
  elegido: number | undefined
  elegir: (beneficiarioId: number) => void
}

export default function UsarSaldo({ persona, saldos, elegido, elegir }: Props) {
  const hayHermanos = saldos.some((s) => s.beneficiarioId !== persona)
  return (
    <section className="caja">
      <h3 id="usar-saldo">Usar saldo</h3>
      {saldos.length ? (
        <div className="saldos" role="group" aria-labelledby="usar-saldo">
          <button type="button" aria-pressed={elegido === undefined} onClick={() => elegir(0)}>
            No usar saldo
          </button>
          {saldos.map((s) => (
            <button key={s.beneficiarioId} type="button" aria-pressed={elegido === s.beneficiarioId} onClick={() => elegir(s.beneficiarioId)}>
              <span>{s.beneficiarioId === persona ? 'Su saldo' : `Saldo de ${s.nombre}, su hermano o hermana (*)`}</span>
              <b>{monto(s.saldo)}</b>
            </button>
          ))}
        </div>
      ) : (
        <p className="s">No tiene saldo a favor.</p>
      )}
      {hayHermanos && <p className="s">(*) Usar el saldo de un hermano lo decide el Consejo.</p>}
    </section>
  )
}
