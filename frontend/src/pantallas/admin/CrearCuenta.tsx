import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import type { ErrorApi } from '../../api'
import FormaCuenta from '../../componentes/admin/FormaCuenta'
import EnlaceContrasena from '../../componentes/EnlaceContrasena'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { crearEnlace, type Cuenta, type Enlace } from '../../cuentas'
import '../../dirigentes.css'
import '../../admin.css'

export default function CrearCuenta() {
  const [creada, setCreada] = useState<Cuenta>()
  const [enlace, setEnlace] = useState<Enlace>()
  const [error, setError] = useState('')

  // La cuenta ya quedó creada: si el enlace falla, se puede pedir de nuevo
  function pedir(cuenta: Cuenta) {
    setCreada(cuenta)
    setEnlace(undefined)
    setError('')
    crearEnlace(cuenta.id).then(setEnlace, (e: ErrorApi) => setError(e.message))
  }

  return (
    <>
      <Tope titulo="Crear cuenta">
        <Link className="lk" to="/cuentas">Volver a Cuentas</Link>
      </Tope>
      <div className="angosta">
        {creada ? (
          <section className="caja angosta">
            <h2 role="status">La cuenta de {creada.nombre} está lista</h2>
            {enlace ? <EnlaceContrasena nombre={creada.nombre} {...enlace} /> : error ? <Fallo mensaje={error} reintentar={() => pedir(creada)} /> : <Cargando />}
            <Button className="borde" label="Crear otra cuenta" onClick={() => setCreada(undefined)} />
          </section>
        ) : (
          <FormaCuenta lista={pedir} />
        )}
      </div>
    </>
  )
}
