import { useRef, useState } from 'react'
import { flushSync } from 'react-dom'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { Heading } from '@astryxdesign/core/Text'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../api'
import { borrador } from '../borrador'
import CampoCelular from '../componentes/CampoCelular'
import CamposBeneficiario from '../componentes/dirigente/CamposBeneficiario'
import { Cargando, Fallo } from '../componentes/Estados'
import { cambioContacto, cuerpo, formulario, problemasHijo, problemasMios, type Formulario, type Hijo, type MisDatos } from '../componentes/familia/datos'
import Pagina from '../componentes/Pagina'
import SinGuardar from '../componentes/SinGuardar'
import { hoyEnChile } from '../formato'
import { useCarga } from '../useCarga'
import '../familia.css'

const error = (mensaje: string) => (mensaje ? { type: 'error' as const, message: mensaje } : undefined)

interface Props {
  // Antes de poder usar la app: solo pide lo que falta
  primera?: boolean
  alGuardar: () => Promise<void>
}

function Forma({ datos, primera, alGuardar }: Props & { datos: MisDatos }) {
  const [hoy] = useState(hoyEnChile)
  const [inicial, setInicial] = useState(() => formulario(datos, !!primera))
  // Al girar una tableta la pantalla se arma de nuevo: lo escrito sigue en memoria
  const [f, setF] = useState(() => (borrador.familia?.de === JSON.stringify(inicial) ? (borrador.familia.escrito as Formulario) : inicial))
  const [clave, setClave] = useState('')
  const [errorClave, setErrorClave] = useState('')
  const [errorRut, setErrorRut] = useState<{ id: number; mensaje: string }>()
  const [revisado, setRevisado] = useState(false)
  const [fallo, setFallo] = useState('')
  const [guardado, setGuardado] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)
  const forma = useRef<HTMLFormElement>(null)

  const escrito = JSON.stringify(f) !== JSON.stringify(inicial)
  borrador.familia = escrito ? { de: JSON.stringify(inicial), escrito: f } : null

  const pideClave = cambioContacto(inicial, f)
  const mios = problemasMios(f)
  const estado = (campo: keyof typeof mios) => (revisado ? error(mios[campo]) : undefined)
  const faltaClave = pideClave && !clave ? 'Escribe tu contraseña para cambiar tu celular o tu correo.' : ''

  function cambiar(cambios: Partial<Formulario>) {
    setF((antes) => ({ ...antes, ...cambios }))
    setGuardado(false)
  }

  function cambiarHijo(hijo: Hijo) {
    if (errorRut?.id === hijo.id) setErrorRut(undefined)
    cambiar({ hijos: f.hijos.map((h) => (h.id === hijo.id ? hijo : h)) })
  }

  const enfocarError = () => forma.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()

  async function guardar(e: React.FormEvent) {
    e.preventDefault()
    // Los errores tienen que estar pintados para llevar el foco al primero
    flushSync(() => {
      setRevisado(true)
      setFallo('')
      setGuardado(false)
    })
    const problemas = [mios, ...f.hijos.map((h) => problemasHijo(h, hoy))].flatMap(Object.values)
    if (problemas.some(Boolean) || faltaClave) return enfocarError()
    if (enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      await api('PUT', '/api/mis-datos', cuerpo(f, pideClave ? clave : null))
      borrador.sinGuardar = ''
      setInicial(f)
      setClave('')
      setRevisado(false)
      setGuardado(true)
      await alGuardar()
    } catch (err) {
      const { status, message } = err as ErrorApi
      const repetido = status === 409 && f.hijos.find((h) => message.includes(`RUT de ${h.nombre.trim()} ya`))
      if (status === 400 && message.includes('contraseña')) {
        flushSync(() => {
          setClave('')
          setErrorClave(message)
        })
        enfocarError()
      } else if (repetido) {
        flushSync(() => setErrorRut({ id: repetido.id, mensaje: message }))
        enfocarError()
      } else setFallo(message)
    }
    enCurso.current = false
    setEnviando(false)
  }

  return (
    <form ref={forma} className="fam" onSubmit={guardar} noValidate>
      <div className={f.hijos.length ? 'fam-tarjetas' : 'fam-tarjetas fam-sola'}>
        <Card padding={5}>
          <section className="fam-campos fam-una">
            <Heading level={2}>Tus datos</Heading>
            <TextInput label="Nombre y apellido" value={f.nombre} onChange={(nombre) => cambiar({ nombre })} status={estado('nombre')} autoComplete="off" />
            <TextInput label="RUT" placeholder="Por ejemplo, 12.345.678-5" value={f.rut} onChange={(rut) => cambiar({ rut })} status={estado('rut')} autoComplete="off" />
            <CampoCelular description="Son 9 números." value={f.celular} onChange={(celular) => cambiar({ celular })} status={estado('celular')} />
            <TextInput label="Correo, si tienes" type="email" value={f.correo} onChange={(correo) => cambiar({ correo })} status={estado('correo')} autoComplete="off" />
            {pideClave && (
              <TextInput
                label="Tu contraseña"
                type="password"
                description="La pedimos porque cambiaste tu celular o tu correo, que sirven para entrar a tu cuenta."
                value={clave}
                onChange={(v) => {
                  setClave(v)
                  setErrorClave('')
                }}
                status={error(errorClave || (revisado ? faltaClave : ''))}
                autoComplete="current-password"
              />
            )}
          </section>
        </Card>
        {!!f.hijos.length && (
          <div className="fam-hijos">
            {f.hijos.map((h) => {
              const problemas = problemasHijo(h, hoy)
              const de = (campo: 'nacionalidad' | 'genero') => (revisado ? error(problemas[campo]) : undefined)
              return (
                <Card key={h.id} padding={5}>
                  <section className="fam-campos">
                    <Heading level={2}>Datos de {inicial.hijos.find((i) => i.id === h.id)!.nombre.split(' ')[0]}</Heading>
                    <CamposBeneficiario datos={h} cambiar={cambiarHijo} problemas={problemas} revisado={revisado} hoy={hoy} errorRut={errorRut?.id === h.id ? errorRut.mensaje : undefined} etiquetaDireccion="Dirección, si quieres">
                      <TextInput label="Nacionalidad" value={h.nacionalidad} onChange={(nacionalidad) => cambiarHijo({ ...h, nacionalidad })} status={de('nacionalidad')} autoComplete="off" />
                      <TextInput label="Género" value={h.genero} onChange={(genero) => cambiarHijo({ ...h, genero })} status={de('genero')} autoComplete="off" />
                      <div className="ancho">
                        <TextInput label="Nombre social, si usa" value={h.nombreSocial} onChange={(nombreSocial) => cambiarHijo({ ...h, nombreSocial })} autoComplete="off" />
                      </div>
                    </CamposBeneficiario>
                  </section>
                </Card>
              )
            })}
          </div>
        )}
      </div>
      {fallo && (
        <div role="alert">
          <Banner status="error" title={fallo} />
        </div>
      )}
      <div role="status">{guardado && !primera && <Banner status="success" title="Guardamos los cambios." />}</div>
      <div>
        <Button type="submit" variant="primary" size="lg" label={primera ? 'Guardar y entrar' : 'Guardar cambios'} isLoading={enviando} />
      </div>
      <SinGuardar hay={escrito} aviso="Los datos que escribiste se van a perder." seguir="Seguir escribiendo" alSalir={() => (borrador.familia = null)} />
    </form>
  )
}

export default function DatosFamilia({ primera, alGuardar }: Props) {
  const { datos, error: fallo, reintentar } = useCarga<MisDatos>('/api/mis-datos')
  return (
    <Pagina
      titulo={primera ? 'Antes de empezar' : 'Mis datos'}
      detalle={primera ? 'Completa estos datos para entrar a la app. Después los puedes corregir.' : 'Si algo quedó mal escrito, corrígelo aquí.'}
      accion={!primera && <Button variant="secondary" label="Volver a Mi perfil" href="/perfil" />}
      ancha
    >
      {fallo ? <Fallo mensaje={fallo} reintentar={reintentar} /> : !datos ? <Cargando /> : <Forma datos={datos} primera={primera} alGuardar={alGuardar} />}
    </Pagina>
  )
}
