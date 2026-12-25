import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { TextInput } from '@astryxdesign/core/TextInput'
import FormaConBoleta from '../../componentes/rendiciones/FormaConBoleta'
import Tope from '../../componentes/Tope'
import { hoyEnChile } from '../../formato'
import { haceMeses } from '../../rendiciones'
import { leerMonto } from '../tesorero/leerMonto'
import '../../dirigentes.css'
import '../../rendiciones.css'

export default function AgregarCompra() {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  // El mes anterior se acepta hasta el día 7
  const desde = `${haceMeses(Number(hoy.slice(8, 10)) <= 7 ? 1 : 0)}-01`
  const [que, setQue] = useState('')
  const [paraQue, setParaQue] = useState('')
  const [monto, setMonto] = useState('')
  const [fecha, setFecha] = useState('')
  const [revisado, setRevisado] = useState(false)

  const errores = {
    que: !que.trim() ? 'Escribe qué compraste.' : que.trim().length > 200 && 'Hasta 200 letras.',
    paraQue: !paraQue.trim() ? 'Explica para qué se usó.' : paraQue.trim().length > 300 && 'Hasta 300 letras.',
    monto: !leerMonto(monto) && 'Escribe el monto de la boleta.',
    fecha: (!fecha || fecha > hoy || fecha < desde) && 'Elige la fecha de la boleta, dentro del plazo.',
  }
  const estado = (mensaje: string | false) => (revisado && mensaje ? { type: 'error' as const, message: mensaje } : undefined)

  return (
    <>
      <Tope titulo="Agregar compra">
        <Link className="lk" to="/rendiciones">Volver a Rendiciones</Link>
      </Tope>
      <FormaConBoleta
        ruta="/api/rendiciones/compras"
        enviar="Enviar compra"
        escrito={!!(que || paraQue || monto || fecha)}
        datos={() => {
          setRevisado(true)
          return Object.values(errores).some(Boolean) ? null : { que: que.trim(), paraQue: paraQue.trim(), monto: leerMonto(monto), fecha }
        }}
        listo={() => irA(`/rendiciones?mes=${fecha.slice(0, 7)}`, { state: { aviso: 'Compra enviada al tesorero.' } })}
      >
        <div className="ancho">
          <TextInput label="Qué compraste" value={que} onChange={setQue} status={estado(errores.que)} autoComplete="off" />
        </div>
        <div className="ancho">
          <TextInput label="Para qué" value={paraQue} onChange={setParaQue} status={estado(errores.paraQue)} autoComplete="off" />
        </div>
        <TextInput label="Monto" value={monto} onChange={setMonto} status={estado(errores.monto)} autoComplete="off" />
        <DateInput label="Fecha de la boleta" value={(fecha || undefined) as ISODateString | undefined} min={desde as ISODateString} max={hoy as ISODateString} onChange={(v) => setFecha(v ?? '')} status={estado(errores.fecha)} />
      </FormaConBoleta>
    </>
  )
}
