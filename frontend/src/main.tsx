import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, Link, RouterProvider } from 'react-router'
import { InternationalizationProvider } from '@astryxdesign/core/i18n'
import { LinkProvider } from '@astryxdesign/core/Link'
import { Theme } from '@astryxdesign/core/theme'
import textosAstryx from '@astryxdesign/core/locales/es-ES.json'
import '@astryxdesign/core/reset.css'
import '@astryxdesign/core/astryx.css'
import './tema/fuentes.css'
import './tema/generado/alborada.css'
import { alboradaTheme } from './tema/generado/alborada'
import App from './App'

// Los enlaces de Astryx navegan sin recargar la página
function Enlace({ href, ...resto }: React.ComponentProps<'a'>) {
  return <Link to={href ?? ''} {...resto} />
}

// Router de datos con una sola ruta: hace falta para preguntar antes de salir con algo escrito
const rutas = createBrowserRouter([
  {
    path: '*',
    element: (
      <LinkProvider component={Enlace}>
        <App />
      </LinkProvider>
    ),
  },
])

createRoot(document.getElementById('raiz')!).render(
  <StrictMode>
    <Theme theme={alboradaTheme}>
      <InternationalizationProvider locale="es-CL" messages={{ 'es-CL': textosAstryx }}>
        <RouterProvider router={rutas} />
      </InternationalizationProvider>
    </Theme>
  </StrictMode>,
)
