import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { api } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import VerBoleta from '../../componentes/rendiciones/VerBoleta'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import type { Caja } from '../../planilla'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../rendiciones.css'

export interface Gasto {
  id: number
  fecha: string
  que: string
  monto: number
  saleDe: 'GRUPO' | 'FORMACION' | 'COBRO'
  estado: 'ACEPTADO' | 'ANULADO'
  motivo: string | null
}

export interface LoGastado {
  grupo: Caja
  formacion: Caja
  gastos: Gasto[]
}

const de = { GRUPO: 'Grupo', FORMACION: 'Formación', COBRO: 'Campamento' }

function Lista({ datos, anular }: { datos: LoGastado; anular: (g: Gasto) => void }) {
  const [ver, setVer] = useState('')
  const anio = hoyEnChile().slice(0, 4)
  const visibles = datos.gastos.filter((g) => !ver || g.saleDe === ver)

  return (
    <>
      <section className="rep arriba-rend">
        <div className="caja cuatro-montos">
          {[
            ['Queda del grupo', datos.grupo.queda],
            ['Ya pagó el grupo', datos.grupo.gastado - (datos.grupo.aportes ?? 0)],
            ...(datos.grupo.aportes ? [['Se dio a las unidades', datos.grupo.aportes]] : []),
            ['Queda de formación', datos.formacion.queda],
            ['Ya se pagó en formación', datos.formacion.gastado],
          ].map(([titulo, n]) => (
            <div key={titulo}>
              <span className="s">{titulo}</span>
              <p className="n">{monto(Number(n))}</p>
            </div>
          ))}
        </div>
      </section>
      <div className="tabs" role="group" aria-label="Filtrar">
        {[['', 'Todos'], ...Object.entries(de)].map(([valor, texto]) => (
          <button key={valor} type="button" aria-pressed={ver === valor} onClick={() => setVer(valor)}>
            {texto}
          </button>
        ))}
      </div>
      <section className="caja">
        {visibles.map((g) => (
          <div className={g.estado === 'ANULADO' ? 'compra tachado' : 'compra'} key={g.id}>
            <VerBoleta id={g.id} que={g.que} />
            <div className="t">
              <b>{g.que}</b>
              <span className="s">
                {fechaBreve(g.fecha, anio)}, {g.saleDe === 'COBRO' ? 'de un campamento' : `sale de ${de[g.saleDe].toLowerCase()}`}
              </span>
              {g.estado === 'ANULADO' && <span className="s">Anulado: {g.motivo}</span>}
            </div>
            <div className="est">
              <b>{monto(g.monto)}</b>
              {g.estado !== 'ANULADO' && (
                <button type="button" className="lk" aria-label={`Anular ${g.que}`} onClick={() => anular(g)}>
                  Anular
                </button>
              )}
            </div>
          </div>
        ))}
        {!visibles.length && <p>Todavía no hay gastos aquí.</p>}
      </section>
      <p className="s nota">Los gastos de las unidades están en Rendiciones.{!!datos.grupo.aportes && ' Lo que se dio a las unidades es lo que el grupo puso al aceptar sus solicitudes.'}</p>
    </>
  )
}

export default function Gastos() {
  const { datos, error, reintentar } = useCarga<LoGastado>('/api/gastos')
  const [aviso, setAviso] = useAviso()
  const [anulando, setAnulando] = useState<Gasto>()

  return (
    <>
      <Tope titulo="Gastos" detalle="Lo que se paga con el dinero del grupo y de formación" aviso={aviso}>
        <Button variant="primary" label="Registrar gasto" href="/gastos/nuevo" />
      </Tope>
      {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : <Lista datos={datos} anular={setAnulando} />}
      {anulando && (
        <DialogoMotivo
          titulo="¿Anular este gasto?"
          texto={`${anulando.que}, ${monto(anulando.monto)}. ${anulando.saleDe === 'COBRO' ? 'Queda anotado como anulado en su campamento.' : `El dinero vuelve a ${anulando.saleDe === 'GRUPO' ? 'lo del grupo' : 'formación'}.`}`}
          accion="Anular"
          maximo={300}
          enviar={(motivo) =>
            api('POST', `/api/gastos/${anulando.id}/anular`, { motivo }).then(() => {
              setAviso('Gasto anulado.')
              reintentar()
            })
          }
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
