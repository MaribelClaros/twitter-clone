import { Navigate, type RouteObject } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { RegisterPage } from '../features/auth/RegisterPage'
import { RequireAuth, RequireGuest } from '../features/auth/RouteGuards'
import { AppLayout } from '../features/layout/AppLayout'
import { TimelinePage } from '../features/timeline/TimelinePage'
import { EditProfilePage } from '../features/users/EditProfilePage'
import { ProfilePage } from '../features/users/ProfilePage'

export const routes: RouteObject[] = [
  {
    element: <RequireGuest />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/register', element: <RegisterPage /> },
    ],
  },
  {
    element: <RequireAuth />,
    children: [
      {
        element: <AppLayout />,
        children: [
          { path: '/', element: <TimelinePage /> },
          { path: '/u/:username', element: <ProfilePage /> },
          { path: '/settings/profile', element: <EditProfilePage /> },
        ],
      },
    ],
  },
  { path: '*', element: <Navigate to="/" replace /> },
]
