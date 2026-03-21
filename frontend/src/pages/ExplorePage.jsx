import { useState, useEffect } from "react";
import { Link } from "react-router-dom";
import { getPublicEntries } from "../api/entries";
import { useAuth } from "../context/AuthContext";
import PublicEntryCard from "../components/PublicEntryCard";

export default function ExplorePage() {
  const { user } = useAuth();
  const [entries, setEntries] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    getPublicEntries()
      .then(setEntries)
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="min-h-screen bg-gray-50">
      {/* Top Bar */}
      <div className="bg-white shadow-sm sticky top-0 z-10">
        <div className="max-w-2xl mx-auto px-4 py-4 flex items-center justify-between">
          <h1 className="text-xl font-bold text-purple-600">🌸 Explore</h1>
          <div className="flex items-center gap-3">
            {user ? (
              <Link
                to="/dashboard"
                className="text-sm text-purple-600 font-medium hover:underline"
              >
                My Diary
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="text-sm text-gray-600 hover:text-purple-600"
                >
                  Login
                </Link>
                <Link
                  to="/register"
                  className="text-sm bg-purple-600 text-white px-4 py-2 rounded-xl hover:bg-purple-700 transition-colors"
                >
                  Sign Up
                </Link>
              </>
            )}
          </div>
        </div>
      </div>

      <div className="max-w-2xl mx-auto px-4 py-6">
        {loading ? (
          <div className="text-center py-12 text-gray-400">
            Loading entries...
          </div>
        ) : entries.length === 0 ? (
          <div className="text-center py-12 text-gray-400">
            <p className="text-4xl mb-3">🌿</p>
            <p className="font-medium">No public entries yet</p>
            <p className="text-sm mt-1">Be the first to share your thoughts</p>
          </div>
        ) : (
          <div className="space-y-4">
            {entries.map((entry) => (
              <PublicEntryCard key={entry.id} entry={entry} />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
