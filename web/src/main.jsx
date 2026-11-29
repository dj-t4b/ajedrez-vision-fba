import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import './index.css'
import { ProveedorSesion, useSesion } from './sesion.jsx'
import Estructura from './Estructura.jsx'
import Login from './paginas/Login.jsx'
import Panel from './paginas/Panel.jsx'
import Partidas from './paginas/Partidas.jsx'
import Partida from './paginas/Partida.jsx'
import Usuarios from './paginas/Usuarios.jsx'
import Torneos from './paginas/Torneos.jsx'
import Torneo from './paginas/Torneo.jsx'
import Registro from './paginas/Registro.jsx'
import Visor from './paginas/Visor.jsx'
import VivoPartida from './paginas/VivoPartida.jsx'
import Celulares from './paginas/Celulares.jsx'

function Protegida({ children, rol }) {
  const { sesion } = useSesion()
  if (!sesion) return <Navigate to="/login" replace />
  if (rol && sesion.rol !== rol) return <Navigate to="/panel" replace />
  return children
}

// Compilada, la web vive en /ajedrez/ (BASE_URL); en desarrollo, en /.
const raiz = import.meta.env.BASE_URL.replace(/\/$/, '')

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ProveedorSesion>
      <BrowserRouter basename={raiz}>
        <Routes>
          {/* Visor público: cualquiera sigue las partidas en vivo sin iniciar sesión */}
          <Route index element={<Visor />} />
          <Route path="/vivo/:id" element={<VivoPartida />} />
          <Route path="/login" element={<Login />} />
          <Route element={<Protegida><Estructura /></Protegida>}>
            <Route path="panel" element={<Panel />} />
            <Route path="torneos" element={<Torneos />} />
            <Route path="torneos/:id" element={<Torneo />} />
            <Route path="partidas" element={<Partidas />} />
            <Route path="partidas/:id" element={<Partida />} />
            <Route path="celulares" element={<Celulares />} />
            <Route path="usuarios" element={<Protegida rol="ADMIN"><Usuarios /></Protegida>} />
            <Route path="registro" element={<Protegida rol="ADMIN"><Registro /></Protegida>} />
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </ProveedorSesion>
  </StrictMode>,
)
