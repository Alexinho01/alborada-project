import { useState } from 'react'
import { useNavigate } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { api } from '../../api'
import { dia, loQuePasara, queEs, type CambiosPersona, type Tipo } from '../../cambios'
import { hoyEnChile } from '../../formato'
import LogoUnidad from '../LogoUnidad'
import DialogoNombre from './DialogoNombre'
import Dibujo from './Dibujos'

const unAnio = (hoy: string, cuanto: number) => `${Number(hoy.slice(0, 4)) + cuanto}-${hoy.slice(5) === '02-29' ? '02-28' : hoy.slice(5)}` as ISODateString

interface Props {
  id: number
  nombre: string
  unidad: string
  tipo: Tipo
  datos: CambiosPersona
  // El tesorero y el administrador lo marcan sin que nadie más confirme
  directo: boolean
  // A dónde se vuelve al terminar
  volver: string
}

export default function Pedir({ id, nombre, unidad, tipo, datos, directo, volver }: Props) {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  const [desde, setDesde] = useState(hoy)
  const [confirmando, setConfirmando] = useState(false)
  const conFecha = tipo !== 'UNIDAD'
  const queda = directo && conFecha
  const frases = loQuePasara(tipo, datos.efectos, desde, unidad, datos.siguiente)

  async function enviar() {
    await api('POST', `/api/beneficiarios/${id}/cambios`, conFecha ? { tipo, desde } : { tipo })
    const aviso = !conFecha
      ? `Pedido enviado a ${datos.siguiente}.`
      : !queda
        ? 'Pedido enviado al tesorero.'
        : desde > hoy
          ? `Listo. Rige desde el ${dia(desde)}.`
          : `Listo. ${queEs[tipo]} de ${nombre} confirmado.`
    irA(volver, { state: { aviso } })
  }

  return (
    <div className="caja cb-pedir">
      <Dibujo tipo={tipo} ancha />
      {conFecha ? (
        <DateInput label="¿Desde cuándo?" value={desde as ISODateString} min={unAnio(hoy, -1)} max={unAnio(hoy, 1)} onChange={(v) => v && setDesde(v)} />
      ) : (
        <p className="cb-ruta">
          <LogoUnidad unidad={unidad} />
          <b>{unidad}</b>
          <span aria-hidden>→</span>
          <span className="solo-lector">pasa a</span>
          <LogoUnidad unidad={datos.siguiente!} />
          <b>{datos.siguiente}</b>
        </p>
      )}
      <h2>Esto es lo que pasará</h2>
      <ul>
        {frases.map((f) => (
          <li key={f.texto} className={f.si ? 'si' : undefined}>
            <svg viewBox="0 0 24 24" role="img" aria-label={f.si ? 'Sí:' : 'Ojo:'}>
              <path d={f.si ? 'M5 12.5l4.5 4.5L19 7.5' : 'M7 7l10 10M17 7L7 17'} />
            </svg>
            <span>{f.texto}</span>
          </li>
        ))}
      </ul>
      <p className="s">
        {conFecha && 'No te pedimos la razón. '}
        {queda ? 'Al confirmar queda hecho.' : 'Puedes cancelarlo mientras no lo confirmen.'}
      </p>
      {frases.some((f) => f.texto.includes('(*)')) && <p className="s">(*) Lo define el Consejo.</p>}
      <div className="acc">
        <Button variant="primary" label="Seguir" onClick={() => setConfirmando(true)} />
      </div>
      {confirmando && (
        <DialogoNombre
          titulo={queda ? `¿Confirmar ${queEs[tipo].toLowerCase()} de ${nombre}?` : '¿Quieres enviar este pedido?'}
          nombre={nombre}
          accion={queda ? 'Confirmar' : 'Enviar'}
          enviar={enviar}
          cerrar={() => setConfirmando(false)}
        />
      )}
    </div>
  )
}
