import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../../api'
import { cuantasObligatorias, type Vendedor, type Ventas } from '../../beneficios'
import { Cargando, Fallo } from '../../componentes/Estados'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import FilaVenta from '../../componentes/tesorero/FilaVenta'
import { NombreUnidad } from '../../componentes/tesorero/Planilla'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'

function textoAnular(p: Vendedor, obligatorias: number) {
  const baja = p.alSaldo > 0 ? `su saldo baja ${monto(p.alSaldo)}` : ''
  if (!obligatorias) return `El saldo de ${p.nombre} baja ${monto(p.alSaldo)}.`
  return `Lo obligatorio de ${p.nombre} vuelve a quedar pendiente${baja && ` y ${baja}`}.`
}

export default function AnotarVentas() {
  const { id } = useParams()
  const { datos, error, reintentar } = useCarga<Ventas>(`/api/beneficios/${encodeURIComponent(id!)}/ventas`)
  const [unidad, setUnidad] = useState('')
  const [aviso, setAviso] = useAviso()
  const [anulando, setAnulando] = useState<Vendedor>()
  const b = datos?.beneficio
  const unidades = [...new Set(datos?.personas.map((p) => p.unidad))]

  return (
    <>
      <Tope
        titulo={b?.nombre ?? 'Anotar ventas'}
        detalle={b && `${monto(b.valorVenta)} cada una, ${cuantasObligatorias(b.obligatorias)}. Plazo: ${fechaBreve(b.vence, hoyEnChile().slice(0, 4))}`}
        aviso={aviso}
      >
        <Link className="lk" to="/beneficios">
          Volver a Beneficios
        </Link>
      </Tope>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos || !b ? (
        <Cargando />
      ) : (
        <>
          <section className="caja tres3 resumen-ventas">
            {[
              ['Para el grupo', b.alGrupo],
              ['A saldos', b.aSaldos],
              ['Falta de lo obligatorio', (b.personas - b.pagaron) * b.valorVenta * b.obligatorias],
            ].map(([titulo, n]) => (
              <div key={titulo}>
                <span className="s">{titulo}</span>
                <p className="n">{monto(Number(n))}</p>
              </div>
            ))}
          </section>
          {unidades.length > 1 && (
            <div className="hojas" role="group" aria-label="Elegir unidad">
              {['', ...unidades].map((u) => (
                <button key={u} type="button" aria-pressed={unidad === u} onClick={() => setUnidad(u)}>
                  {u ? <NombreUnidad nombre={u} /> : 'Todos'}
                </button>
              ))}
            </div>
          )}
          <section className={unidades.length > 1 ? 'caja plan' : 'caja'}>
            {!datos.personas.length && <p>No hay beneficiarios en este beneficio.</p>}
            {datos.personas.map((p) => (
              <FilaVenta
                key={p.beneficiarioId}
                beneficio={b}
                persona={p}
                oculta={!!unidad && p.unidad !== unidad}
                verUnidad={!unidad}
                guardada={(texto) => {
                  setAviso(texto)
                  reintentar()
                }}
                recargar={reintentar}
                anular={() => setAnulando(p)}
              />
            ))}
          </section>
        </>
      )}
      {anulando && b && (
        <DialogoMotivo
          titulo="¿Anular esta venta?"
          texto={textoAnular(anulando, b.obligatorias)}
          accion="Anular"
          enviar={async (motivo) => {
            await api('POST', `/api/beneficios/${b.id}/ventas/${anulando.beneficiarioId}/anular`, { motivo })
            setAviso('Venta anulada.')
            reintentar()
          }}
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
