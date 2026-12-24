import { useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import type { Persona, Planilla } from '../../planilla'
import { useCarga } from '../../useCarga'
import { leerMonto } from './leerMonto'

function Forma({ personas }: { personas: Persona[] }) {
  const irA = useNavigate()
  const [quien, setQuien] = useState('')
  const [valor, setValor] = useState('')
  const [motivo, setMotivo] = useState('Saldo que traía de 2025')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  // Con un menos adelante se corrige lo cargado
  const resta = valor.trim().startsWith('-')
  const cuanto = leerMonto(valor.trim().replace(/^-/, '')) * (resta ? -1 : 1)
  const problema = {
    quien: quien ? '' : 'Elige a la persona.',
    monto: cuanto && Math.abs(cuanto) <= 99999999 ? '' : 'Escribe el saldo, sin decimales.',
    motivo: !motivo.trim() ? 'Escribe el motivo.' : motivo.trim().length > 200 ? 'El motivo puede tener hasta 200 letras.' : '',
  }
  const estado = (campo: keyof typeof problema) => (revisado && problema[campo] ? { type: 'error' as const, message: problema[campo] } : undefined)

  async function guardar(evento: React.FormEvent) {
    evento.preventDefault()
    setRevisado(true)
    setError('')
    if (Object.values(problema).some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      await api('POST', '/api/saldos', { beneficiarioId: Number(quien), monto: cuanto, motivo: motivo.trim() })
      irA('/beneficios?ver=saldos', { state: { aviso: `Saldo cargado a ${personas.find((p) => String(p.beneficiarioId) === quien)?.nombre}.` } })
    } catch (e) {
      setError((e as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <form className="caja forma" onSubmit={guardar} noValidate>
      <div className="ancho">
        <Selector
          label="Beneficiario"
          placeholder="Elige"
          options={personas.map((p) => ({ value: String(p.beneficiarioId), label: `${p.nombre}, ${p.unidad}` }))}
          value={quien || undefined}
          onChange={(v) => setQuien(v ?? '')}
          status={estado('quien')}
        />
      </div>
      <div>
        <TextInput label="Saldo que trae" value={valor} onChange={setValor} status={estado('monto')} />
        <p className="s">Para restar, escríbelo con un menos adelante.</p>
      </div>
      <div>
        <TextInput label="Motivo" value={motivo} onChange={setMotivo} status={estado('motivo')} />
        <p className="s">Lo verán sus apoderados.</p>
      </div>
      {error && (
        <div className="ancho" role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="ancho acc">
        <Button type="submit" variant="primary" label="Cargar saldo" isLoading={enviando} />
      </div>
    </form>
  )
}

export default function CargarSaldo() {
  const { datos, error, reintentar } = useCarga<Planilla>('/api/planilla')
  return (
    <>
      <Tope titulo="Cargar saldo anterior" detalle="Para pasar a la app lo que ya tenían en el Excel">
        <Link className="lk" to="/beneficios?ver=saldos">
          Volver a Saldos
        </Link>
      </Tope>
      {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : <Forma personas={datos.personas.filter((p) => p.beneficiarioId)} />}
    </>
  )
}
