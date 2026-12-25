import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Selector } from '@astryxdesign/core/Selector'
import { api, type ErrorApi } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import MisSolicitudes from '../../componentes/rendiciones/MisSolicitudes'
import SelectorMes from '../../componentes/rendiciones/SelectorMes'
import VerBoleta from '../../componentes/rendiciones/VerBoleta'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { conMayuscula, estados, haceMeses, nombreMes, type Rendicion } from '../../rendiciones'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../rendiciones.css'

function Devolucion({ datos: r, recargar }: { datos: Rendicion; recargar: () => void }) {
  const [error, setError] = useState('')
  const [aviso, setAviso] = useState('')
  const [guardando, setGuardando] = useState(false)
  const anio = hoyEnChile().slice(0, 4)

  async function elegir(id: string) {
    setError('')
    setAviso('')
    setGuardando(true)
    try {
      await api('PUT', '/api/rendiciones/tesorero-unidad', { usuarioId: Number(id) })
      setAviso('Tesorero de unidad guardado.')
      recargar()
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setGuardando(false)
  }

  return (
    <section className="caja">
      <h2>Devolución</h2>
      {r.transferencia && (
        <p>
          {r.transferencia.monto
            ? `${monto(r.transferencia.monto)} transferidos a ${r.transferencia.recibe} el ${fechaBreve(r.transferencia.fecha, anio)}.`
            : `El mes se cerró sin transferir el ${fechaBreve(r.transferencia.fecha, anio)}.`}
        </p>
      )}
      <p className="s">El tesorero del grupo hace una sola transferencia al mes, a:</p>
      <p>
        <b>{r.tesorero?.nombre ?? 'Todavía no hay tesorero de unidad'}</b>
        {r.tesorero && <span className="s bloque">Tesorero de unidad</span>}
      </p>
      {r.tesorero && !r.tesorero.vigente && <p className="rojo">Ya no es dirigente activo de la unidad. Hay que elegir a otra persona.</p>}
      {!r.tesorero?.vigente && !r.dirigentes.length && <p className="s">Lo elige el Responsable de Unidad.</p>}
      {!!r.dirigentes.length && (
        <Selector
          label={r.tesorero ? 'Cambiar' : 'Elegir'}
          placeholder="Elige a un dirigente"
          value={r.tesorero?.vigente ? String(r.tesorero.id) : ''}
          isDisabled={guardando}
          onChange={(v) => v && elegir(v)}
          options={r.dirigentes.map((d) => ({ value: String(d.id), label: d.nombre }))}
        />
      )}
      <p className="s" role="status">{aviso}</p>
      {error && (
        <div role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
    </section>
  )
}

function Mes({ mes }: { mes: string }) {
  const { datos: r, error, reintentar } = useCarga<Rendicion>(`/api/rendiciones/unidad?mes=${mes}`)
  const anio = hoyEnChile().slice(0, 4)

  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!r) return <Cargando />
  return (
    <>
      {r.recaudado !== null && (
        <section className="rep arriba-rend">
          <div className="caja tres-montos">
            {[
              ['Un tercio de las cuotas (*)', r.recaudado],
              ...(r.aporte ? [['Puso el grupo', r.aporte]] : []),
              ['Ya se devolvió por compras', r.gastado],
              ['Queda para la unidad', r.queda],
            ].map(([titulo, n]) => (
              <div key={titulo}>
                <span className="s">{titulo}</span>
                <p className="n">{monto(Number(n))}</p>
              </div>
            ))}
          </div>
        </section>
      )}
      <div className="plani">
        <div className="pila">
        <section className="caja">
          {!r.compras.length && <p>No hay compras en {nombreMes(mes)}.</p>}
          {r.compras.map((c) => (
            <div className="compra" key={c.id}>
              <VerBoleta id={c.id} que={c.que} />
              <div className="t">
                <b>{c.que}</b>
                <span className="s">{c.paraQue}</span>
                <span className="s">
                  {c.subidaPor}, {fechaBreve(c.fecha, anio)}
                </span>
                {c.motivo && <span className="rojo">{c.motivo}</span>}
              </div>
              <div className="est">
                <b>{monto(c.monto)}</b>
                <span className={estados[c.estado].clase}>{estados[c.estado].texto}</span>
              </div>
            </div>
          ))}
        </section>
        {r.recaudado !== null && <MisSolicitudes />}
        </div>
        <div className="pila">
          <Devolucion datos={r} recargar={reintentar} />
          <section className="caja">
            <h2>Plazo</h2>
            {r.abierto ? (
              <p>
                {conMayuscula(nombreMes(mes))} se rinde hasta el <b>{fechaBreve(r.plazo, anio)}</b>. Lo que no se rinde a tiempo no se devuelve.
              </p>
            ) : (
              <p>
                El plazo para rendir {nombreMes(mes)} terminó el {fechaBreve(r.plazo, anio)}.
              </p>
            )}
          </section>
          {r.recaudado !== null && (
            <section className="caja">
              <h2>¿No alcanza?</h2>
              <p>Si la unidad necesita gastar más de lo que tiene, pídelo antes de comprar.</p>
              <Button className="borde" label="Pedir más dinero" href="/rendiciones/pedir" />
            </section>
          )}
        </div>
      </div>
      {r.recaudado !== null && <p className="s nota">(*) Un tercio de las cuotas, como en 2025. El Consejo define los porcentajes.</p>}
    </>
  )
}

export default function MiUnidad() {
  const [parametros, setParametros] = useSearchParams()
  const [aviso] = useAviso()
  const mes = parametros.get('mes') || haceMeses(0)

  return (
    <>
      <Tope titulo="Rendiciones" detalle={`Compras de ${nombreMes(mes)}`} aviso={aviso}>
        <Button variant="primary" label="Agregar compra" href="/rendiciones/agregar" />
      </Tope>
      <SelectorMes valor={mes} cambiar={(m) => setParametros({ mes: m }, { replace: true })} />
      <Mes key={mes} mes={mes} />
    </>
  )
}
