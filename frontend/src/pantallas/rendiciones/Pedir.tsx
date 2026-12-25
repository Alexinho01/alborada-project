import { useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import SinGuardar from '../../componentes/SinGuardar'
import Tope from '../../componentes/Tope'
import { leerMonto } from '../tesorero/leerMonto'
import '../../dirigentes.css'
import '../../rendiciones.css'

export default function Pedir() {
  const irA = useNavigate()
  const [valor, setValor] = useState('')
  const [motivo, setMotivo] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const errores = {
    valor: !leerMonto(valor) && 'Escribe el monto.',
    motivo: !motivo.trim() ? 'Explica para qué es.' : motivo.trim().length > 300 && 'Hasta 300 letras.',
  }
  const estado = (mensaje: string | false) => (revisado && mensaje ? { type: 'error' as const, message: mensaje } : undefined)

  async function mandar(e: React.FormEvent) {
    e.preventDefault()
    setRevisado(true)
    setError('')
    if (errores.valor || errores.motivo || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      await api('POST', '/api/solicitudes', { monto: leerMonto(valor), motivo: motivo.trim() })
      borrador.sinGuardar = ''
      irA('/rendiciones', { state: { aviso: 'Solicitud enviada al tesorero.' } })
    } catch (err) {
      setError((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <>
      <Tope titulo="Pedir más dinero">
        <Link className="lk" to="/rendiciones">Volver a Rendiciones</Link>
      </Tope>
      <form className="caja forma angosta-forma" onSubmit={mandar} noValidate>
        <SinGuardar hay={!!(valor || motivo)} aviso="Lo que escribiste en la solicitud se pierde." seguir="Seguir aquí" />
        <p className="ancho">Pídelo antes de comprar. El tesorero del grupo lo acepta o lo rechaza.</p>
        <TextInput label="Cuánto va a gastar la unidad" value={valor} onChange={setValor} status={estado(errores.valor)} autoComplete="off" />
        <div className="ancho">
          <TextInput label="Para qué" value={motivo} onChange={setMotivo} status={estado(errores.motivo)} autoComplete="off" />
        </div>
        {error && (
          <div className="ancho" role="alert">
            <Banner status="error" title={error} />
          </div>
        )}
        <div className="ancho acc">
          <Button type="submit" variant="primary" label="Enviar solicitud" isLoading={enviando} />
        </div>
      </form>
    </>
  )
}
