import { useEffect, useRef, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { prepararBoleta } from '../../boletas'
import { borrador } from '../../borrador'
import SinGuardar from '../SinGuardar'

interface Props {
  ruta: string
  enviar: string
  escrito: boolean
  // Devuelve null si falta algo
  datos: () => object | null
  listo: () => void
  children: React.ReactNode
}

export default function FormaConBoleta({ ruta, enviar, escrito, datos, listo, children }: Props) {
  const [boleta, setBoleta] = useState<File>()
  const [vista, setVista] = useState('')
  const [preparando, setPreparando] = useState(false)
  const [problema, setProblema] = useState('')
  const [error, setError] = useState('')
  const [subiendo, setSubiendo] = useState(false)
  const enCurso = useRef(false)
  const eleccion = useRef(0)

  useEffect(() => {
    if (!boleta?.type.startsWith('image/')) return setVista('')
    const url = URL.createObjectURL(boleta)
    setVista(url)
    return () => URL.revokeObjectURL(url)
  }, [boleta])

  async function elegir(archivo?: File) {
    const esta = ++eleccion.current
    setBoleta(undefined)
    setProblema('')
    if (!archivo) return
    setPreparando(true)
    try {
      const lista = await prepararBoleta(archivo)
      if (esta === eleccion.current) setBoleta(lista)
    } catch (e) {
      if (esta === eleccion.current) setProblema((e as Error).message)
    }
    if (esta === eleccion.current) setPreparando(false)
  }

  async function mandar(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    const campos = datos()
    if (!boleta && !preparando) setProblema((antes) => antes || 'Sube la foto de la boleta: sin ella no se puede enviar.')
    if (!campos || !boleta || enCurso.current) return
    enCurso.current = true
    setSubiendo(true)
    const cuerpo = new FormData()
    cuerpo.append('datos', new Blob([JSON.stringify(campos)], { type: 'application/json' }))
    cuerpo.append('boleta', boleta)
    try {
      await api('POST', ruta, cuerpo)
      borrador.sinGuardar = ''
      listo()
    } catch (err) {
      setError((err as ErrorApi).message)
      enCurso.current = false
      setSubiendo(false)
    }
  }

  return (
    <form className="caja forma angosta-forma" onSubmit={mandar} noValidate>
      <SinGuardar hay={escrito || !!boleta} aviso="Lo que escribiste y la boleta elegida se pierden." seguir="Seguir aquí" />
      {children}
      <div className="ancho campo-boleta">
        <label htmlFor="boleta">Foto o PDF de la boleta</label>
        <input id="boleta" type="file" accept="image/*,application/pdf" disabled={subiendo} aria-describedby="boleta-estado" onChange={(e) => elegir(e.target.files?.[0])} />
        <p id="boleta-estado" className={problema ? 'rojo' : 's'} role="status">
          {preparando ? 'Preparando la foto' : problema || (boleta ? (vista ? 'Así se va a subir.' : 'PDF listo para subir.') : 'Es obligatoria.')}
        </p>
        {vista && <img className="foto-boleta" src={vista} alt="Vista previa de la boleta" />}
      </div>
      {error && (
        <div className="ancho" role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="ancho acc">
        <Button type="submit" variant="primary" label={enviar} isLoading={subiendo} isDisabled={preparando} />
        <span className="s" role="status">{subiendo ? 'Subiendo la boleta' : ''}</span>
      </div>
    </form>
  )
}
