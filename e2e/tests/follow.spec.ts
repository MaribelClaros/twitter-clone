import { expect, test } from '@playwright/test'
import { newUser, postTweetViaApi, registerViaApi } from './support'

test('following someone brings their tweets to your timeline', async ({ page, request }) => {
  // Someone else, with a session of their own in a separate request context
  const author = newUser('Fran Followed')
  await registerViaApi(request, author)
  const content = `A tweet worth following ${Date.now()}`
  await postTweetViaApi(request, content)

  await registerViaApi(page.request, newUser('Fio Follower'))

  await page.goto('/')
  await expect(page.getByText(/Your timeline is empty/)).toBeVisible()

  await page
    .getByRole('complementary', { name: 'Search' })
    .getByRole('searchbox')
    .fill(author.username)
  await page.keyboard.press('Enter')
  const results = page.getByRole('list', { name: 'Search results' })
  await results.getByRole('link', { name: `${author.displayName} @${author.username}` }).click()

  const profile = page.getByRole('region', { name: 'Profile' })
  const follow = profile.getByRole('button', { name: `Follow @${author.username}` })
  await follow.click()
  await expect(follow).toHaveAttribute('aria-pressed', 'true')
  await expect(profile).toContainText('1 Follower')

  await page.getByRole('link', { name: 'Home' }).click()
  await expect(page.getByRole('article').filter({ hasText: content })).toBeVisible()

  await page.goto(`/u/${author.username}`)
  await follow.click()
  await expect(follow).toHaveAttribute('aria-pressed', 'false')

  await page.getByRole('link', { name: 'Home' }).click()
  await expect(page.getByText(/Your timeline is empty/)).toBeVisible()
})
