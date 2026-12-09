export function adminDestination(value: string | null): string {
  if (!value?.startsWith('/') || value.startsWith('//') || value.includes('\\')) return '/admin'
  const target = new URL(value, window.location.origin)
  if (target.origin !== window.location.origin
      || (target.pathname !== '/admin' && !target.pathname.startsWith('/admin/'))) return '/admin'
  return `${target.pathname}${target.search}${target.hash}`
}
