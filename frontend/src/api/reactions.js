import client from './client'

export const getReactions = async (entryId) => {
  const response = await client.get(`/entries/${entryId}/reactions`)
  return response.data
}

export const addReaction = async (entryId, emoji) => {
  const response = await client.post(`/entries/${entryId}/reactions`, { emoji })
  return response.data
}

export const removeReaction = async (entryId) => {
  await client.delete(`/entries/${entryId}/reactions`)
}