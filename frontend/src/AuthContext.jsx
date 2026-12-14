import { createContext, useContext, useState } from 'react'
import { clearSession, getStoredUser, saveSession } from './api.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => getStoredUser())

  const signIn = (auth) => {
    saveSession(auth)
    setUser({ name: auth.name, email: auth.email })
  }

  const signOut = () => {
    clearSession()
    setUser(null)
  }

  return <AuthContext.Provider value={{ user, signIn, signOut }}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}
