export default function StreakCard({ streak }) {
  if (!streak) return null;

  return (
    <div className="bg-white rounded-2xl shadow-sm p-6 flex gap-6">
      <div className="text-center flex-1">
        <div className="text-4xl font-bold text-purple-600">
          {streak.currentStreak}
        </div>
        <div className="text-sm text-gray-500 mt-1">Current Streak</div>
        <div className="text-xs text-gray-400 mt-1">
          {streak.streakActiveToday ? "✅ Written today" : "⚠️ Write today!"}
        </div>
      </div>

      <div className="w-px bg-gray-100" />

      <div className="text-center flex-1">
        <div className="text-4xl font-bold text-pink-500">
          {streak.longestStreak}
        </div>
        <div className="text-sm text-gray-500 mt-1">Longest Streak</div>
        <div className="text-xs text-gray-400 mt-1">
          {streak.lastEntryDate
            ? `Last entry: ${streak.lastEntryDate}`
            : "No entries yet"}
        </div>
      </div>
    </div>
  );
}
