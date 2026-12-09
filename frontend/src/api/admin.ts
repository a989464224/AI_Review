import { del, patch, post, put, request } from './request'
import { buildLogQuery } from '../utils/logs'
import type { LogQueryParams } from '../utils/logs'
import type {
  AdminUser,
  BootstrapStatus,
  GeneralSetting,
  IdentityProvider,
  IdentityProviderPayload,
  InstanceSetting,
  InstanceSettingPayload,
  LogPage,
  ModelConfig,
  ModelTestResult,
  TextModel,
} from '../types/admin'

function segment(value: string): string {
  return encodeURIComponent(value)
}

export const identityProviderApi = {
  list: () => request<IdentityProvider[]>('/api/identity-providers'),
  detail: (uid: string) => request<IdentityProvider>(`/api/identity-providers/${segment(uid)}`),
  create: (payload: IdentityProviderPayload) => post<IdentityProvider>('/api/identity-providers', payload),
  update: (uid: string, payload: IdentityProviderPayload) =>
    patch<IdentityProvider>(`/api/identity-providers/${segment(uid)}`, payload),
  remove: (uid: string) => del<null>(`/api/identity-providers/${segment(uid)}`),
}

export const instanceSettingApi = {
  list: () => request<InstanceSetting[]>('/api/instance/settings'),
  get: (name: string) => request<InstanceSetting>(`/api/instance/settings/${segment(name)}`),
  upsert: (name: string, payload: InstanceSettingPayload) =>
    put<InstanceSetting>(`/api/instance/settings/${segment(name)}`, payload),
  general: () => request<GeneralSetting>('/api/instance/settings/general'),
  updateGeneral: (payload: GeneralSetting) =>
    put<GeneralSetting>('/api/instance/settings/general', payload),
  model: () => request<ModelConfig>('/api/instance/settings/model'),
  updateModel: (payload: ModelConfig) =>
    put<ModelConfig>('/api/instance/settings/model', payload),
  testModel: (kind: 'EMBEDDING' | 'TEXT') =>
    post<ModelTestResult>('/api/instance/settings/model/test', { kind }),
  textModels: () => request<TextModel[]>('/api/instance/settings/text-models'),
  updateTextModels: (payload: TextModel[]) =>
    put<TextModel[]>('/api/instance/settings/text-models', payload),
}

/** 实例级匿名状态（首次注册引导）。 */
export const instanceApi = {
  bootstrap: () => request<BootstrapStatus>('/api/instance/bootstrap'),
}

export const adminApi = {
  users: () => request<AdminUser[]>('/api/admin/users'),
  createUser: (payload: { username: string; password: string }) =>
    post<AdminUser>('/api/admin/users', payload),
  grantAdmin: (id: number) => post<null>(`/api/admin/users/${id}/roles/admin`),
  revokeAdmin: (id: number) => del<null>(`/api/admin/users/${id}/roles/admin`),
  updateStatus: (id: number, status: number) =>
    put<null>(`/api/admin/users/${id}/status?status=${status}`),
  deleteUser: (id: number) => del<null>(`/api/admin/users/${id}`),
  changePassword: (id: number, newPassword: string) =>
    put<null>(`/api/admin/users/${id}/password`, { newPassword }),
  changeUsername: (id: number, newUsername: string) =>
    put<null>(`/api/admin/users/${id}/username`, { newUsername }),
  /** 运行日志查询：支持分页、级别、关键字与 traceId 筛选。 */
  logs: (params: LogQueryParams = {}) =>
    request<LogPage>(`/api/admin/logs${buildLogQuery(params)}`),
}
