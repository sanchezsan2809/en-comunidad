import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, beforeEach } from 'vitest'

// Leaflet elige cómo dibujar al cargarse. Sin esto usaría canvas, que jsdom no tiene.
Object.defineProperty(SVGSVGElement.prototype, 'createSVGRect', { value: () => ({}) })

// jsdom no calcula la disposición de la página: estas dos funciones no existen.
beforeEach(() => {
  Element.prototype.scrollIntoView = () => undefined
  window.matchMedia = (consulta) => ({ matches: false, media: consulta }) as MediaQueryList
  window.history.replaceState(null, '', '/')
})

afterEach(cleanup)
