import { StrictMode } from "react"
import { createRoot } from "react-dom/client"
import { BrowserRouter } from "react-router-dom"
import { applyStoredTheme } from "@taza/ui/components"
import { App } from "./App"
import { SessionProvider } from "./session"
import "./index.css"

applyStoredTheme()

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <SessionProvider>
      <BrowserRouter>
        <App />
      </BrowserRouter>
    </SessionProvider>
  </StrictMode>,
)
