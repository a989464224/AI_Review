/** 用户设置键，后端限定为 GENERAL / TAGS / EDITOR。 */
export type UserSettingKey = 'GENERAL' | 'TAGS' | 'EDITOR'

export type UserProfile = {
  id: number
  username: string
  displayName: string | null
  description: string | null
  avatarUrl: string | null
  roles: string[]
  createdAt: number
}

export type UpdateProfilePayload = {
  username?: string | null
  displayName?: string | null
  description?: string | null
  avatarUrl?: string | null
}

export type UserSetting = {
  key: string
  value: string
}

export type UpdateUserSettingPayload = {
  key: string
  value: string
}

/** 用户目录检索结果（邀请知识库成员时使用，只含 id / 用户名 / 昵称）。 */
export type DirectoryUser = {
  id: number
  username: string
  nickname: string | null
}
