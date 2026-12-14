import { createContext, useContext, useState } from 'react';

// Who is logged in. The token and user are kept in localStorage so a refresh keeps you logged in.
// (The token is the only thing the app keeps in the browser; all data comes from the API.)
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('user');
    return saved && localStorage.getItem('token') ? JSON.parse(saved) : null;
  });

  // data = { token, user } from the API (login or verify-email)
  function login(data) {
    localStorage.setItem('token', data.token);
    localStorage.setItem('user', JSON.stringify(data.user));
    setUser(data.user);
  }

  // after "Edit profile" or "Save location" the API sends the new UserDto
  function updateUser(newUser) {
    localStorage.setItem('user', JSON.stringify(newUser));
    setUser(newUser);
  }

  function logout() {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
  }

  const isAdmin = user?.role === 'ADMIN';
  return (
    <AuthContext.Provider value={{ user, isAdmin, login, logout, updateUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
