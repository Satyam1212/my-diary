import { useState, useEffect } from "react";
import { useAuth } from "../context/AuthContext";
import { getMyEntries } from "../api/entries";
import { getMyStreak } from "../api/streaks";
import StreakCard from "../components/StreakCard";
import EntryCard from "../components/EntryCard";
import NewEntryModal from "../components/NewEntryModal";
import { Link } from "react-router-dom";

export default function DashboardPage() {
  const { user, logout } = useAuth();
  const [entries, setEntries] = useState([]);
  const [streak, setStreak] = useState(null);
  const [showModal, setShowModal] = useState(false);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadData();
  }, []);

  const loadData = async () => {
    try {
      const [entriesData, streakData] = await Promise.all([
        getMyEntries(),
        getMyStreak(),
      ]);
      setEntries(entriesData);
      setStreak(streakData);
    } catch (err) {
      console.error("Failed to load data", err);
    } finally {
      setLoading(false);
    }
  };

  const handleEntryCreated = (newEntry) => {
    setEntries([newEntry, ...entries]);
    getMyStreak().then(setStreak);
  };

  const handleEntryDeleted = (id) => {
    setEntries(entries.filter((e) => e.id !== id));
  };

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <p className="text-gray-500">Loading your diary...</p>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gray-50">
      {/* Top Bar */}
      <div className="bg-white shadow-sm sticky top-0 z-10">
        <div className="max-w-2xl mx-auto px-4 py-4 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <span className="text-2xl">{user.avatarEmoji}</span>
            <div>
              <p className="font-semibold text-gray-800">{user.username}</p>
              <p className="text-xs text-gray-400">My Diary</p>
            </div>
          </div>
          <div className="flex items-center gap-4">
            <Link
              to="/explore"
              className="text-sm text-purple-600 font-medium hover:underline"
            >
              Explore
            </Link>
            <button
              onClick={logout}
              className="text-sm text-gray-500 hover:text-red-500 transition-colors"
            >
              Logout
            </button>
          </div>
        </div>
      </div>

      <div className="max-w-2xl mx-auto px-4 py-6 space-y-6">
        {/* Streak Card */}
        <StreakCard streak={streak} />

        {/* New Entry Button */}
        <button
          onClick={() => setShowModal(true)}
          className="w-full bg-purple-600 text-white py-4 rounded-2xl font-medium hover:bg-purple-700 transition-colors flex items-center justify-center gap-2 text-lg"
        >
          ✍️ Write Today's Entry
        </button>

        {/* Entries List */}
        <div className="space-y-4">
          {entries.length === 0 ? (
            <div className="text-center py-12 text-gray-400">
              <p className="text-4xl mb-3">📖</p>
              <p className="font-medium">No entries yet</p>
              <p className="text-sm mt-1">
                Start writing your first diary entry
              </p>
            </div>
          ) : (
            entries.map((entry) => (
              <EntryCard
                key={entry.id}
                entry={entry}
                onDeleted={handleEntryDeleted}
              />
            ))
          )}
        </div>
      </div>

      {/* New Entry Modal */}
      {showModal && (
        <NewEntryModal
          onClose={() => setShowModal(false)}
          onCreated={handleEntryCreated}
        />
      )}
    </div>
  );
}
