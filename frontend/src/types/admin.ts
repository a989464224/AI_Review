export type IdentityProvider = {
  uid: string
  name: string
  type: string
  identifierFilter: string | null
  config: string | null
}

export type IdentityProviderPayload = {
  name: string
  type: string
  identifierFilter?: string | null
  config?: string | null
}

export type InstanceSetting = {
  name: string
  value: string | null
  description: string | null
}

export type InstanceSettingPayload = {
  value?: string | null
  description?: string | null
}

/** 管理后台用户视图，roles 为当前持有的角色码集合。 */
export type AdminUser = {
  id: number
  username: string
  nickname: string | null
  status: number
  roles: string[]
  /** 是否为实例的初始管理员（首位注册账号）：不可被其他管理员更新或删除。 */
  initialAdmin: boolean
}

/** 实例访问与策略开关（对应后端 GeneralSetting）。 */
export type GeneralSetting = {
  disallowUserRegistration: boolean
  disallowPasswordAuth: boolean
  forbidChangeUsername: boolean
  forbidChangeNickname: boolean
}

/** 实例初始化状态：空库时首位注册者自动成为管理员。 */
export type BootstrapStatus = {
  initialized: boolean
}

/** 大模型配置（对应后端 instance_setting.MODEL，缺失时回退 .env 环境变量默认值）。 */
export type ModelTarget = {
  enabled: boolean
  baseUrl: string
  apiKey: string
  model: string
}

export type ModelConfig = {
  embedding: ModelTarget
  text: ModelTarget
}

/** 可选文本模型条目（问答页模型切换用；管理页可编辑完整字段）。 */
export type TextModel = {
  id: string
  name: string
  baseUrl: string
  apiKey: string
  model: string
  enabled: boolean
}

/** 模型连通性测试结果。 */
export type ModelTestResult = {
  success: boolean
  message: string
}

/** 单条运行日志。raw 为脱敏后的完整日志行。 */
export type LogEntry = {
  timestamp: string
  level: string
  traceId: string | null
  logger: string
  message: string
  raw: string
}

/** 运行日志分页结果，按时间倒序。 */
export type LogPage = {
  items: LogEntry[]
  page: number
  size: number
  total: number
  hasMore: boolean
}

export type LogLevelFilter = 'ALL' | 'INFO' | 'WARN' | 'ERROR'
