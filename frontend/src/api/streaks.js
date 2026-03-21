import client from './client'

export const getMyStreak = async () => {
  const response = await client.get('/streaks')
  return response.data
}