import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import FormaCuenta from '../../componentes/admin/FormaCuenta'
import EnlaceContrasena from '../../componentes/EnlaceContrasena'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { crearEnlace, estados, type Cuenta, type Enlace } from '../../cuentas'
import { fechaBreve, hoyEnChile } from '../../formato'
import { frase, type Registro } from '../../registro'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../admin.css'

function SusCambios({ id }: { id: number }) {
  const { datos, error, reintentar } = useCarga<Registro[]>(`/api/registro-cambios?usuarioId=${id}`)
  const anio = hoyEnChile().slice(0, 4)
  return (
    <section className="caja sus">
      <h2>Sus últimos cambios</h2>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : !datos.length ? (
        <p className="s">No ha hecho cambios.</p>
      ) : (
        <div>
          {datos.slice(0, 3).map((c, i) => (
            <div className="li" key={i}>
              <span>
                <b>{frase(c.accion)}</b>
                {c.detalle && <span className="s">{c.detalle}</span>}
                <span className="s">
                  {fechaBreve(c.fecha, anio)}, {c.fecha.slice(11, 16)}
                </span>
              </span>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}

function Contenido({ cuenta: c, unicoAdmin, recargar }: { cuenta: Cuenta; unicoAdmin: boolean; recargar: () => void }) {
  const [aviso, setAviso] = useState('')
  const [error, setError] = useState('')
  const [enlace, setEnlace] = useState<Enlace>()
  const [confirmando, setConfirmando] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const desactivada = c.estado === 'DESACTIVADA'

  async function hacer(accion: () => Promise<unknown>) {
    setAviso('')
    setError('')
    setOcupado(true)
    try {
      await accion()
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setOcupado(false)
  }

  const cambiarEstado = (activar: boolean) =>
    hacer(async () => {
      setConfirmando(false)
      await api(activar ? 'PUT' : 'DELETE', `/api/usuarios/${c.id}/activa`)
      // Al desactivar, los enlaces pendientes dejan de servir
      setEnlace(undefined)
      setAviso(activar ? 'Cuenta activada.' : 'Cuenta desactivada.')
      recargar()
    })

  return (
    <>
      <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
      {error && (
        <div role="alert" className="falla">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="plani">
        <FormaCuenta
          // Lo que se está escribiendo no se pierde al activar o desactivar
          key={JSON.stringify([c.nombre, c.correo, c.telefono, c.roles, c.unidadId])}
          cuenta={c}
          unicoAdmin={unicoAdmin}
          titulo={
            <>
              <div className="cab">
                <h2>Datos</h2>
                <span className={estados[c.estado].clase}>{estados[c.estado].texto}</span>
              </div>
              {unicoAdmin && <p className="res">Es la única cuenta de administrador. No se le puede quitar ese rol ni desactivar.</p>}
            </>
          }
          lista={() => {
            setAviso('Cambios guardados.')
            setEnlace(undefined)
            recargar()
          }}
        />
        <div className="pila">
          <section className="caja">
            <h2>Contraseña</h2>
            {enlace ? (
              <EnlaceContrasena nombre={c.nombre} {...enlace} />
            ) : (
              <>
                <p className="s">{c.estado === 'SIN_CONTRASENA' ? 'Todavía no la crea. Puedes darle otro enlace si el anterior venció.' : 'Si la olvidó, dale un enlace para crear otra. Nadie más la puede ver.'}</p>
                <Button className="borde" label="Crear enlace nuevo" isDisabled={desactivada || ocupado} onClick={() => hacer(async () => setEnlace(await crearEnlace(c.id)))} />
              </>
            )}
          </section>
          <section className="caja">
            <h2>{desactivada ? 'Cuenta desactivada' : 'Si deja el grupo'}</h2>
            <p className="s">{desactivada ? 'No puede entrar. Su historial se mantiene.' : 'Al desactivarla no podrá entrar. Sus pagos y cambios se mantienen.'}</p>
            {desactivada ? (
              <Button className="borde" label="Activar de nuevo" isDisabled={ocupado} onClick={() => cambiarEstado(true)} />
            ) : (
              <Button className="borde" label="Desactivar cuenta" isDisabled={unicoAdmin || ocupado} onClick={() => setConfirmando(true)} />
            )}
          </section>
          <SusCambios id={c.id} />
        </div>
      </div>
      <AlertDialog
        isOpen={confirmando}
        onOpenChange={setConfirmando}
        title={`¿Desactivar la cuenta de ${c.nombre}?`}
        description="Se cierra su sesión ahora mismo y no podrá volver a entrar. Puedes activarla de nuevo."
        cancelLabel="Cancelar"
        actionLabel="Desactivar"
        onAction={() => cambiarEstado(false)}
      />
    </>
  )
}

export default function CuentaPantalla() {
  const { id } = useParams()
  // La lista trae todo: no hay consulta de una sola cuenta
  const { datos, error, reintentar } = useCarga<Cuenta[]>('/api/usuarios')
  const cuenta = datos?.find((c) => c.id === Number(id))
  const admins = datos?.filter((c) => c.roles.includes('ROLE_ADMIN') && c.estado !== 'DESACTIVADA') ?? []

  return (
    <>
      <Tope titulo={cuenta?.nombre ?? 'Cuenta'} pestana="Cuenta">
        <Link className="lk" to="/cuentas">Volver a Cuentas</Link>
      </Tope>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : !cuenta ? (
        <p>No encontramos esta cuenta.</p>
      ) : (
        <Contenido key={cuenta.id} cuenta={cuenta} unicoAdmin={admins.length === 1 && admins[0].id === cuenta.id} recargar={reintentar} />
      )}
    </>
  )
}
