import { useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import { cuerpoBeneficiario, problemasBeneficiario, type DatosBeneficiario } from '../../componentes/dirigente/beneficiario'
import CamposBeneficiario from '../../componentes/dirigente/CamposBeneficiario'
import { Cargando, Fallo } from '../../componentes/Estados'
import SinGuardar from '../../componentes/SinGuardar'
import Tope from '../../componentes/Tope'
import type { Lista, Persona } from '../../dirigentes'
import { hoyEnChile, rutConPuntos } from '../../formato'
import type { Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

function Forma({ persona, sesion }: { persona: Persona; sesion: Sesion }) {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  const [inicial] = useState<DatosBeneficiario>(() => ({
    nombre: persona.nombre,
    rut: persona.rut ? rutConPuntos(persona.rut) : '',
    nacimiento: persona.fechaNacimiento ?? '',
    direccion: persona.direccion ?? '',
  }))
  const [datos, setDatos] = useState(inicial)
  const tenia = { rut: !!persona.rut, nacimiento: !!persona.fechaNacimiento }
  const [revisado, setRevisado] = useState(false)
  const [errorRut, setErrorRut] = useState('')
  const [fallo, setFallo] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  async function guardar(e: React.FormEvent) {
    e.preventDefault()
    setRevisado(true)
    setFallo('')
    if (Object.values(problemasBeneficiario(datos, hoy, tenia)).some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      await api('PUT', `/api/beneficiarios/${persona.id}`, cuerpoBeneficiario(datos))
      borrador.sinGuardar = ''
      irA(`/beneficiarios/${persona.id}`, { state: { aviso: 'Cambios guardados.' } })
    } catch (err) {
      const { status, message } = err as ErrorApi
      if (status === 409 && message.includes('RUT')) setErrorRut(message)
      else setFallo(message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <div className="angosta">
      <form className="caja forma" onSubmit={guardar} noValidate>
        <CamposBeneficiario
          datos={datos}
          cambiar={(nuevo) => {
            if (nuevo.rut !== datos.rut) setErrorRut('')
            setDatos(nuevo)
          }}
          problemas={problemasBeneficiario(datos, hoy, tenia)}
          revisado={revisado}
          hoy={hoy}
          errorRut={errorRut}
        />
        <p className="s ancho">
          Aquí no se cambian los datos del apoderado: los corrige el administrador
          {sesion.rol === 'ROLE_ADMIN' ? <> en <Link to="/cuentas">Cuentas</Link></> : ''}.
        </p>
        {fallo && (
          <div className="ancho" role="alert">
            <Banner status="error" title={fallo} />
          </div>
        )}
        <div className="ancho acc">
          <Button type="submit" variant="primary" label="Guardar cambios" isLoading={enviando} />
          <Link className="lk" to={`/beneficiarios/${persona.id}`}>Cancelar</Link>
        </div>
      </form>
      <SinGuardar hay={JSON.stringify(datos) !== JSON.stringify(inicial)} aviso="Los cambios que hiciste se van a perder." seguir="Seguir escribiendo" />
    </div>
  )
}

export default function CorregirDatos({ sesion }: { sesion: Sesion }) {
  const { id } = useParams()
  const { datos, error, reintentar } = useCarga<Lista>('/api/lista')
  const persona = datos?.beneficiarios.find((p) => p.id === Number(id))

  return (
    <>
      <Tope titulo="Corregir datos" detalle={persona?.nombre}>
        <Link className="lk" to={`/beneficiarios/${id}`}>Volver a la ficha</Link>
      </Tope>
      {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : !persona ? <p>No encontramos a esta persona.</p> : <Forma key={persona.id} persona={persona} sesion={sesion} />}
    </>
  )
}
