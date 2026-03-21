import { useState } from "react";
import { deleteEntry } from "../api/entries";

const MOOD_COLORS = {
  happy: "bg-yellow-50 text-yellow-600",
  sad: "bg-blue-50 text-blue-600",
  angry: "bg-red-50 text-red-600",
  anxious: "bg-orange-50 text-orange-600",
  calm: "bg-green-50 text-green-600",
  excited: "bg-purple-50 text-purple-600",
};

export default function EntryCard({ entry, onDeleted }) {
  const [deleting, setDeleting] = useState(false);

  const handleDelete = async () => {
    if (!confirm("Delete this entry?")) return;
    setDeleting(true);
    try {
      await deleteEntry(entry.id);
      onDeleted(entry.id);
    } catch {
      alert("Failed to delete entry");
    } finally {
      setDeleting(false);
    }
  };

  const moodColor = MOOD_COLORS[entry.mood] || "bg-gray-50 text-gray-600";

  return (
    <div className="bg-white rounded-2xl shadow-sm p-6 hover:shadow-md transition-shadow">
      <div className="flex items-start justify-between mb-3">
        <div>
          <h3 className="font-semibold text-gray-800 text-lg">
            {entry.title || "Untitled"}
          </h3>
          <p className="text-sm text-gray-400 mt-1">{entry.entryDate}</p>
        </div>
        <div className="flex items-center gap-2">
          {entry.mood && (
            <span
              className={`text-xs px-3 py-1 rounded-full font-medium ${moodColor}`}
            >
              {entry.moodEmoji} {entry.mood}
            </span>
          )}
          {entry.isPublic && (
            <span className="text-xs px-3 py-1 rounded-full bg-purple-50 text-purple-600 font-medium">
              Public
            </span>
          )}
        </div>
      </div>

      <p className="text-gray-600 text-sm leading-relaxed line-clamp-3">
        {entry.body}
      </p>

      <div className="flex items-center justify-between mt-4 pt-4 border-t border-gray-50">
        <span className="text-xs text-gray-400">{entry.wordCount} words</span>
        <button
          onClick={handleDelete}
          disabled={deleting}
          className="text-xs text-red-400 hover:text-red-600 transition-colors disabled:opacity-50"
        >
          {deleting ? "Deleting..." : "Delete"}
        </button>
      </div>
    </div>
  );
}
