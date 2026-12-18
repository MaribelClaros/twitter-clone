import { Navigate, type RouteObject } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { RegisterPage } from '../features/auth/RegisterPage'
import { RequireAuth, RequireGuest } from '../features/auth/RouteGuards'
import { AppLayout } from '../features/layout/AppLayout'
import { NotificationsPage } from '../features/notifications/NotificationsPage'
import { SearchPage } from '../features/search/SearchPage'
import { TimelinePage } from '../features/timeline/TimelinePage'
import { TweetPage } from '../features/tweets/TweetPage'
import { FollowListPage } from '../features/users/FollowListPage'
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
          { path: '/u/:username/followers', element: <FollowListPage list="followers" /> },
          { path: '/u/:username/following', element: <FollowListPage list="following" /> },
          { path: '/tweets/:tweetId', element: <TweetPage /> },
          { path: '/search', element: <SearchPage /> },
          { path: '/notifications', element: <NotificationsPage /> },
          { path: '/settings/profile', element: <EditProfilePage /> },
        ],
      },
    ],
  },
  { path: '*', element: <Navigate to="/" replace /> },
]
