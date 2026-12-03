export const FRONT_SESSION = 'front'
export const ADMIN_SESSION = 'admin'

const legacyKey = 'xm-user'
const storageKeys = {
  [FRONT_SESSION]: 'xm-user-front',
  [ADMIN_SESSION]: 'xm-user-admin',
}

function read(key) {
  try {
    return JSON.parse(localStorage.getItem(key)) || {}
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error
    return {}
  }
}

function migrateLegacySession() {
  if (localStorage.getItem(legacyKey) === null) return
  const previous = read(legacyKey)
  const scope = previous.role === 'ADMIN' ? ADMIN_SESSION : FRONT_SESSION
  if (
    previous.id && previous.token &&
    (previous.role === 'USER' || previous.role === 'ADMIN') &&
    localStorage.getItem(storageKeys[scope]) === null
  ) {
    localStorage.setItem(storageKeys[scope], JSON.stringify(previous))
  }
  localStorage.removeItem(legacyKey)
}

export function getSession(scope) {
  migrateLegacySession()
  const session = read(storageKeys[scope])
  return session.role === (scope === ADMIN_SESSION ? 'ADMIN' : 'USER') ? session : {}
}

export function setSession(scope, session) {
  migrateLegacySession()
  localStorage.setItem(storageKeys[scope], JSON.stringify(session))
}

export function clearSession(scope) {
  migrateLegacySession()
  localStorage.removeItem(storageKeys[scope])
}

export function sessionScopeForRoute(route) {
  if (route.matched.some(record => record.name === 'Manager')) return ADMIN_SESSION
  if (route.matched.some(record => record.name === 'Front')) {
    return route.query.preview === 'admin' ? ADMIN_SESSION : FRONT_SESSION
  }
  return null
}
