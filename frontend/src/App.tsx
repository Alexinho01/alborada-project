import { useEffect, useState } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { api, cuandoVenzaLaSesion, ErrorApi } from './api'
import { Cargando, Fallo } from './componentes/Estados'
import Marco from './componentes/Marco'
import SinSesion from './componentes/SinSesion'
import CrearContrasena from './pantallas/CrearContrasena'
import Entrar from './pantallas/Entrar'
import Inicio from './pantallas/Inicio'
import MiCredencial from './pantallas/MiCredencial'
import MisBeneficiarios from './pantallas/MisBeneficiarios'
import type { Sesion } from './tipos'

export default function App() {
  // undefined: todavía no se sabe; null: sin sesión
  const [sesion, setSesion] = useState<Sesion | null>()
  const [error, setError] = useState('')
  const [vencida, setVencida] = useState(false)

  async function revisarSesion() {
    setError('')
    try {
      const actual = await api<Sesion>('GET', '/api/sesion')
      setSesion(actual)
      setVencida(false)
      return actual
    } catch (e) {
      if ((e as ErrorApi).status === 401) setSesion(null)
      else setError((e as ErrorApi).message)
      return null
    }
  }

  useEffect(() => {
    cuandoVenzaLaSesion(() => {
      // Las pantallas protegidas redirigen solas a Entrar
      setSesion(null)
      setVencida(true)
    })
    revisarSesion()
  }, [])

  function protegida(pantalla: (s: Sesion) => React.ReactNode) {
    if (error && sesion === undefined) {
      return (
        <SinSesion titulo="Sin conexión">
          <Fallo mensaje={error} reintentar={revisarSesion} />
        </SinSesion>
      )
    }
    if (sesion === undefined) {
      return (
        <SinSesion titulo="Un momento">
          <Cargando />
        </SinSesion>
      )
    }
    if (!sesion) return <Navigate to="/entrar" replace />
    // La llave hace que al cambiar de rol todo se cargue de nuevo
    return (
      <Marco key={sesion.rol} sesion={sesion} cambiar={setSesion}>
        {pantalla(sesion)}
      </Marco>
    )
  }

  return (
    <Routes>
      <Route path="/entrar" element={sesion ? <Navigate to="/" replace /> : <Entrar vencida={vencida} revisarSesion={revisarSesion} />} />
      <Route path="/crear-contrasena" element={<CrearContrasena revisarSesion={revisarSesion} />} />
      <Route path="/" element={protegida((s) => (s.rol === 'ROLE_APODERADO' ? <MisBeneficiarios /> : <Inicio sesion={s} />))} />
      <Route path="/mi-credencial" element={protegida(() => <MiCredencial />)} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
