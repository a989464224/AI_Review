/** 数字大屏数据类型，与后端 DashboardVO 一一对应。 */

export interface DashboardOverview {
  userCount: number
  tokenUsed: number
  tokenQuota: number
  tokenRemaining: number
  storageUsed: number
  storageQuota: number
  storageRemaining: number
  todayTokens: number
  todayCalls: number
  activeUsers: number
  totalCalls: number
  updatedAt: string
}

export interface DashboardUserRow {
  userId: number
  username: string
  nickname: string | null
  tokenUsed: number
  tokenQuota: number
  tokenRemaining: number
  tokenPercent: number
  storageUsed: number
  storageQuota: number
  storageRemaining: number
  storagePercent: number
  callCount: number
  lastActiveAt: string | null
}

export interface DashboardTrendPoint {
  label: string
  tokens: number
  calls: number
}

export type TrendGranularity = 'day' | 'week' | 'month'

export interface DashboardTrend {
  granularity: TrendGranularity
  points: DashboardTrendPoint[]
  totalTokens: number
  totalCalls: number
}

export interface DashboardUserDetail {
  user: DashboardUserRow
  scenes: { scene: string; tokens: number; calls: number }[]
  recent: { scene: string; model: string; tokens: number; createdAt: string }[]
}

export type UserSort = 'token' | 'storage' | 'calls'
