import client from './client'

export const createEntry = async (data) => {
  const response = await client.post('/entries', data)
  return response.data
}

export const getMyEntries = async () => {
  const response = await client.get('/entries')
  return response.data
}

export const updateEntry = async (id, data) => {
  const response = await client.put(`/entries/${id}`, data)
  return response.data
}

export const deleteEntry = async (id) => {
  await client.delete(`/entries/${id}`)
}

export const getPublicEntries = async () => {
  const response = await client.get('/entries/public')
  return response.data
}