import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, beforeEach } from 'vitest'

// jsdom no calcula la disposición de la página: estas dos funciones no existen.
beforeEach(() => {
  Element.prototype.scrollIntoView = () => undefined
  window.matchMedia = (consulta) => ({ matches: false, media: consulta }) as MediaQueryList
  window.history.replaceState(null, '', '/')
})

afterEach(cleanup)
