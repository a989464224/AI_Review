import { request } from './request'
import type {
  DashboardOverview,
  DashboardTrend,
  DashboardUserDetail,
  DashboardUserRow,
  TrendGranularity,
  UserSort,
} from '../types/dashboard'

/** 数字大屏数据接口（后端仅 ROLE_ADMIN 可访问）。 */
export const dashboardApi = {
  overview: () => request<DashboardOverview>('/api/admin/dashboard/overview'),

  users: (params: { keyword?: string; sort?: UserSort; order?: 'asc' | 'desc' } = {}) => {
    const query = new URLSearchParams()
    if (params.keyword !== undefined && params.keyword !== '') query.set('keyword', params.keyword)
    if (params.sort !== undefined) query.set('sort', params.sort)
    if (params.order !== undefined) query.set('order', params.order)
    const suffix = query.toString() === '' ? '' : `?${query.toString()}`
    return request<DashboardUserRow[]>(`/api/admin/dashboard/users${suffix}`)
  },

  trend: (params: {
    granularity: TrendGranularity
    range?: number
    userId?: number | null
  }) => {
    const query = new URLSearchParams({ granularity: params.granularity })
    if (params.range !== undefined) query.set('range', String(params.range))
    if (params.userId !== undefined && params.userId !== null) query.set('userId', String(params.userId))
    return request<DashboardTrend>(`/api/admin/dashboard/trend?${query.toString()}`)
  },

  userDetail: (userId: number) => request<DashboardUserDetail>(`/api/admin/dashboard/users/${userId}`),
}

/**
 * 个人大屏：任意登录用户可用，数据范围恒为本人（后端不接受 userId 参数）。
 */
export const myDashboardApi = {
  overview: () => request<DashboardOverview>('/api/dashboard/overview'),
  trend: (params: { granularity: TrendGranularity; range?: number }) => {
    const query = new URLSearchParams({ granularity: params.granularity })
    if (params.range !== undefined) query.set('range', String(params.range))
    return request<DashboardTrend>(`/api/dashboard/trend?${query.toString()}`)
  },
  detail: () => request<DashboardUserDetail>('/api/dashboard/detail'),
}
