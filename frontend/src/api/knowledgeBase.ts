import { del, post, put, request } from './request'
import type {
  KnowledgeBase,
  KnowledgeBaseAskResponse,
  KnowledgeBaseMember,
  KnowledgeBasePayload,
  KnowledgeBaseResource,
  KnowledgeBaseResourceContent,
  MemberRole,
  ResourceAddPayload,
} from '../types/knowledgeBase'
import type { DirectoryUser } from '../types/user'

export const knowledgeBaseApi = {
  list: () => request<KnowledgeBase[]>('/api/knowledge-bases'),
  create: (payload: KnowledgeBasePayload) => post<KnowledgeBase>('/api/knowledge-bases', payload),
  detail: (id: number) => request<KnowledgeBase>(`/api/knowledge-bases/${id}`),
  update: (id: number, payload: KnowledgeBasePayload) => put<KnowledgeBase>(`/api/knowledge-bases/${id}`, payload),
  remove: (id: number) => del<null>(`/api/knowledge-bases/${id}`),
  members: (id: number) => request<KnowledgeBaseMember[]>(`/api/knowledge-bases/${id}/members`),
  addMember: (id: number, userId: number, memberRole: MemberRole) =>
    post<null>(`/api/knowledge-bases/${id}/members`, { userId, memberRole }),
  updateMemberRole: (id: number, userId: number, memberRole: MemberRole) =>
    put<null>(`/api/knowledge-bases/${id}/members/${userId}`, { memberRole }),
  removeMember: (id: number, userId: number) => del<null>(`/api/knowledge-bases/${id}/members/${userId}`),
  resources: (id: number) => request<KnowledgeBaseResource[]>(`/api/knowledge-bases/${id}/resources`),
  resourceContent: (id: number, resourceType: string, resourceId: number) =>
    request<KnowledgeBaseResourceContent>(
      `/api/knowledge-bases/${id}/resources/${resourceType}/${resourceId}/content`,
    ),
  addResource: (id: number, payload: ResourceAddPayload) => post<null>(`/api/knowledge-bases/${id}/resources`, payload),
  removeResource: (id: number, resourceType: string, resourceId: number) =>
    del<null>(`/api/knowledge-bases/${id}/resources/${resourceType}/${resourceId}`),
  ask: (id: number, question: string) =>
    post<KnowledgeBaseAskResponse>(`/api/knowledge-bases/${id}/ask`, { question }),
}

/** 邀请成员时的用户检索；只返回 id / 用户名 / 昵称。 */
export const userDirectoryApi = {
  search: (keyword: string) =>
    request<DirectoryUser[]>(`/api/users/search?keyword=${encodeURIComponent(keyword)}`),
}
