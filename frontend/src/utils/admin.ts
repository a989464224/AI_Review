/** 判断角色列表是否包含管理员角色。管理入口的可见性统一走这里，普通用户看不到管理分区。 */
export function isAdminUser(roles: string[] | undefined | null): boolean {
  return roles?.includes('ROLE_ADMIN') ?? false
}
