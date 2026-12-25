import { useState } from 'react'
import { Link } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import type { ErrorApi } from '../../api'
import Cambio from '../../componentes/admin/Cambio'
import EnlaceContrasena from '../../componentes/EnlaceContrasena'
import { Cargando, Fallo } from '../../componentes/Estados'
import { crearEnlace, grupos, rolesEnPalabras, type Cuenta, type Enlace } from '../../cuentas'
import type { Registro } from '../../registro'
import { useCarga } from '../../useCarga'
import Resumen from '../tesorero/Inicio'
import '../../dirigentes.css'
import '../../admin.css'

function CuentasDelInicio() {
  const cuentas = useCarga<Cuenta[]>('/api/usuarios')
  const cambios = useCarga<Registro[]>('/api/registro-cambios?pagina=0')
  const [nuevo, setNuevo] = useState<Enlace & { nombre: string }>()
  const [error, setError] = useState('')
  const activas = cuentas.datos?.filter((c) => c.estado !== 'DESACTIVADA') ?? []
  const faltan = activas.filter((c) => c.estado === 'SIN_CONTRASENA')

  async function pedir(c: Cuenta) {
    setError('')
    try {
      setNuevo({ ...(await crearEnlace(c.id)), nombre: c.nombre })
    } catch (e) {
      setError((e as ErrorApi).message)
    }
  }

  const estadoDe = cuentas.error ? <Fallo mensaje={cuentas.error} reintentar={cuentas.reintentar} /> : !cuentas.datos && <Cargando />

  return (
    <div className="g admin">
      <section>
        <div className="cab">
          <h2>Cuentas</h2>
          <Link to="/cuentas">Ver todas</Link>
        </div>
        {estadoDe ? (
          <div className="caja">{estadoDe}</div>
        ) : (
          <div className="caja burdeo">
            <p className="n">{activas.length}</p>
            <p>activas</p>
            {grupos.map(([titulo, es]) => (
              <div className="li" key={titulo}>
                <span>{titulo}</span>
                <b>{activas.filter(es).length}</b>
              </div>
            ))}
          </div>
        )}
      </section>
      <section className="dos">
        <div className="cab">
          <h2>Todavía no entran</h2>
        </div>
        <div className="caja">
          {error && <Banner status="error" title={error} />}
          {estadoDe ||
            (faltan.length ? (
              faltan.map((c) => (
                <div className="li" key={c.id}>
                  <Link className="lk0" to={`/cuentas/${c.id}`}>
                    <b>{c.nombre}</b>
                    <span className="s">{rolesEnPalabras(c.roles)}</span>
                  </Link>
                  <button type="button" className="lk" aria-label={`Nuevo enlace para ${c.nombre}`} onClick={() => pedir(c)}>
                    Nuevo enlace
                  </button>
                </div>
              ))
            ) : (
              <p>Todos crearon su contraseña.</p>
            ))}
        </div>
      </section>
      <section className="tres">
        <div className="cab">
          <h2>Últimos cambios</h2>
          <Link to="/registro">Ver todos</Link>
        </div>
        <div className="caja">
          {cambios.error ? (
            <Fallo mensaje={cambios.error} reintentar={cambios.reintentar} />
          ) : !cambios.datos ? (
            <Cargando />
          ) : !cambios.datos.length ? (
            <p>Todavía no hay cambios.</p>
          ) : (
            cambios.datos.slice(0, 4).map((c, i) => <Cambio key={i} cambio={c} />)
          )}
        </div>
      </section>
      {nuevo && (
        <Dialog isOpen onOpenChange={(abierto) => !abierto && setNuevo(undefined)} width={440} aria-label={`Enlace para ${nuevo.nombre}`}>
          <div className="dialogo">
            <h2>Enlace nuevo creado</h2>
            <p>El anterior ya no sirve.</p>
            <EnlaceContrasena {...nuevo} />
            <div className="acc">
              <Button variant="ghost" label="Cerrar" onClick={() => setNuevo(undefined)} />
            </div>
          </div>
        </Dialog>
      )}
    </div>
  )
}

export default function Inicio({ nombre }: { nombre: string }) {
  return <Resumen nombre={nombre} accion={<Button variant="primary" label="Crear cuenta" href="/cuentas/nueva" />} antes={<CuentasDelInicio />} />
}
