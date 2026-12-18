import { expect, test } from '@playwright/test'
import { commentViaApi, newUser, postTweetViaApi, registerViaApi } from './support'

test('a comment notifies the author live, who answers and deletes their answer', async ({
  page,
  request,
}) => {
  const author = newUser('Ari Author')
  await registerViaApi(page.request, author)
  const content = `Ask me anything ${Date.now()}`
  const tweetId = await postTweetViaApi(page.request, content)
  const commenter = newUser('Cami Commenter')
  await registerViaApi(request, commenter)

  await page.goto('/')
  const tweet = page.getByRole('article').filter({ hasText: content })
  await expect(tweet.getByRole('link', { name: 'Comment, 0 comments' })).toBeVisible()

  // Someone else comments, and the author's badge updates without a reload
  await commentViaApi(request, tweetId, 'What is your favourite bird?')
  const sidebar = page.getByRole('complementary', { name: 'Sidebar' })
  await sidebar.getByRole('link', { name: 'Notifications, 1 unread' }).click()
  const notification = page
    .getByRole('list', { name: 'Notifications' })
    .getByRole('listitem')
    .first()
  await expect(notification).toContainText(`${commenter.displayName} commented on your tweet`)
  await expect(notification).toContainText('What is your favourite bird?')

  await notification.getByRole('link', { name: 'your tweet' }).click()
  await expect(page).toHaveURL(`/tweets/${tweetId}`)
  const comments = page.getByRole('list', { name: 'Comments' })
  await expect(
    comments.getByRole('article', { name: `Comment by ${commenter.displayName}` }),
  ).toContainText('What is your favourite bird?')

  await page.getByRole('textbox', { name: 'Write a comment' }).fill('The flamingo, of course')
  await page.getByRole('button', { name: 'Comment', exact: true }).click()
  const answer = comments.getByRole('article', { name: `Comment by ${author.displayName}` })
  await expect(answer).toContainText('The flamingo, of course')
  await expect(page.getByText('2 comments')).toBeVisible()

  // A reload shows what the server stored, not what the page remembered
  await page.reload()
  await expect(comments.getByRole('listitem')).toHaveCount(2)

  await answer.getByRole('button', { name: 'Delete comment' }).click()
  await answer.getByRole('button', { name: 'Delete', exact: true }).click()
  await expect(answer).toHaveCount(0)
  await expect(page.getByText('1 comment', { exact: true })).toBeVisible()

  await page.getByRole('button', { name: 'Back' }).click()
  await expect(page.getByRole('heading', { name: 'Notifications' })).toBeVisible()
})
