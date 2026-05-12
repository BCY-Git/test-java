import { ElMessage } from 'element-plus'

const API_BASE = import.meta.env.VITE_API_BASE || '/api/v1'

export async function api(path, options = {}) {
  const token = localStorage.getItem('token')
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {})
  }
  if (token) headers.Authorization = `Bearer ${token}`

  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers
  })
  const text = await response.text()
  const data = text ? JSON.parse(text) : null

  if (!response.ok) {
    const message = data?.detail || '请求失败'
    ElMessage.error(message)
    throw new Error(message)
  }
  return data
}

export const postJson = (path, body) => api(path, { method: 'POST', body: JSON.stringify(body) })
export const putJson = (path, body) => api(path, { method: 'PUT', body: JSON.stringify(body) })
export const patchJson = (path, body) => api(path, { method: 'PATCH', body: JSON.stringify(body) })
export const deleteJson = (path) => api(path, { method: 'DELETE' })
