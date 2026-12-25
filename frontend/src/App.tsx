import { lazy, Suspense, useEffect, useState } from 'react'
import { Navigate, Outlet, Route, Routes, useNavigate } from 'react-router'
import { api, cuandoFaltenDatos, cuandoVenzaLaSesion, ErrorApi } from './api'
import { Cargando, Fallo } from './componentes/Estados'
import MarcoAncho from './componentes/MarcoAncho'
import MarcoApoderado, { useApoderado } from './componentes/MarcoApoderado'
import SinSesion from './componentes/SinSesion'
import CrearContrasena from './pantallas/CrearContrasena'
import DatosFamilia from './pantallas/DatosFamilia'
import EditarNoticia from './pantallas/EditarNoticia'
import Entrar from './pantallas/Entrar'
import InicioAncho from './pantallas/InicioAncho'
import InicioApoderado from './pantallas/InicioApoderado'
import MiCredencial, { MiCredencialApoderado } from './pantallas/MiCredencial'
import Noticias from './pantallas/Noticias'
import Pagos from './pantallas/Pagos'
import PagosAncho from './pantallas/PagosAncho'
import Perfil from './pantallas/Perfil'
import PerfilAncho from './pantallas/PerfilAncho'
import { deUnidad, esDirigente, veAtrasados } from './dirigentes'
import type { Sesion } from './tipos'
import { useComputador } from './useComputador'

// Aparte, para no agrandar lo que baja una familia
const MarcoLateral = lazy(() => import('./componentes/MarcoLateral'))
const Resumen = lazy(() => import('./pantallas/tesorero/Inicio'))
const Beneficiarios = lazy(() => import('./pantallas/tesorero/Beneficiarios'))
const PagosHechos = lazy(() => import('./pantallas/tesorero/Pagos'))
const RegistrarPago = lazy(() => import('./pantallas/tesorero/RegistrarPago'))
const Cobros = lazy(() => import('./pantallas/tesorero/Cobros'))
const EditarCobro = lazy(() => import('./pantallas/tesorero/EditarCobro'))
const Valores = lazy(() => import('./pantallas/tesorero/Valores'))
const Beneficios = lazy(() => import('./pantallas/tesorero/Beneficios'))
const EditarBeneficio = lazy(() => import('./pantallas/tesorero/EditarBeneficio'))
const AnotarVentas = lazy(() => import('./pantallas/tesorero/AnotarVentas'))
const CargarSaldo = lazy(() => import('./pantallas/tesorero/CargarSaldo'))

const Campamentos = lazy(() => import('./pantallas/campamentos/Lista'))
const EditarCampamento = lazy(() => import('./pantallas/campamentos/Editar'))
const VerCampamento = lazy(() => import('./pantallas/campamentos/Ver'))
const CostosCampamento = lazy(() => import('./pantallas/campamentos/Costos'))

const InicioAdmin = lazy(() => import('./pantallas/admin/Inicio'))
const Cuentas = lazy(() => import('./pantallas/admin/Cuentas'))
const CrearCuenta = lazy(() => import('./pantallas/admin/CrearCuenta'))
const Cuenta = lazy(() => import('./pantallas/admin/Cuenta'))
const Registro = lazy(() => import('./pantallas/admin/Registro'))

const MisRendiciones = lazy(() => import('./pantallas/rendiciones/MiUnidad'))
const AgregarCompra = lazy(() => import('./pantallas/rendiciones/AgregarCompra'))
const Pedir = lazy(() => import('./pantallas/rendiciones/Pedir'))
const Rendiciones = lazy(() => import('./pantallas/rendiciones/Todas'))
const Revision = lazy(() => import('./pantallas/rendiciones/Revision'))
const Gastos = lazy(() => import('./pantallas/rendiciones/Gastos'))
const NuevoGasto = lazy(() => import('./pantallas/rendiciones/NuevoGasto'))

const Calendario = lazy(() => import('./pantallas/Calendario'))
const InicioDirigente = lazy(() => import('./pantallas/dirigente/Inicio'))
const Lista = lazy(() => import('./pantallas/dirigente/Beneficiarios'))
const Ficha = lazy(() => import('./pantallas/dirigente/Ficha'))
const CorregirDatos = lazy(() => import('./pantallas/dirigente/CorregirDatos'))
const CambiosDeUno = lazy(() => import('./pantallas/cambios/DeUnaPersona'))
const PorResponder = lazy(() => import('./pantallas/cambios/PorResponder'))
const Asistencia = lazy(() => import('./pantallas/dirigente/Asistencia'))
const PasarLista = lazy(() => import('./pantallas/dirigente/PasarLista'))

// El apoderado ve las unidades de sus beneficiarios
function CalendarioApoderado({ sesion }: { sesion: Sesion }) {
  const { personas } = useApoderado()
  return (
    <Suspense fallback={<Cargando />}>
      <Calendario sesion={sesion} titulo="Calendario" unidades={[...new Set(personas.datos?.map((p) => p.unidad))]} />
    </Suspense>
  )
}

// Al corregir se vuelven a pedir el nombre de la cuenta y los de sus beneficiarios
function MisDatosApoderado({ revisarSesion }: { revisarSesion: () => Promise<unknown> }) {
  const { personas } = useApoderado()
  return (
    <DatosFamilia
      alGuardar={async () => {
        personas.reintentar()
        await revisarSesion()
      }}
    />
  )
}

const Inscribir = lazy(() => import('./pantallas/dirigente/Inscribir'))
const SegundoApoderado = lazy(() => import('./pantallas/dirigente/SegundoApoderado'))
const Atrasados = lazy(() => import('./pantallas/dirigente/Atrasados'))

const conPlata = (rol?: string) => rol === 'ROLE_TESORERO' || rol === 'ROLE_ADMIN'

export default function App() {
  // undefined: todavía no se sabe; null: sin sesión
  const [sesion, setSesion] = useState<Sesion | null>()
  const [error, setError] = useState('')
  const [vencida, setVencida] = useState(false)
  const pc = useComputador()
  const irA = useNavigate()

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
    cuandoFaltenDatos(revisarSesion)
    revisarSesion()
  }, [])

  // Recién guardados sus datos: si la sesión no llega, queda en la misma pantalla
  async function entrar() {
    irA('/')
    if (!(await revisarSesion())) throw new ErrorApi(0, 'Guardamos tus datos, pero no pudimos entrar. Recarga la página.')
  }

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
    // En cualquier ruta, y sin pedir nada más, hasta que complete sus datos
    if (sesion.faltanDatos && sesion.rol === 'ROLE_APODERADO') {
      return (
        <MarcoAncho sesion={sesion} cambiar={setSesion} actual="" paginas={[]}>
          <DatosFamilia primera alGuardar={entrar} />
        </MarcoAncho>
      )
    }
    // La llave hace que al cambiar de rol todo se cargue de nuevo
    const Contenedor = sesion.rol === 'ROLE_APODERADO' ? MarcoApoderado : MarcoLateral
    return (
      <Suspense fallback={<Cargando />}>
        <Contenedor key={sesion.rol} sesion={sesion} cambiar={setSesion}>
          <Outlet />
        </Contenedor>
      </Suspense>
    )
  }

  const apoderado = sesion?.rol === 'ROLE_APODERADO'
  const soloApoderado = (pantalla: React.ReactNode) => (apoderado ? pantalla : <Navigate to="/" replace />)

  const tesorero = conPlata(sesion?.rol)
  const soloTesorero = (pantalla: React.ReactNode) => (tesorero ? pantalla : <Navigate to="/" replace />)

  const admin = sesion?.rol === 'ROLE_ADMIN'
  const soloAdmin = (pantalla: React.ReactNode) => (admin ? pantalla : <Navigate to="/" replace />)

  const comite = sesion?.rol === 'ROLE_COMITE'
  const dirigente = esDirigente(sesion?.rol)
  const soloDirigente = (pantalla: React.ReactNode) => (dirigente ? pantalla : <Navigate to="/" replace />)
  const unidad = !!sesion && deUnidad(sesion.rol)
  const soloUnidad = (pantalla: React.ReactNode) => (unidad ? pantalla : <Navigate to="/" replace />)
  // El Asistente de Unidad no pide ni responde cambios; el apoderado y el comité tampoco
  const conCambios = !!sesion && (tesorero || (dirigente && sesion.rol !== 'ROLE_ASISTENTE_UNIDAD'))
  // El comité solo tiene el calendario y su credencial
  const menosComite = (pantalla: React.ReactNode) => (comite ? <Navigate to="/" replace /> : pantalla)

  function portada() {
    if (!sesion) return null
    if (apoderado) return pc ? <InicioAncho /> : <InicioApoderado />
    if (comite) return <Calendario sesion={sesion} titulo="Planificación" />
    if (admin) return <InicioAdmin nombre={sesion.nombre} />
    return tesorero ? <Resumen nombre={sesion.nombre} /> : <InicioDirigente sesion={sesion} />
  }

  // Publican todos los roles menos el apoderado y el comité; el servidor lo revisa igual
  const editor = apoderado || comite ? <Navigate to="/noticias" replace /> : <>{sesion && <EditarNoticia sesion={sesion} />}</>

  return (
    <Routes>
      <Route path="/entrar" element={sesion ? <Navigate to="/" replace /> : <Entrar vencida={vencida} revisarSesion={revisarSesion} />} />
      <Route path="/crear-contrasena" element={<CrearContrasena revisarSesion={revisarSesion} />} />
      <Route element={protegidas()}>
        <Route path="/" element={portada()} />
        <Route path="/pagos" element={tesorero ? <PagosHechos /> : soloApoderado(pc ? <PagosAncho /> : <Pagos />)} />
        <Route path="/pagos/registrar" element={soloTesorero(<RegistrarPago />)} />
        <Route path="/beneficiarios" element={sesion && dirigente ? <Lista sesion={sesion} /> : soloTesorero(<Beneficiarios fichas={admin} />)} />
        <Route path="/beneficiarios/:id" element={sesion && (dirigente || admin) ? <Ficha sesion={sesion} /> : <Navigate to="/" replace />} />
        <Route path="/beneficiarios/:id/corregir" element={sesion && (dirigente || admin) ? <CorregirDatos sesion={sesion} /> : <Navigate to="/" replace />} />
        <Route path="/beneficiarios/:id/cambios" element={sesion && conCambios ? <CambiosDeUno sesion={sesion} /> : <Navigate to="/" replace />} />
        <Route path="/cambios" element={sesion && conCambios ? <PorResponder sesion={sesion} /> : <Navigate to="/" replace />} />
        <Route path="/beneficiarios/inscribir" element={sesion && (dirigente || admin) ? <Inscribir sesion={sesion} /> : <Navigate to="/" replace />} />
        <Route path="/beneficiarios/:id/apoderado" element={soloDirigente(sesion && deUnidad(sesion.rol) ? <SegundoApoderado /> : <Navigate to="/beneficiarios" replace />)} />
        <Route path="/atrasados" element={sesion && veAtrasados(sesion.rol) ? <Atrasados sesion={sesion} /> : <Navigate to="/" replace />} />
        <Route path="/asistencia" element={soloDirigente(sesion && <Asistencia sesion={sesion} />)} />
        <Route path="/asistencia/:fecha" element={soloDirigente(sesion && deUnidad(sesion.rol) ? <PasarLista /> : <Navigate to="/asistencia" replace />)} />
        <Route path="/planificacion" element={soloDirigente(sesion && <Calendario sesion={sesion} titulo="Planificación" />)} />
        <Route
          path="/calendario"
          element={sesion && apoderado ? <CalendarioApoderado sesion={sesion} /> : soloTesorero(sesion && <Calendario sesion={sesion} titulo="Calendario" />)}
        />
        <Route path="/cobros" element={soloTesorero(<Cobros />)} />
        <Route path="/cobros/nuevo" element={soloTesorero(<EditarCobro />)} />
        <Route path="/cobros/:id/corregir" element={soloTesorero(<EditarCobro />)} />
        <Route path="/campamentos" element={soloTesorero(<Campamentos />)} />
        <Route path="/campamentos/nuevo" element={soloTesorero(<EditarCampamento />)} />
        <Route path="/campamentos/:id" element={soloTesorero(<VerCampamento />)} />
        <Route path="/campamentos/:id/editar" element={soloTesorero(<EditarCampamento />)} />
        <Route path="/campamentos/:id/costos" element={soloApoderado(<CostosCampamento />)} />
        <Route path="/beneficios" element={soloTesorero(<Beneficios />)} />
        <Route path="/beneficios/nuevo" element={soloTesorero(<EditarBeneficio />)} />
        <Route path="/beneficios/:id" element={soloTesorero(<AnotarVentas />)} />
        <Route path="/beneficios/:id/corregir" element={soloTesorero(<EditarBeneficio />)} />
        <Route path="/beneficios/saldos/cargar" element={soloTesorero(<CargarSaldo />)} />
        <Route path="/rendiciones" element={unidad ? <MisRendiciones /> : soloTesorero(<Rendiciones />)} />
        <Route path="/rendiciones/agregar" element={soloUnidad(<AgregarCompra />)} />
        <Route path="/rendiciones/pedir" element={sesion?.rol === 'ROLE_RESPONSABLE_UNIDAD' ? <Pedir /> : <Navigate to="/" replace />} />
        <Route path="/rendiciones/:unidadId/:mes" element={soloTesorero(<Revision />)} />
        <Route path="/gastos" element={soloTesorero(<Gastos />)} />
        <Route path="/gastos/nuevo" element={soloTesorero(<NuevoGasto />)} />
        <Route path="/valores" element={soloTesorero(<Valores />)} />
        <Route path="/cuentas" element={soloAdmin(<Cuentas />)} />
        <Route path="/cuentas/nueva" element={soloAdmin(<CrearCuenta />)} />
        <Route path="/cuentas/:id" element={soloAdmin(<Cuenta />)} />
        <Route path="/registro" element={soloAdmin(<Registro />)} />
        <Route path="/perfil" element={soloApoderado(pc ? <PerfilAncho /> : <Perfil />)} />
        <Route path="/perfil/datos" element={soloApoderado(<MisDatosApoderado revisarSesion={revisarSesion} />)} />
        <Route path="/noticias" element={menosComite(<>{sesion && <Noticias sesion={sesion} />}</>)} />
        <Route path="/noticias/nueva" element={editor} />
        <Route path="/noticias/:id/corregir" element={editor} />
        <Route path="/mi-credencial" element={apoderado ? <MiCredencialApoderado /> : <MiCredencial />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
