import { expect, type APIRequestContext, type Page } from '@playwright/test'
import { randomUUID } from 'node:crypto'

export type TestUser = {
  email: string
  username: string
  displayName: string
  password: string
}

/** A new user every call, so tests never depend on each other or on an earlier run. */
export function newUser(name: string): TestUser {
  // 10 random characters keep the username within the 15 the backend allows
  const suffix = randomUUID().replaceAll('-', '').slice(0, 10)
  return {
    email: `e2e-${suffix}@example.com`,
    username: `e2e${suffix}`,
    displayName: name,
    password: `pw-${randomUUID()}`,
  }
}

/** Registers through the API, as a quick way to set up a user that the test does not exercise itself. */
export async function registerViaApi(request: APIRequestContext, user: TestUser) {
  await post(request, '/api/auth/register', user)
}

/** Posts a tweet and returns its id. */
export async function postTweetViaApi(
  request: APIRequestContext,
  content: string,
): Promise<string> {
  const response = await post(request, '/api/tweets', { content })
  return ((await response.json()) as { id: string }).id
}

export async function commentViaApi(request: APIRequestContext, tweetId: string, content: string) {
  await post(request, `/api/tweets/${tweetId}/comments`, { content })
}

export async function followViaApi(request: APIRequestContext, username: string) {
  await send(request, 'PUT', `/api/users/${username}/follow`)
}

/** Logs in through the form, as a person would. */
export async function logIn(page: Page, user: TestUser) {
  await page.getByRole('textbox', { name: 'Email' }).fill(user.email)
  await page.getByRole('textbox', { name: 'Password' }).fill(user.password)
  await page.getByRole('button', { name: 'Log in' }).click()
}

function post(request: APIRequestContext, path: string, body: unknown) {
  return send(request, 'POST', path, body)
}

async function send(
  request: APIRequestContext,
  method: 'POST' | 'PUT',
  path: string,
  body?: unknown,
) {
  // Like the app: the CSRF cookie first, then the token in the header
  await request.get('/api/auth/csrf')
  const { cookies } = await request.storageState()
  const token = cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')?.value
  expect(token, 'CSRF cookie').toBeTruthy()
  const response = await request.fetch(path, {
    method,
    data: body,
    headers: { 'X-XSRF-TOKEN': token! },
  })
  expect(response.ok(), `${path} answered ${response.status()}`).toBe(true)
  return response
}
