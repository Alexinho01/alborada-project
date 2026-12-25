import { useRef, useState } from 'react'
import { useLocation } from 'react-router'
import { flushSync } from 'react-dom'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import type { Apoderado } from '../../componentes/dirigente/apoderado'
import Inscrito from '../../componentes/dirigente/Inscrito'
import Muestra from '../../componentes/dirigente/Muestra'
import { Cargando, Fallo } from '../../componentes/Estados'
import SinGuardar from '../../componentes/SinGuardar'
import Tope from '../../componentes/Tope'
import { deUnidad } from '../../dirigentes'
import type { Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

interface Unidad {
  id: number
  nombre: string
}

interface Listo {
  nombre: string
  unidad: string
  apoderado: Apoderado
  correo: string | null
  telefono: string | null
}

const conApellido = (texto: string) => /\S\s+\S/.test(texto.trim())
const faltaNombre = (texto: string) => (conApellido(texto) ? '' : texto.trim() ? 'Falta el apellido.' : 'Escribe su nombre y apellido.')
// Solo los 9 números: el +56 ya está puesto
const soloNumeros = (texto: string) => texto.replace(/\D/g, '').replace(/^56(?=9)/, '').slice(0, 9)
const error = (mensaje: string) => (mensaje ? { type: 'error' as const, message: mensaje } : undefined)

// propia: la unidad del dirigente de unidad; los de grupo y el administrador la eligen
function Pantalla({ unidades, propia }: { unidades: Unidad[]; propia?: Unidad }) {
  const [elegida, setElegida] = useState(propia ? String(propia.id) : '')
  const [nombre, setNombre] = useState('')
  const [apoderado, setApoderado] = useState('')
  const [medio, setMedio] = useState('celular')
  const [celular, setCelular] = useState('')
  const [correo, setCorreo] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [fallo, setFallo] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [listo, setListo] = useState<Listo>()
  const enCurso = useRef(false)
  const forma = useRef<HTMLFormElement>(null)

  const porCorreo = medio === 'correo'
  const unidad = unidades.find((u) => String(u.id) === elegida)
  const problemas = {
    unidad: elegida ? '' : 'Elige la unidad.',
    nombre: faltaNombre(nombre),
    apoderado: faltaNombre(apoderado),
    celular: porCorreo || /^9\d{8}$/.test(celular) ? '' : 'Escribe los 9 números del celular. El primero es un 9.',
    correo: !porCorreo || /^\S+@\S+\.\S+$/.test(correo.trim()) ? '' : 'Escribe el correo completo, por ejemplo nombre@correo.cl',
  }
  const estado = (campo: keyof typeof problemas) => (revisado ? error(problemas[campo]) : undefined)
  const escrito = !listo && [nombre, apoderado, celular, correo, propia ? '' : elegida].some(Boolean)

  async function inscribir(e: React.FormEvent) {
    e.preventDefault()
    // Los errores tienen que estar pintados para llevar el foco al primero
    flushSync(() => {
      setRevisado(true)
      setFallo('')
    })
    if (Object.values(problemas).some(Boolean)) {
      forma.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
      return
    }
    if (enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    const contacto = { correo: porCorreo ? correo.trim() : null, telefono: porCorreo ? null : `+56${celular}` }
    try {
      const nuevo = await api<{ nombre: string; unidad: string; apoderado: Apoderado }>('POST', '/api/beneficiarios/inscribir', {
        nombre: nombre.trim(),
        unidadId: Number(elegida),
        apoderado: { nombre: apoderado.trim(), ...contacto },
      })
      borrador.sinGuardar = ''
      setListo({ ...nuevo, ...contacto })
    } catch (err) {
      setFallo((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <>
      <Tope titulo={listo || unidad ? `Inscribir en ${listo?.unidad ?? unidad!.nombre}` : 'Inscribir'} pestana="Inscribir" detalle={listo ? undefined : 'Anota estos tres datos. El resto lo completa su familia.'}>
        <Button variant="secondary" label="Volver a Beneficiarios" href="/beneficiarios" />
      </Tope>
      {listo ? (
        <Inscrito {...listo} />
      ) : (
        <div className="inscribir">
          <form ref={forma} className="caja" onSubmit={inscribir} noValidate>
            {!propia && <Selector label="Unidad" placeholder="Elige" value={elegida} onChange={setElegida} options={unidades.map((u) => ({ value: String(u.id), label: u.nombre }))} status={estado('unidad')} />}
            <TextInput label="Nombre y apellido de quien se inscribe" value={nombre} onChange={setNombre} status={estado('nombre')} autoComplete="off" />
            <TextInput label="Nombre y apellido de su apoderado o apoderada" value={apoderado} onChange={setApoderado} status={estado('apoderado')} autoComplete="off" />
            <div className="medio-envio">
              <span aria-hidden>¿Dónde le enviamos el enlace para entrar?</span>
              <SegmentedControl
                label="¿Dónde le enviamos el enlace para entrar?"
                layout="fill"
                size="lg"
                value={medio}
                onChange={(v) => {
                  setMedio(v)
                  setRevisado(false)
                }}
              >
                <SegmentedControlItem value="celular" label="A su celular" />
                <SegmentedControlItem value="correo" label="A su correo" />
              </SegmentedControl>
            </div>
            {porCorreo ? (
              <TextInput key="correo" label="Correo" type="email" description="Si ya tiene a alguien inscrito en el grupo, escribe el mismo correo." value={correo} onChange={setCorreo} status={estado('correo')} autoComplete="off" />
            ) : (
              <TextInput
                key="celular"
                label="Celular"
                type="tel"
                inputMode="numeric"
                description="Son 9 números. Si ya tiene a alguien inscrito en el grupo, escribe el mismo celular."
                placeholder="9 1234 5678"
                startIcon={<b>+56</b>}
                value={celular}
                onChange={(v) => setCelular(soloNumeros(v))}
                status={estado('celular')}
                autoComplete="off"
              />
            )}
            {fallo && (
              <div role="alert">
                <Banner status="error" title={fallo} />
              </div>
            )}
            <div>
              <Button type="submit" variant="primary" label="Inscribir" isLoading={enviando} />
            </div>
          </form>
          <aside aria-label="Muestra del mensaje">
            <h2>Así le llegará a su familia</h2>
            <Muestra porCorreo={porCorreo} apoderado={apoderado} beneficiario={nombre} unidad={unidad?.nombre ?? '(unidad)'} />
            <p>Al entrar crea su contraseña y completa el RUT, la fecha de nacimiento y los demás datos personales. Después llena la ficha médica.</p>
          </aside>
        </div>
      )}
      <SinGuardar hay={escrito} aviso="Los datos de la inscripción se van a perder." seguir="Seguir escribiendo" />
    </>
  )
}

function Inscripcion({ sesion }: { sesion: Sesion }) {
  const { datos, error: fallo, reintentar } = useCarga<Unidad[]>('/api/unidades')
  const propia = datos?.find((u) => u.nombre === sesion.unidad)

  if (fallo) return <Fallo mensaje={fallo} reintentar={reintentar} />
  if (!datos) return <Cargando />
  if (deUnidad(sesion.rol) && !propia) return <p>Todavía no tienes una unidad asignada. Pídesela al administrador.</p>
  return <Pantalla unidades={datos} propia={deUnidad(sesion.rol) ? propia : undefined} />
}

// Cada vez que se entra, el formulario parte vacío
export default function Inscribir({ sesion }: { sesion: Sesion }) {
  return <Inscripcion key={useLocation().key} sesion={sesion} />
}
