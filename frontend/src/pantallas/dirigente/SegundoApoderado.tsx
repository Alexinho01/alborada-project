import { useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import { cuerpoApoderado, problemasApoderado, sinApoderado, type Apoderado } from '../../componentes/dirigente/apoderado'
import CamposApoderado from '../../componentes/dirigente/CamposApoderado'
import Entrega from '../../componentes/dirigente/Entrega'
import SinGuardar from '../../componentes/SinGuardar'
import Tope from '../../componentes/Tope'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

export default function SegundoApoderado() {
  const { id } = useParams()
  const ficha = useCarga<{ nombre: string }>(`/api/beneficiarios/${id}`)
  const [datos, setDatos] = useState(sinApoderado)
  const [revisado, setRevisado] = useState(false)
  const [agregado, setAgregado] = useState<Apoderado>()
  const [fallo, setFallo] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  async function agregar(e: React.FormEvent) {
    e.preventDefault()
    setRevisado(true)
    setFallo('')
    if (Object.values(problemasApoderado(datos)).some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      const apoderado = await api<Apoderado>('POST', `/api/beneficiarios/${id}/apoderados`, cuerpoApoderado(datos))
      borrador.sinGuardar = ''
      setAgregado(apoderado)
    } catch (err) {
      setFallo((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <>
      <Tope titulo="Segundo apoderado" detalle={ficha.datos && `Para ${ficha.datos.nombre}`}>
        <Link className="lk" to={`/beneficiarios/${id}`}>Volver a la ficha</Link>
      </Tope>
      {agregado ? (
        <section className="caja angosta">
          <h2>{agregado.nombre} ya es su apoderado</h2>
          <Entrega apoderado={agregado} />
        </section>
      ) : (
        <form className="caja forma angosta" onSubmit={agregar} noValidate>
          <CamposApoderado datos={datos} cambiar={setDatos} revisado={revisado} />
          {(fallo || ficha.error) && (
            <div className="ancho" role="alert">
              <Banner status="error" title={fallo || ficha.error} />
            </div>
          )}
          <div className="ancho acc">
            <Button type="submit" variant="primary" label="Agregar apoderado" isLoading={enviando} />
          </div>
          <SinGuardar hay={Object.values(datos).some(Boolean)} aviso="Los datos del apoderado se van a perder." seguir="Seguir escribiendo" />
        </form>
      )}
    </>
  )
}
