import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { setToken } from '../api/request'
import type { AskResult, ChatMessage, ChatSession } from '../types/chat'
import { useChatStore } from './chat'
import { useChatSessionsStore } from './chatSessions'
import { useRagSessionStore } from './ragSession'

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function ok(data: unknown) {
  return { code: 0, message: 'OK', data }
}

function stubSequence(...bodies: unknown[]) {
  let index = 0
  const fetchMock = vi.fn().mockImplementation(async () => {
    const body = bodies[Math.min(index, bodies.length - 1)]
    index += 1
    return jsonResponse(body)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

const session: ChatSession = {
  id: 7,
  mode: 'rag',
  title: '报销问答',
  createdAt: '2026-12-08 10:00:00',
  updatedAt: '2026-12-08 10:00:00',
}

const userMessage: ChatMessage = {
  id: 1,
  role: 'user',
  content: '报销标准？',
  createdAt: '2026-12-08 10:01:00',
}

const assistantMessage: ChatMessage = {
  id: 2,
  role: 'assistant',
  content: '根据资料，差旅报销标准为…',
  createdAt: '2026-12-08 10:01:01',
  citations: [
    {
      ordinal: 1,
      chunkId: 'chunk-1',
      resourceType: 'DOCUMENT',
      resourceId: 3,
      resourceName: '报销制度.md',
      contentSnapshot: '差旅报销标准…',
    },
  ],
}

const askResult: AskResult = { userMessage, assistantMessage }

beforeEach(() => setActivePinia(createPinia()))

afterEach(() => {
  vi.unstubAllGlobals()
  setToken(null)
})

describe('chatSessions store', () => {
  it('loads sessions and filters by mode', async () => {
    stubSequence(ok([session, { ...session, id: 8, mode: 'chat' }]))

    const store = useChatSessionsStore()
    await store.fetchList('rag')

    expect(store.sessions).toHaveLength(2)
    expect(store.ragSessions).toHaveLength(1)
    expect(store.chatSessions).toHaveLength(1)
  })

  it('creates a session and removes it locally', async () => {
    stubSequence(ok(session), ok(null))

    const store = useChatSessionsStore()
    const created = await store.create('rag')
    expect(created.id).toBe(7)

    await store.remove(7)
    expect(store.sessions).toHaveLength(0)
  })
})

describe('ragSession store', () => {
  it('loads history with saved scope', async () => {
    stubSequence(ok({ messages: [userMessage, assistantMessage], selectedScope: { knowledgeBaseId: 3 } }))

    const store = useRagSessionStore()
    await store.loadSession(7)

    expect(store.messages).toHaveLength(2)
    expect(store.scope).toEqual({ knowledgeBaseId: 3 })
  })

  it('refuses to ask when scope is empty', async () => {
    const fetchMock = stubSequence(ok({ messages: [], selectedScope: null }))

    const store = useRagSessionStore()
    await store.loadSession(7)
    store.current = session
    await expect(store.ask('报销标准？')).rejects.toThrow('请选择知识库或资料')
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  it('sends scope on every question and appends both messages', async () => {
    const fetchMock = stubSequence(ok(askResult))

    const store = useRagSessionStore()
    store.current = session
    store.setScope({ knowledgeBaseId: 3 })
    await store.ask('报销标准？')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/rag/sessions/7/messages')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
      question: '报销标准？',
      selectedScope: { knowledgeBaseId: 3 },
    })
    expect(store.messages).toEqual([userMessage, assistantMessage])
    expect(store.messages[1].citations?.[0].ordinal).toBe(1)
  })
})

describe('chat store', () => {
  it('sends only the question and never a resource scope', async () => {
    const fetchMock = stubSequence(ok(askResult))

    const store = useChatStore()
    store.current = { ...session, mode: 'chat' }
    await store.ask('你好')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/chat/sessions/7/messages')
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ question: '你好' })
    expect(store.messages).toHaveLength(2)
  })

  it('refuses an empty question without calling the API', async () => {
    const fetchMock = stubSequence(ok(askResult))

    const store = useChatStore()
    store.current = { ...session, mode: 'chat' }
    await expect(store.ask('   ')).rejects.toThrow('请输入问题')
    expect(fetchMock).not.toHaveBeenCalled()
  })
})
