import { useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import { cuerpoApoderado, problemasApoderado, sinApoderado, type Apoderado } from '../../componentes/dirigente/apoderado'
import CamposApoderado from '../../componentes/dirigente/CamposApoderado'
import Entrega from '../../componentes/dirigente/Entrega'
import { Cargando, Fallo } from '../../componentes/Estados'
import SinGuardar from '../../componentes/SinGuardar'
import Tope from '../../componentes/Tope'
import { deUnidad } from '../../dirigentes'
import { hoyEnChile } from '../../formato'
import { rutValido } from '../../rut'
import type { Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

interface Unidad {
  id: number
  nombre: string
}

interface Inscrito {
  id: number
  nombre: string
  unidad: string
  apoderado: Apoderado
}

const error = (mensaje: string) => (mensaje ? { type: 'error' as const, message: mensaje } : undefined)

// propia: la unidad del dirigente de unidad; los de grupo la eligen
function Forma({ unidades, propia, listo }: { unidades: Unidad[]; propia?: Unidad; listo: (i: Inscrito) => void }) {
  const hoy = hoyEnChile()
  const [nombre, setNombre] = useState('')
  const [rut, setRut] = useState('')
  const [nacimiento, setNacimiento] = useState('')
  const [direccion, setDireccion] = useState('')
  const [unidad, setUnidad] = useState(propia ? String(propia.id) : '')
  const [apoderado, setApoderado] = useState(sinApoderado)
  const [paso, setPaso] = useState(1)
  const [revisado, setRevisado] = useState(false)
  const [fallo, setFallo] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const problemas = {
    nombre: nombre.trim() ? '' : 'Escribe el nombre.',
    rut: rutValido(rut) ? '' : 'El RUT no es válido. Revisa el número y el dígito final.',
    nacimiento: !nacimiento || nacimiento > hoy ? 'Elige la fecha de nacimiento.' : '',
    unidad: unidad ? '' : 'Elige la unidad.',
  }
  const estado = (campo: keyof typeof problemas) => (revisado ? error(problemas[campo]) : undefined)
  const escrito = [nombre, rut, nacimiento, direccion, apoderado.nombre, apoderado.correo, apoderado.telefono, propia ? '' : unidad].some(Boolean)

  async function seguir(e: React.FormEvent) {
    e.preventDefault()
    setRevisado(true)
    setFallo('')
    if (paso === 1) {
      if (Object.values(problemas).some(Boolean)) return
      setRevisado(false)
      setPaso(2)
      return
    }
    if (Object.values(problemasApoderado(apoderado)).some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      const inscrito = await api<Inscrito>('POST', '/api/beneficiarios/inscribir', {
        nombre: nombre.trim(),
        rut: rut.trim(),
        fechaNacimiento: nacimiento,
        direccion: direccion.trim() || null,
        unidadId: Number(unidad),
        apoderado: cuerpoApoderado(apoderado),
      })
      borrador.sinGuardar = ''
      listo(inscrito)
    } catch (err) {
      setFallo((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <>
      <ol className="pasos">
        <li aria-current={paso === 1 ? 'step' : undefined}>1. Beneficiario</li>
        <li aria-current={paso === 2 ? 'step' : undefined}>2. Apoderado</li>
      </ol>
      <form className="caja forma" onSubmit={seguir} noValidate>
        {paso === 1 ? (
          <>
            <div className="ancho">
              <TextInput label="Nombre completo" value={nombre} onChange={setNombre} status={estado('nombre')} autoComplete="off" />
            </div>
            <TextInput label="RUT" value={rut} onChange={setRut} placeholder="12.345.678-5" status={estado('rut')} autoComplete="off" />
            <DateInput label="Fecha de nacimiento" value={(nacimiento || undefined) as ISODateString | undefined} max={hoy as ISODateString} onChange={(v) => setNacimiento(v ?? '')} status={estado('nacimiento')} />
            {!propia && (
              <div className="ancho">
                <Selector label="Unidad" placeholder="Elige" value={unidad} onChange={setUnidad} options={unidades.map((u) => ({ value: String(u.id), label: u.nombre }))} status={estado('unidad')} />
              </div>
            )}
            <div className="ancho">
              <TextInput label="Dirección (opcional)" value={direccion} onChange={setDireccion} autoComplete="off" />
            </div>
          </>
        ) : (
          <>
            <p className="res ancho">
              <b>{nombre.trim()}</b>, {unidades.find((u) => String(u.id) === unidad)?.nombre}
            </p>
            <CamposApoderado datos={apoderado} cambiar={setApoderado} revisado={revisado} />
          </>
        )}
        {fallo && (
          <div className="ancho" role="alert">
            <Banner status="error" title={fallo} />
          </div>
        )}
        <div className="ancho acc">
          <Button type="submit" variant="primary" label={paso === 1 ? 'Seguir con el apoderado' : 'Inscribir'} isLoading={enviando} />
          {paso === 2 && <button type="button" className="lk" onClick={() => { setPaso(1); setRevisado(false); setFallo('') }}>Volver al paso 1</button>}
        </div>
      </form>
      <SinGuardar hay={escrito} aviso="Los datos de la inscripción se van a perder." seguir="Seguir escribiendo" />
    </>
  )
}

function Pantalla({ sesion }: { sesion: Sesion }) {
  const irA = useNavigate()
  const { datos, error: fallo, reintentar } = useCarga<Unidad[]>('/api/unidades')
  const [inscrito, setInscrito] = useState<Inscrito>()
  const propia = datos?.find((u) => u.nombre === sesion.unidad)

  return (
    <>
      <Tope titulo={inscrito ? 'Inscripción lista' : 'Inscribir'}>
        <Link className="lk" to="/beneficiarios">Volver a Beneficiarios</Link>
      </Tope>
      {inscrito ? (
        <section className="caja angosta">
          <h2>
            {inscrito.nombre} quedó en {inscrito.unidad}
          </h2>
          <p className="s">Se crearon sus cobros.</p>
          <Entrega apoderado={inscrito.apoderado} />
          <div className="acc">
            <Link className="lk" to={`/beneficiarios/${inscrito.id}`}>Ver su ficha</Link>
            <button type="button" className="lk" onClick={() => irA('/beneficiarios/inscribir', { replace: true })}>Inscribir a otra persona</button>
          </div>
        </section>
      ) : fallo ? (
        <Fallo mensaje={fallo} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : deUnidad(sesion.rol) && !propia ? (
        <p>Todavía no tienes una unidad asignada. Pídesela al administrador.</p>
      ) : (
        <div className="angosta">
          <Forma unidades={datos} propia={deUnidad(sesion.rol) ? propia : undefined} listo={setInscrito} />
        </div>
      )}
    </>
  )
}

// Cada vez que se entra, el formulario parte vacío
export default function Inscribir({ sesion }: { sesion: Sesion }) {
  return <Pantalla key={useLocation().key} sesion={sesion} />
}
