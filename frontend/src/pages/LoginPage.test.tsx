import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/mockApi'
import { renderApp } from '../test/render'
import { LoginPage } from './LoginPage'

const session = {
  accessToken: 'token-1',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 'u1', email: 'demo@example.com', fullName: 'Demo User', emailVerified: false, createdAt: '2026-12-24T00:00:00Z' },
}

const routes = (
  <Routes>
    <Route path="/login" element={<LoginPage />} />
    <Route path="/" element={<p>Workspaces home</p>} />
  </Routes>
)

describe('LoginPage', () => {
  it('shows the server message when the password is wrong', async () => {
    mockFetch({
      'POST /api/auth/refresh': { status: 401 },
      'POST /api/auth/login': { status: 401, body: { message: 'Invalid email or password' } },
    })
    const user = userEvent.setup()
    renderApp(routes, '/login')

    await user.type(await screen.findByLabelText('Email'), 'demo@example.com')
    await user.type(screen.getByLabelText('Password'), 'WrongPassword1')
    await user.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password')
  })

  it('sends the credentials and leaves the login page on success', async () => {
    let received: unknown
    mockFetch({
      'POST /api/auth/refresh': { status: 401 },
      'POST /api/auth/login': ({ body }) => {
        received = body
        return { body: session }
      },
    })
    const user = userEvent.setup()
    renderApp(routes, '/login')

    await user.type(await screen.findByLabelText('Email'), 'demo@example.com')
    await user.type(screen.getByLabelText('Password'), 'StrongPass123')
    await user.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByText('Workspaces home')).toBeInTheDocument()
    expect(received).toEqual({ email: 'demo@example.com', password: 'StrongPass123' })
  })

  it('skips the form when a session already exists', async () => {
    mockFetch({ 'POST /api/auth/refresh': { body: session } })
    renderApp(routes, '/login')

    expect(await screen.findByText('Workspaces home')).toBeInTheDocument()
  })
})