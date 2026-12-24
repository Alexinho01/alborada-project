import { useEffect, useState } from 'react'
import { Navigate, Outlet, Route, Routes } from 'react-router'
import { api, cuandoVenzaLaSesion, ErrorApi } from './api'
import { Cargando, Fallo } from './componentes/Estados'
import Marco from './componentes/Marco'
import MarcoApoderado from './componentes/MarcoApoderado'
import SinSesion from './componentes/SinSesion'
import CrearContrasena from './pantallas/CrearContrasena'
import EditarNoticia from './pantallas/EditarNoticia'
import Entrar from './pantallas/Entrar'
import InicioAncho from './pantallas/InicioAncho'
import Inicio from './pantallas/Inicio'
import InicioApoderado from './pantallas/InicioApoderado'
import MiCredencial, { MiCredencialApoderado } from './pantallas/MiCredencial'
import Noticias from './pantallas/Noticias'
import Pagos from './pantallas/Pagos'
import PagosAncho from './pantallas/PagosAncho'
import Perfil from './pantallas/Perfil'
import PerfilAncho from './pantallas/PerfilAncho'
import type { Sesion } from './tipos'
import { useComputador } from './useComputador'

export default function App() {
  // undefined: todavía no se sabe; null: sin sesión
  const [sesion, setSesion] = useState<Sesion | null>()
  const [error, setError] = useState('')
  const [vencida, setVencida] = useState(false)
  const pc = useComputador()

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

  function protegidas() {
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
    const Contenedor = sesion.rol === 'ROLE_APODERADO' ? MarcoApoderado : Marco
    return (
      <Contenedor key={sesion.rol} sesion={sesion} cambiar={setSesion}>
        <Outlet />
      </Contenedor>
    )
  }

  const apoderado = sesion?.rol === 'ROLE_APODERADO'
  const soloApoderado = (pantalla: React.ReactNode) => (apoderado ? pantalla : <Navigate to="/" replace />)

  // Publican todos los roles menos el apoderado; el servidor lo revisa igual
  const editor = apoderado ? <Navigate to="/noticias" replace /> : <>{sesion && <EditarNoticia sesion={sesion} />}</>

  return (
    <Routes>
      <Route path="/entrar" element={sesion ? <Navigate to="/" replace /> : <Entrar vencida={vencida} revisarSesion={revisarSesion} />} />
      <Route path="/crear-contrasena" element={<CrearContrasena revisarSesion={revisarSesion} />} />
      <Route element={protegidas()}>
        <Route path="/" element={apoderado ? (pc ? <InicioAncho /> : <InicioApoderado />) : <>{sesion && <Inicio sesion={sesion} />}</>} />
        <Route path="/pagos" element={soloApoderado(pc ? <PagosAncho /> : <Pagos />)} />
        <Route path="/perfil" element={soloApoderado(pc ? <PerfilAncho /> : <Perfil />)} />
        <Route path="/noticias" element={<>{sesion && <Noticias sesion={sesion} />}</>} />
        <Route path="/noticias/nueva" element={editor} />
        <Route path="/noticias/:id/corregir" element={editor} />
        <Route path="/mi-credencial" element={apoderado ? <MiCredencialApoderado /> : <MiCredencial />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
