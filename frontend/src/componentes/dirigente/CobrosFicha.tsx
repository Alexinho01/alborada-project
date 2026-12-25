import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { falta as faltaDe, sumaFalta } from '../../resumen'
import type { Deuda } from '../../tipos'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'

const estado = (d: Deuda) => (d.estado === 'PAGADO' ? ['et ok', 'Pagado'] : d.estado === 'PERDONADA' ? ['et', 'Perdonada'] : d.atrasada || d.estado === 'VENCIDA' ? ['et debe', d.atrasada ? 'Atrasado' : 'Vencida'] : ['et', 'Pendiente'])

const yaEsta = (d: Deuda) => d.estado === 'PAGADO' || d.estado === 'PERDONADA'

export default function CobrosFicha({ id }: { id: number }) {
  const { datos, error, reintentar } = useCarga<Deuda[]>(`/api/beneficiarios/${id}/deudas`)
  const hoy = hoyEnChile()
  // Primero lo que falta pagar
  const lista = (datos ?? []).filter((d) => d.estado !== 'ANULADA').sort((a, b) => Number(yaEsta(a)) - Number(yaEsta(b)) || a.vence.localeCompare(b.vence))
  const falta = lista.filter((d) => d.estado === 'PENDIENTE')

  return (
    <section className="caja">
      <div className="cab">
        <h2>Cobros</h2>
        {datos && (
          <span className="s">
            {falta.length ? (
              <>
                Por pagar: <b className={falta.some((d) => d.atrasada) ? 'rojo' : undefined}>{monto(sumaFalta(falta))}</b>
              </>
            ) : (
              'Al día'
            )}
          </span>
        )}
      </div>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : !lista.length ? (
        <p>No tiene cobros.</p>
      ) : (
        lista.map((d) => {
          const [clase, texto] = estado(d)
          return (
            <div key={d.id} className="li">
              <span>
                <b>{d.motivo}</b>
                <span className="s">Plazo: {fechaBreve(d.vence, hoy.slice(0, 4))}</span>
              </span>
              <span className="est">
                <b>{monto(d.estado === 'PENDIENTE' ? faltaDe(d) : d.monto)}</b>
                <span className={clase}>{texto}</span>
              </span>
            </div>
          )
        })
      )}
      <p className="s">Los pagos los registra el tesorero.</p>
    </section>
  )
}
