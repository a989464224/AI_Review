import { afterEach, describe, expect, it, vi } from 'vitest'
import { chatApi } from './chat'
import { setToken } from './request'

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function mockFetch() {
  const fetchMock = vi.fn().mockImplementation(async () => jsonResponse({ code: 0, message: 'OK', data: null }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

afterEach(() => {
  vi.unstubAllGlobals()
  setToken(null)
})

describe('chatApi', () => {
  it('lists sessions with and without mode filter', async () => {
    const fetchMock = mockFetch()

    await chatApi.list()
    await chatApi.list('rag')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/chat/sessions')
    expect(fetchMock.mock.calls[1][0]).toBe('/api/chat/sessions?mode=rag')
  })

  it('creates and removes sessions', async () => {
    const fetchMock = mockFetch()

    await chatApi.create('rag', '报销问答')
    await chatApi.remove(7)

    expect(fetchMock.mock.calls[0][0]).toBe('/api/chat/sessions')
    expect(fetchMock.mock.calls[0][1].method).toBe('POST')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ mode: 'rag', title: '报销问答' })
    expect(fetchMock.mock.calls[1][0]).toBe('/api/chat/sessions/7')
    expect(fetchMock.mock.calls[1][1].method).toBe('DELETE')
  })

  it('loads message history and citations', async () => {
    const fetchMock = mockFetch()

    await chatApi.messages(7)

    expect(fetchMock.mock.calls[0][0]).toBe('/api/chat/sessions/7/messages')
  })

  it('sends plain chat without any resource scope', async () => {
    const fetchMock = mockFetch()

    await chatApi.askChat(7, { question: '你好' })

    expect(fetchMock.mock.calls[0][0]).toBe('/api/chat/sessions/7/messages')
    expect(fetchMock.mock.calls[0][1].method).toBe('POST')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ question: '你好' })
  })

  it('sends RAG question with explicit scope to the rag endpoint', async () => {
    const fetchMock = mockFetch()
    const selectedScope = { knowledgeBaseId: 3 }

    await chatApi.askRag(7, { question: '报销标准？', selectedScope })

    expect(fetchMock.mock.calls[0][0]).toBe('/api/rag/sessions/7/messages')
    expect(fetchMock.mock.calls[0][1].method).toBe('POST')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
      question: '报销标准？',
      selectedScope,
    })
  })
})
