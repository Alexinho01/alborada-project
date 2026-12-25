import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { Fallo } from '../../componentes/Estados'
import FormaConBoleta from '../../componentes/rendiciones/FormaConBoleta'
import Tope from '../../componentes/Tope'
import { hoyEnChile, monto } from '../../formato'
import { useCarga } from '../../useCarga'
import { leerMonto } from '../tesorero/leerMonto'
import type { LoGastado } from './Gastos'
import '../../dirigentes.css'
import '../../rendiciones.css'

export default function NuevoGasto() {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  const cajas = useCarga<LoGastado>('/api/gastos')
  const [que, setQue] = useState('')
  const [valor, setValor] = useState('')
  const [fecha, setFecha] = useState(hoy)
  const [saleDe, setSaleDe] = useState('')
  const [revisado, setRevisado] = useState(false)
  const queda = saleDe === 'GRUPO' ? cajas.datos?.grupo.queda : saleDe === 'FORMACION' ? cajas.datos?.formacion.queda : undefined

  const errores = {
    que: !que.trim() ? 'Escribe en qué se gastó.' : que.trim().length > 200 && 'Hasta 200 letras.',
    valor: !leerMonto(valor) ? 'Escribe el monto.' : queda !== undefined && leerMonto(valor) > queda && `Supera lo que queda: ${monto(queda)}.`,
    fecha: (!fecha || fecha > hoy) && 'Elige una fecha hasta hoy.',
    saleDe: !saleDe && 'Elige de dónde sale el dinero.',
  }
  const estado = (mensaje: string | false) => (revisado && mensaje ? { type: 'error' as const, message: mensaje } : undefined)
  const opcion = (value: string, nombre: string, n?: number) => ({ value, label: n === undefined ? nombre : `${nombre}, quedan ${monto(n)}` })

  return (
    <>
      <Tope titulo="Registrar gasto">
        <Link className="lk" to="/gastos">Volver a Gastos</Link>
      </Tope>
      {cajas.error && <Fallo mensaje={cajas.error} reintentar={cajas.reintentar} />}
      <FormaConBoleta
        ruta="/api/gastos"
        enviar="Registrar gasto"
        escrito={!!(que || valor || saleDe)}
        datos={() => {
          setRevisado(true)
          return Object.values(errores).some(Boolean) ? null : { que: que.trim(), monto: leerMonto(valor), fecha, saleDe }
        }}
        listo={() => irA('/gastos', { state: { aviso: `Gasto de ${monto(leerMonto(valor))} registrado.` } })}
      >
        <div className="ancho">
          <TextInput label="En qué se gastó" value={que} onChange={setQue} status={estado(errores.que)} autoComplete="off" />
        </div>
        <TextInput label="Monto" value={valor} onChange={setValor} status={estado(errores.valor)} autoComplete="off" />
        <DateInput label="Fecha" value={(fecha || undefined) as ISODateString | undefined} max={hoy as ISODateString} onChange={(v) => setFecha(v ?? '')} status={estado(errores.fecha)} />
        <div className="ancho">
          <Selector
            label="De qué dinero sale"
            placeholder="Elige de dónde sale"
            value={saleDe}
            onChange={(v) => setSaleDe(v ?? '')}
            options={[opcion('GRUPO', 'Grupo', cajas.datos?.grupo.queda), opcion('FORMACION', 'Formación', cajas.datos?.formacion.queda)]}
            status={estado(errores.saleDe)}
          />
        </div>
      </FormaConBoleta>
    </>
  )
}
