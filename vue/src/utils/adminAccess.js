export const moduleForPath = {
  '/home': 'overview',
  '/goods': 'goods',
  '/category': 'goods',
  '/orders': 'orders',
  '/posts': 'content',
  '/help': 'content',
  '/comment': 'content',
  '/circles': 'content',
  '/notice': 'notice',
  '/feedback': 'feedback',
  '/user': 'users',
  '/address': 'users',
  '/admin': 'security',
  '/roles': 'security',
  '/inquiryMonitor': 'monitor',
  '/modelMonitor': 'monitor',
  '/operationLogs': 'monitor',
}
export function allowed(path, permissions) {
  return !moduleForPath[path] || permissions.includes('*') || permissions.includes(moduleForPath[path])
}
