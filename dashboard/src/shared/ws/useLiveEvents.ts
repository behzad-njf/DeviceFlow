import { useEffect, useRef } from 'react'
import { dashboardSocket } from './client'

/**
 * Calls onEvent (at most once per delayMs) when a matching WebSocket event
 * arrives. Use it to reload a page without a refresh.
 */
export function useLiveEvents(types: string[], onEvent: () => void, delayMs = 500) {
  const handler = useRef(onEvent)
  useEffect(() => {
    handler.current = onEvent
  }, [onEvent])

  const key = types.join(',')
  useEffect(() => {
    const wanted = new Set(key.split(',').filter(Boolean))
    let timer: number | undefined
    const off = dashboardSocket.onEvent((event) => {
      if (!wanted.has(event.type)) return
      if (timer !== undefined) return
      timer = window.setTimeout(() => {
        timer = undefined
        handler.current()
      }, delayMs)
    })
    return () => {
      off()
      if (timer !== undefined) window.clearTimeout(timer)
    }
  }, [key, delayMs])
}
