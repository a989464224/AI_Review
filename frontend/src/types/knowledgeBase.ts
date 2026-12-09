export type MemberRole = 'OWNER' | 'EDITOR' | 'VIEWER'

/** 前端可把成员改成的角色：不含 OWNER，OWNER 只读展示。 */
export type EditableMemberRole = 'EDITOR' | 'VIEWER'

export type ResourceType = 'NOTE' | 'DOCUMENT'

export type KnowledgeBase = {
  id: number
  ownerId: number
  name: string
  description: string | null
  /** 当前用户角色；非成员（访客）为 null。 */
  memberRole: MemberRole | null
  createdAt: string
  updatedAt: string
}

export type KnowledgeBasePayload = {
  name: string
  description?: string
}

export type KnowledgeBaseMember = {
  userId: number
  username: string | null
  nickname: string | null
  memberRole: MemberRole
  createdAt: string
}

export type KnowledgeBaseResource = {
  resourceId: number
  resourceType: ResourceType
  name: string | null
  indexStatus: string
  addedAt: string
}

export type ResourceAddPayload = {
  resourceType: ResourceType
  resourceId: number
}

/** 资料正文预览（走知识库成员鉴权，VIEWER 也能读他人资料）。 */
export type KnowledgeBaseResourceContent = {
  resourceType: ResourceType
  resourceId: number
  title: string | null
  content: string
  indexStatus: string
  truncated: boolean
}

export type KnowledgeBaseCitation = {
  resourceType: ResourceType
  resourceId: number
  resourceName: string
  snippet: string
}

export type KnowledgeBaseAskResponse = {
  answer: string
  citations: KnowledgeBaseCitation[]
}
