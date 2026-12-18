import { expect, test } from '@playwright/test'
import { followViaApi, newUser, postTweetViaApi, registerViaApi } from './support'

test('following someone brings their tweets to your timeline, live too', async ({
  page,
  request,
}) => {
  // Someone else, with a session of their own in a separate request context
  const author = newUser('Fran Followed')
  await registerViaApi(request, author)
  const content = `A tweet worth following ${Date.now()}`
  await postTweetViaApi(request, content)

  const follower = newUser('Fio Follower')
  await registerViaApi(page.request, follower)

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
  // The author's profile also shows the tweet, so the check waits until it has left the screen
  await expect(page.getByRole('heading', { name: 'Home' })).toBeVisible()
  await expect(page.getByRole('article').filter({ hasText: content })).toBeVisible()

  // While the follower reads, the author posts again. It is announced live and shown when asked
  const later = `Posted while you were reading ${Date.now()}`
  await postTweetViaApi(request, later)
  await page.getByRole('button', { name: 'Show 1 new tweet' }).click()
  await expect(page.getByRole('article').filter({ hasText: later })).toBeVisible()

  // The author follows back, and the badge updates without a reload
  await followViaApi(request, follower.username)
  const sidebar = page.getByRole('complementary', { name: 'Sidebar' })
  await sidebar.getByRole('link', { name: 'Notifications, 1 unread' }).click()
  await expect(
    page.getByRole('list', { name: 'Notifications' }).getByRole('listitem').first(),
  ).toContainText(`${author.displayName} followed you`)
  await expect(sidebar.getByRole('link', { name: 'Notifications', exact: true })).toBeVisible()

  await page.goto(`/u/${author.username}`)
  await follow.click()
  await expect(follow).toHaveAttribute('aria-pressed', 'false')

  await page.getByRole('link', { name: 'Home' }).click()
  await expect(page.getByText(/Your timeline is empty/)).toBeVisible()
})
