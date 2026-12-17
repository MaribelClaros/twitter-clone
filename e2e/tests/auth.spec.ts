import { expect, test } from '@playwright/test'
import { logIn, newUser } from './support'

test('register, log out, and log back in where you were going', async ({ page }) => {
  const user = newUser('Erin Example')

  await page.goto('/register')
  await page.getByRole('textbox', { name: 'Email' }).fill(user.email)
  await page.getByRole('textbox', { name: 'Username' }).fill(user.username)
  await page.getByRole('textbox', { name: 'Display name' }).fill(user.displayName)
  await page.getByRole('textbox', { name: 'Password' }).fill(user.password)
  await page.getByRole('button', { name: 'Create account' }).click()

  await expect(page).toHaveURL('/')
  const sidebar = page.getByRole('complementary', { name: 'Sidebar' })
  await expect(sidebar).toContainText(`@${user.username}`)

  // The session is a cookie, so it survives a reload
  await page.reload()
  await expect(sidebar).toContainText(`@${user.username}`)

  await sidebar.getByRole('button', { name: 'Log out' }).click()
  await expect(page).toHaveURL('/login')

  // Without a session a protected page sends you to log in, and back there afterwards
  await page.goto('/search?q=erin')
  await expect(page).toHaveURL('/login')

  await logIn(page, { ...user, password: 'not-the-password' })
  await expect(page.getByRole('alert')).toHaveText('Invalid email or password.')

  await logIn(page, user)
  await expect(page).toHaveURL('/search?q=erin')
  await expect(page.getByRole('searchbox', { name: 'Search users' })).toHaveValue('erin')
})
