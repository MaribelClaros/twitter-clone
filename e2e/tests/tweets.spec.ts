import { expect, test } from '@playwright/test'
import { newUser, registerViaApi } from './support'

test('post, like and delete a tweet, and every change is saved', async ({ page }) => {
  // The page shares cookies with its request context, so this also signs the page in
  await registerViaApi(page.request, newUser('Tess Tweeter'))
  const content = `Hello from the end to end test 🐦 ${Date.now()}`

  await page.goto('/')
  await page.getByRole('textbox', { name: 'What is happening?' }).fill(content)
  await page.getByRole('button', { name: 'Post' }).click()

  const tweet = page.getByRole('article').filter({ hasText: content })
  await expect(tweet).toBeVisible()
  await expect(page.getByRole('textbox', { name: 'What is happening?' })).toHaveValue('')

  await tweet.getByRole('button', { name: 'Like, 0 likes' }).click()
  await expect(tweet.getByRole('button', { name: 'Like, 1 like' })).toHaveAttribute(
    'aria-pressed',
    'true',
  )

  await page.reload()
  await expect(tweet.getByRole('button', { name: 'Like, 1 like' })).toHaveAttribute(
    'aria-pressed',
    'true',
  )

  await tweet.getByRole('button', { name: 'Delete tweet' }).click()
  await tweet.getByRole('button', { name: 'Delete', exact: true }).click()
  await expect(tweet).toHaveCount(0)

  await page.reload()
  await expect(page.getByText(/Your timeline is empty/)).toBeVisible()
})
