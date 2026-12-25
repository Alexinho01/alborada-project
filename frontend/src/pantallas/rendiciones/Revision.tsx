import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { api, type ErrorApi } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import VerBoleta from '../../componentes/rendiciones/VerBoleta'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import Tope from '../../componentes/Tope'
import { fecha, fechaBreve, hoyEnChile, monto } from '../../formato'
import { estados, nombreMes, type Compra, type Rendicion } from '../../rendiciones'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../rendiciones.css'

const diaSiguiente = (iso: string) => new Date(Date.parse(iso) + 86_400_000).toISOString().slice(0, 10)

function Contenido({ r, recargar }: { r: Rendicion; recargar: () => void }) {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  const [rechazando, setRechazando] = useState<Compra>()
  const [confirmando, setConfirmando] = useState(false)
  const [dia, setDia] = useState(hoy)
  const [error, setError] = useState('')
  const [ocupado, setOcupado] = useState(false)
  const anio = hoy.slice(0, 4)
  const abierta = !r.transferencia
  const rechazado = r.compras.filter((c) => c.estado === 'RECHAZADO').reduce((s, c) => s + c.monto, 0)
  const quedaria = (r.queda ?? 0) - r.aceptado
  // Con 0 solo se cierra el mes
  const paga = r.aceptado > 0
  const porDirigente = Object.entries(
    r.compras.filter((c) => (abierta ? c.estado !== 'RECHAZADO' : c.estado === 'ACEPTADO')).reduce<Record<string, number>>((suma, c) => ({ ...suma, [c.subidaPor]: (suma[c.subidaPor] ?? 0) + c.monto }), {}),
  )
  const impide =
    hoy <= r.plazo
      ? `Se puede transferir desde el ${fecha(diaSiguiente(r.plazo))}.`
      : r.porRevisar
        ? `Falta revisar ${r.porRevisar} ${r.porRevisar === 1 ? 'compra' : 'compras'}.`
        : paga && !r.tesorero?.vigente
          ? 'La unidad debe elegir a su tesorero de unidad.'
          : quedaria < 0
            ? `Supera el dinero de la unidad por ${monto(-quedaria)}. La unidad puede pedir más dinero, o puedes rechazar una compra.`
            : ''

  async function hacer(accion: () => Promise<unknown>) {
    setError('')
    setOcupado(true)
    try {
      await accion()
      recargar()
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setOcupado(false)
  }

  const transferir = () => {
    setConfirmando(false)
    hacer(async () => {
      await api('POST', `/api/rendiciones/${r.unidadId}/${r.mes}/transferencia`, { fecha: dia })
      irA(`/rendiciones?mes=${r.mes}`, { state: { aviso: paga ? `Transferencia de ${monto(r.aceptado)} a ${r.tesorero!.nombre} registrada.` : 'Rendición cerrada sin transferir.' } })
    })
  }

  return (
    <div className="pagar revision">
      <section className="caja">
        {r.compras.map((c) => (
          <div className="compra" key={c.id}>
            <VerBoleta id={c.id} que={c.que} />
            <div className="t">
              <b>{c.que}</b>
              <span className="s">{c.paraQue}</span>
              <span className="s">
                {c.subidaPor}, {fechaBreve(c.fecha, anio)}
              </span>
              {c.motivo && <span className="rojo">Rechazada: {c.motivo}</span>}
            </div>
            <div className="est">
              <b>{monto(c.monto)}</b>
              <span className={estados[c.estado].clase}>{estados[c.estado].texto}</span>
            </div>
            {abierta && (
              <div className="medio" role="group" aria-label={`Revisar ${c.que}`}>
                <button type="button" aria-pressed={c.estado === 'ACEPTADO'} disabled={ocupado} onClick={() => c.estado !== 'ACEPTADO' && hacer(() => api('PUT', `/api/gastos/${c.id}/revision`, { aceptar: true }))}>
                  Aceptar
                </button>
                <button type="button" aria-pressed={c.estado === 'RECHAZADO'} disabled={ocupado} onClick={() => setRechazando(c)}>
                  Rechazar
                </button>
              </div>
            )}
          </div>
        ))}
        {!r.compras.length && <p>No hay compras en {nombreMes(r.mes)}.</p>}
      </section>
      <aside className="total">
        {r.transferencia ? (
          <>
            <span>
              {r.transferencia.monto ? `Transferido a ${r.transferencia.recibe} el ${fechaBreve(r.transferencia.fecha, anio)}` : `Cerrada sin transferir el ${fechaBreve(r.transferencia.fecha, anio)}`}
            </span>
            <p className="n">{monto(r.transferencia.monto)}</p>
          </>
        ) : (
          <>
            <span>Total aceptado</span>
            <p className="n">{monto(r.aceptado)}</p>
            <dl>
              {[
                ['Rechazado', rechazado],
                [`Tiene ${r.unidad}`, r.queda ?? 0],
                ['Le quedaría', quedaria],
              ].map(([nombre, valor]) => (
                <div key={nombre}>
                  <dt>{nombre}</dt>
                  <dd>{monto(Number(valor))}</dd>
                </div>
              ))}
            </dl>
          </>
        )}
        {!!porDirigente.length && (
          <div>
            <b>Lo que compró cada dirigente</b>
            <dl>
              {porDirigente.map(([nombre, valor]) => (
                <div key={nombre}>
                  <dt>{nombre}</dt>
                  <dd>{monto(valor)}</dd>
                </div>
              ))}
            </dl>
          </div>
        )}
        {abierta && !!r.compras.length && (impide ? (
          <p role="status">{impide}</p>
        ) : (
          <>
            {paga && (
              <p>
                Transfiere desde tu banco a <b>{r.tesorero!.nombre}</b>, tesorero de unidad. Después regístralo aquí.
              </p>
            )}
            <div className="fecha-total">
              <DateInput label="Fecha de la transferencia" value={dia as ISODateString} min={`${r.mes}-01` as ISODateString} max={hoy as ISODateString} onChange={(v) => setDia(v ?? '')} />
            </div>
            <Button label={paga ? 'Registrar transferencia' : 'Cerrar sin transferir'} isDisabled={!dia || ocupado} onClick={() => setConfirmando(true)} />
          </>
        ))}
        {error && (
          <div role="alert">
            <Banner status="error" title={error} />
          </div>
        )}
      </aside>
      {rechazando && (
        <DialogoMotivo
          titulo="¿Rechazar esta compra?"
          texto={`${rechazando.que}, ${monto(rechazando.monto)}. No se devolverá.`}
          accion="Rechazar"
          maximo={300}
          enviar={(motivo) => api('PUT', `/api/gastos/${rechazando.id}/revision`, { aceptar: false, motivo }).then(recargar)}
          cerrar={() => setRechazando(undefined)}
        />
      )}
      <AlertDialog
        isOpen={confirmando}
        onOpenChange={setConfirmando}
        title={paga ? `¿Registrar la transferencia de ${monto(r.aceptado)}?` : '¿Cerrar el mes sin transferir?'}
        description="Después no se pueden cambiar las compras de este mes."
        cancelLabel="Cancelar"
        actionLabel="Registrar"
        actionVariant="primary"
        onAction={transferir}
      />
    </div>
  )
}

export default function Revision() {
  const { unidadId = '', mes = '' } = useParams()
  const { datos, error, reintentar } = useCarga<Rendicion>(`/api/rendiciones/${encodeURIComponent(unidadId)}/${encodeURIComponent(mes)}`)
  const nombre = /^\d{4}-\d{2}$/.test(mes) ? nombreMes(mes) : mes

  return (
    <>
      <Tope titulo={datos ? `Rendición de ${datos.unidad}` : 'Rendición'} detalle={`Compras de ${nombre}`}>
        <Link className="lk" to={`/rendiciones?mes=${mes}`}>Volver a Rendiciones</Link>
      </Tope>
      {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : <Contenido r={datos} recargar={reintentar} />}
    </>
  )
}
