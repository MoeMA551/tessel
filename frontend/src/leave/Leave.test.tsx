import { afterEach, describe, expect, it, vi } from 'vitest'
import { fireEvent, screen } from '@testing-library/react'
import { employeeRoutes, managerRoutes, mockApi, renderAt } from '../test/mockApi.tsx'

const waitingRequest = {
  id: 7,
  employeeId: 2,
  employeeName: 'Kenji Sato',
  type: 'VACATION',
  startDate: '2030-01-07',
  endDate: '2030-01-09',
  days: 3,
  note: 'Family visit',
  status: 'PENDING',
  decisionReason: null,
  decidedAt: null,
  availableDays: 25,
}

describe('Time off', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('shows the employee their balance', async () => {
    mockApi(employeeRoutes())
    renderAt('/employee')
    expect(await screen.findByLabelText('25 days left')).toBeInTheDocument()
    expect(screen.getByText(/No requests yet/)).toBeInTheDocument()
  })

  it('lets an employee ask for time off and shows the working days first', async () => {
    const fetchMock = mockApi(
      employeeRoutes({
        'GET /api/employee/leave/days?start=2030-01-07&end=2030-01-09': { status: 200, body: { days: 3 } },
        'POST /api/employee/leave-requests': { status: 201, body: { ...waitingRequest } },
      }),
    )
    renderAt('/employee')

    fireEvent.click(await screen.findByRole('button', { name: 'Ask for time off' }))
    fireEvent.change(screen.getByLabelText(/First day/), { target: { value: '2030-01-07' } })
    fireEvent.change(screen.getByLabelText(/Last day/), { target: { value: '2030-01-09' } })

    expect(await screen.findByText('3 days off · you have 25 days left')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Send request' }))
    expect(await screen.findByText(/Request sent/)).toBeInTheDocument()

    const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')
    expect(JSON.parse(String(post?.[1]?.body))).toEqual({
      type: 'VACATION',
      startDate: '2030-01-07',
      endDate: '2030-01-09',
      note: '',
    })
  })

  it('shows the server error if a request is refused', async () => {
    mockApi(
      employeeRoutes({
        'GET /api/employee/leave/days?start=2030-01-07&end=2030-01-09': { status: 200, body: { days: 3 } },
        'POST /api/employee/leave-requests': {
          status: 400,
          body: { error: 'You already have time off on some of these days' },
        },
      }),
    )
    renderAt('/employee')

    fireEvent.click(await screen.findByRole('button', { name: 'Ask for time off' }))
    fireEvent.change(screen.getByLabelText(/First day/), { target: { value: '2030-01-07' } })
    fireEvent.change(screen.getByLabelText(/Last day/), { target: { value: '2030-01-09' } })
    await screen.findByText(/3 days off/)
    fireEvent.click(screen.getByRole('button', { name: 'Send request' }))

    expect(await screen.findByText('You already have time off on some of these days')).toBeInTheDocument()
  })

  it('lets a manager approve a waiting request', async () => {
    const fetchMock = mockApi(
      managerRoutes({
        'GET /api/manager/leave-requests?status=pending': { status: 200, body: [waitingRequest] },
        'POST /api/manager/leave-requests/7/approve': { status: 200, body: { ...waitingRequest, status: 'APPROVED' } },
      }),
    )
    renderAt('/manager')

    expect(await screen.findByText('“Family visit”')).toBeInTheDocument()
    expect(screen.getByText(/25 days left before this/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Approve' }))

    expect(await screen.findByText("Approved Kenji Sato's time off.")).toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledWith('/api/manager/leave-requests/7/approve', expect.anything())
  })

  it('makes a manager give a reason to deny', async () => {
    mockApi(
      managerRoutes({
        'GET /api/manager/leave-requests?status=pending': { status: 200, body: [waitingRequest] },
        'POST /api/manager/leave-requests/7/deny': { status: 200, body: { ...waitingRequest, status: 'DENIED' } },
      }),
    )
    renderAt('/manager')

    fireEvent.click(await screen.findByRole('button', { name: 'Deny' }))
    const confirm = screen.getByRole('button', { name: 'Deny request' })
    expect(confirm).toBeDisabled()

    fireEvent.change(screen.getByLabelText(/Reason/), { target: { value: 'Short-staffed that week' } })
    expect(confirm).toBeEnabled()
    fireEvent.click(confirm)

    expect(await screen.findByText("Denied Kenji Sato's time off.")).toBeInTheDocument()
  })
})
