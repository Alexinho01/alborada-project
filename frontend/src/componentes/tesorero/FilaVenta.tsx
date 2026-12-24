import { useRef, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import type { Beneficio, Vendedor } from '../../beneficios'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { mediosDirectos, nombreMedio, type MedioDirecto } from '../../planilla'
import { NombreUnidad } from './Planilla'

interface Props {
  beneficio: Beneficio
  persona: Vendedor
  // Oculta y no desmontada, para no perder lo escrito al cambiar de unidad
  oculta: boolean
  verUnidad: boolean
  guardada: (aviso: string) => void
  recargar: () => void
  anular: () => void
}

const conQue = { EFECTIVO: 'efectivo', TRANSFERENCIA: 'transferencia', SALDO: 'con saldo' }

export default function FilaVenta({ beneficio, persona, oculta, verUnidad, guardada, recargar, anular }: Props) {
  const [texto, setTexto] = useState('')
  const [medio, setMedio] = useState<MedioDirecto>()
  const [sumando, setSumando] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const { valorVenta, obligatorias } = beneficio
  const debe = valorVenta * obligatorias
  const conVenta = persona.alSaldo > 0
  const hecha = conVenta || persona.pagado
  const anotando = !hecha || (sumando && !conVenta)

  const vendidas = /^\s*\d+\s*$/.test(texto) && Number(texto) <= 10000 ? Number(texto) : 0
  const extra = Math.max(0, vendidas - obligatorias) * valorVenta
  // Con lo obligatorio ya pagado solo se recibe lo que vendió de más
  const yaPagado = persona.pagado
  const valida = vendidas > 0 && (!yaPagado || vendidas > obligatorias)

  function resultado() {
    if (!vendidas) return ''
    if (yaPagado && !valida) return `Ya pagó las ${obligatorias}. Anota el total que vendió, si fue más.`
    const recibe = yaPagado ? extra : debe + extra
    const reparto = !obligatorias || yaPagado
      ? `${monto(extra)} a su saldo`
      : vendidas < obligatorias
        ? `${monto(debe)} al grupo. Vendió menos, pero igual paga las ${obligatorias}`
        : `${monto(debe)} al grupo${extra ? ` y ${monto(extra)} a su saldo` : ''}`
    return `Recibes ${monto(recibe)}: ${reparto}`
  }

  async function guardar(evento: React.FormEvent) {
    evento.preventDefault()
    if (enCurso.current || !valida || !medio) return
    enCurso.current = true
    setEnviando(true)
    setError('')
    try {
      const r = await api<{ alGrupo: number; alSaldo: number }>('POST', `/api/beneficios/${beneficio.id}/ventas`, { beneficiarioId: persona.beneficiarioId, vendidas, medio })
      setTexto('')
      setMedio(undefined)
      setSumando(false)
      const partes = [r.alGrupo > 0 && `${monto(r.alGrupo)} al grupo`, r.alSaldo > 0 && `${monto(r.alSaldo)} a su saldo`]
      guardada(`${persona.nombre}: ${partes.filter(Boolean).join(' y ')}.`)
    } catch (e) {
      setError((e as ErrorApi).message)
      if ((e as ErrorApi).status === 409) recargar()
    }
    enCurso.current = false
    setEnviando(false)
  }

  const quien = (
    <div className="quien">
      <b>{persona.nombre}</b>
      <span className="s">
        {verUnidad ? <NombreUnidad nombre={persona.unidad} /> : persona.fecha && fechaBreve(persona.fecha, hoyEnChile().slice(0, 4))}
        {anotando && debe > 0 && !yaPagado && `${verUnidad ? ', ' : ''}debe ${monto(debe)}`}
      </span>
    </div>
  )
  const fallo = error && (
    <div role="alert">
      <Banner status="error" title={error} />
    </div>
  )

  if (!anotando) {
    const como = persona.medio ? `, ${conQue[persona.medio]}` : ''
    return (
      <div className="venta lista" hidden={oculta}>
        {quien}
        <div className="hecho">
          {conVenta ? (
            <>
              <p>
                <b>{persona.vendidas} vendidas</b>
                {como}
              </p>
              <p className="s">
                {persona.pagado && `${monto(debe)} al grupo y `}
                <b>{monto(persona.alSaldo)} a su saldo</b>
              </p>
            </>
          ) : (
            <p>
              <b>Pagó lo obligatorio</b>
              {como}
            </p>
          )}
        </div>
        <span className="acc">
          {!conVenta && (
            <button type="button" className="lk" onClick={() => setSumando(true)} aria-label={`Vendió más: ${persona.nombre}`}>
              Vendió más
            </button>
          )}
          <button type="button" className="lk" onClick={anular} aria-label={`Anular la venta de ${persona.nombre}`}>
            Anular
          </button>
        </span>
      </div>
    )
  }

  return (
    <form className="venta" hidden={oculta} onSubmit={guardar} aria-label={persona.nombre} noValidate>
      {quien}
      <div className="campo">
        <TextInput label="Vendió" value={texto} onChange={setTexto} inputMode="numeric" />
      </div>
      <div className="medio" role="group" aria-label={`Cómo pagó ${persona.nombre}`}>
        {mediosDirectos.map((m) => (
          <button key={m} type="button" aria-pressed={medio === m} onClick={() => setMedio(m)}>
            {nombreMedio[m]}
          </button>
        ))}
      </div>
      <Button className="btn-guardar" type="submit" variant="primary" label="Guardar" isDisabled={!valida || !medio} isLoading={enviando} />
      <div className="ancho">
        <p className="s" role="status">
          {resultado()}
        </p>
        {fallo}
      </div>
    </form>
  )
}
