import { useState } from 'react'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { CheckboxInput } from '@astryxdesign/core/CheckboxInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import { conUnidad, roles as todos, type Cuenta } from '../../cuentas'
import { celular } from '../../formato'
import { nombreRol } from '../../tipos'
import { useCarga } from '../../useCarga'
import { Fallo } from '../Estados'
import SinGuardar from '../SinGuardar'

interface Props {
  // Sin cuenta es una nueva
  cuenta?: Cuenta
  unicoAdmin?: boolean
  lista: (guardada: Cuenta) => void
  titulo?: React.ReactNode
}

export default function FormaCuenta({ cuenta, unicoAdmin, lista, titulo }: Props) {
  const inicial = {
    nombre: cuenta?.nombre ?? '',
    correo: cuenta?.correo ?? '',
    telefono: cuenta?.telefono ? celular(cuenta.telefono) : '',
    roles: cuenta?.roles ?? [],
    unidadId: cuenta?.unidadId ? String(cuenta.unidadId) : '',
  }
  const [f, setF] = useState(inicial)
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [quitando, setQuitando] = useState<string[]>()
  const unidades = useCarga<{ id: number; nombre: string }[]>('/api/unidades')
  const poner = (cambio: Partial<typeof inicial>) => setF((antes) => ({ ...antes, ...cambio }))

  const errores = {
    nombre: !f.nombre.trim() && 'Escribe el nombre.',
    correo: !f.correo.trim() && !f.telefono.trim() && 'Escribe el correo o el teléfono.',
    roles: !f.roles.length ? 'Elige al menos un rol.' : unicoAdmin && !f.roles.includes('ROLE_ADMIN') && 'Es la única cuenta de administrador. Dale ese rol a otra persona primero.',
    unidad: conUnidad(f.roles) && !f.unidadId && 'Elige la unidad.',
  }
  const estado = (mensaje: string | false) => (revisado && mensaje ? { type: 'error' as const, message: mensaje } : undefined)

  async function guardar() {
    setQuitando(undefined)
    setError('')
    setEnviando(true)
    try {
      const guardada = await api<Cuenta>(cuenta ? 'PUT' : 'POST', cuenta ? `/api/usuarios/${cuenta.id}` : '/api/usuarios', {
        nombre: f.nombre.trim(),
        correo: f.correo.trim() || null,
        telefono: f.telefono.trim() || null,
        roles: f.roles,
        unidadId: conUnidad(f.roles) ? Number(f.unidadId) : null,
      })
      borrador.sinGuardar = ''
      lista(guardada)
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setEnviando(false)
  }

  function enviar(e: React.FormEvent) {
    e.preventDefault()
    setRevisado(true)
    if (enviando || Object.values(errores).some(Boolean)) return
    const menos = inicial.roles.filter((r) => !f.roles.includes(r))
    if (menos.length) setQuitando(menos)
    else guardar()
  }

  return (
    <form className="caja forma-cuenta" onSubmit={enviar} noValidate>
      {titulo}
      <SinGuardar hay={JSON.stringify(f) !== JSON.stringify(inicial)} aviso="Lo que escribiste en la cuenta se pierde." seguir="Seguir aquí" />
      <div className="forma">
        <div className="ancho">
          <TextInput label="Nombre" value={f.nombre} onChange={(nombre) => poner({ nombre })} status={estado(errores.nombre)} autoComplete="off" />
        </div>
        <TextInput label="Correo" type="email" value={f.correo} onChange={(correo) => poner({ correo })} status={estado(errores.correo)} autoComplete="off" />
        <TextInput label="Teléfono" type="tel" value={f.telefono} onChange={(telefono) => poner({ telefono })} autoComplete="off" />
        <p className="s ancho">Basta con uno de los dos. Con eso entra a la app.</p>
      </div>
      <fieldset>
        <legend>
          <h2>Roles</h2>
        </legend>
        <p className="s">Puede tener más de uno y cambiar entre ellos al usar la app.</p>
        {todos
          .filter(([rol]) => rol !== 'ROLE_APODERADO' || inicial.roles.includes(rol))
          .map(([rol, que]) => (
            <div className="op" key={rol}>
              <CheckboxInput
                label={nombreRol[rol]}
                description={que}
                value={f.roles.includes(rol)}
                isDisabled={rol === 'ROLE_APODERADO'}
                onChange={(si) => poner({ roles: si ? [...f.roles, rol] : f.roles.filter((r) => r !== rol) })}
              />
            </div>
          ))}
        {revisado && errores.roles && <p className="rojo" role="alert">{errores.roles}</p>}
      </fieldset>
      {conUnidad(f.roles) &&
        (unidades.error ? (
          <Fallo mensaje={unidades.error} reintentar={unidades.reintentar} />
        ) : (
          <div className="elige-unidad">
            <Selector
              label="Unidad"
              placeholder="Elige la unidad"
              value={f.unidadId}
              onChange={(unidadId) => poner({ unidadId })}
              options={(unidades.datos ?? []).map((u) => ({ value: String(u.id), label: u.nombre }))}
              status={estado(errores.unidad)}
            />
          </div>
        ))}
      {!cuenta && <p className="s">Los apoderados no se crean aquí: su cuenta nace al inscribir a su beneficiario.</p>}
      {error && (
        <div role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="acc">
        <Button type="submit" variant="primary" label={cuenta ? 'Guardar cambios' : 'Crear cuenta'} isLoading={enviando} />
        {cuenta && <span className="s">Si le quitas un rol, deja de usarlo de inmediato.</span>}
      </div>
      <AlertDialog
        isOpen={!!quitando}
        onOpenChange={(abierto) => !abierto && setQuitando(undefined)}
        title={`¿Quitarle ${quitando?.map((r) => nombreRol[r]).join(' y ')}?`}
        description={`${cuenta?.nombre} deja de ver esa información ahora mismo.`}
        cancelLabel="Cancelar"
        actionLabel="Quitar y guardar"
        onAction={guardar}
      />
    </form>
  )
}
