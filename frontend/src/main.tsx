import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Link } from 'react-router'
import { InternationalizationProvider } from '@astryxdesign/core/i18n'
import { LinkProvider } from '@astryxdesign/core/Link'
import { Theme } from '@astryxdesign/core/theme'
import textosAstryx from '@astryxdesign/core/locales/es-ES.json'
import { matchaTheme } from '@astryxdesign/theme-matcha/built'
import '@astryxdesign/core/reset.css'
import '@astryxdesign/core/astryx.css'
import '@astryxdesign/theme-matcha/fonts.css'
import '@astryxdesign/theme-matcha/theme.css'
import App from './App'

// Los enlaces de Astryx navegan sin recargar la página
function Enlace({ href, ...resto }: React.ComponentProps<'a'>) {
  return <Link to={href ?? ''} {...resto} />
}

createRoot(document.getElementById('raiz')!).render(
  <StrictMode>
    <Theme theme={matchaTheme}>
      <InternationalizationProvider locale="es-CL" messages={{ 'es-CL': textosAstryx }}>
        <BrowserRouter>
          <LinkProvider component={Enlace}>
            <App />
          </LinkProvider>
        </BrowserRouter>
      </InternationalizationProvider>
    </Theme>
  </StrictMode>,
)
