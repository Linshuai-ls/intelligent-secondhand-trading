import router from '@/router'
import { FRONT_SESSION, sessionScopeForRoute } from '@/utils/session'

export function frontScope() {
  return sessionScopeForRoute(router.currentRoute) || FRONT_SESSION
}
