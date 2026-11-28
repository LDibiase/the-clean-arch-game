import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@fontsource/press-start-2p'
import './estilos/base.css'
import './estilos/juego.css'
import App from './App.tsx'
import { SonidoProvider } from './sonido/SonidoContexto.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <SonidoProvider>
      <App />
    </SonidoProvider>
  </StrictMode>,
)
