import { useState } from "react";
import { createEntry } from "../api/entries";

const MOOD_OPTIONS = [
  { value: "happy", emoji: "😊" },
  { value: "sad", emoji: "😢" },
  { value: "angry", emoji: "😠" },
  { value: "anxious", emoji: "😰" },
  { value: "calm", emoji: "😌" },
  { value: "excited", emoji: "🤩" },
];

export default function NewEntryModal({ onClose, onCreated }) {
  const [form, setForm] = useState({
    title: "",
    body: "",
    entryDate: new Date().toISOString().split("T")[0],
    mood: "",
    moodEmoji: "",
    isPublic: false,
  });
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const handleChange = (e) => {
    const value =
      e.target.type === "checkbox" ? e.target.checked : e.target.value;
    setForm({ ...form, [e.target.name]: value });
  };

  const handleMood = (mood) => {
    setForm({ ...form, mood: mood.value, moodEmoji: mood.emoji });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setLoading(true);

    try {
      const entry = await createEntry(form);
      onCreated(entry);
      onClose();
    } catch (err) {
      const response = err.response?.data;
      if (response?.errors) {
        setError(Object.values(response.errors)[0]);
      } else {
        setError(response?.error || "Something went wrong");
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
      <div className="bg-white rounded-2xl shadow-xl p-8 w-full max-w-lg max-h-[90vh] overflow-y-auto">
        <div className="flex items-center justify-between mb-6">
          <h2 className="text-xl font-bold text-gray-800">New Entry ✍️</h2>
          <button
            onClick={onClose}
            className="text-gray-400 hover:text-gray-600 text-2xl leading-none"
          >
            ×
          </button>
        </div>

        {error && (
          <div className="bg-red-50 text-red-600 px-4 py-3 rounded-lg mb-4 text-sm">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              Title (optional)
            </label>
            <input
              type="text"
              name="title"
              value={form.title}
              onChange={handleChange}
              placeholder="Give your entry a title..."
              className="w-full px-4 py-3 border border-gray-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-purple-300"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              Date
            </label>
            <input
              type="date"
              name="entryDate"
              value={form.entryDate}
              onChange={handleChange}
              className="w-full px-4 py-3 border border-gray-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-purple-300"
              required
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              How are you feeling?
            </label>
            <div className="flex gap-2 flex-wrap">
              {MOOD_OPTIONS.map((mood) => (
                <button
                  key={mood.value}
                  type="button"
                  onClick={() => handleMood(mood)}
                  className={`px-3 py-2 rounded-xl border-2 text-sm transition-colors ${
                    form.mood === mood.value
                      ? "border-purple-500 bg-purple-50"
                      : "border-gray-200 hover:border-purple-300"
                  }`}
                >
                  {mood.emoji} {mood.value}
                </button>
              ))}
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              Write your thoughts...
            </label>
            <textarea
              name="body"
              value={form.body}
              onChange={handleChange}
              placeholder="What's on your mind today?"
              rows={6}
              className="w-full px-4 py-3 border border-gray-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-purple-300 resize-none"
              required
            />
          </div>

          <div className="flex items-center gap-3">
            <input
              type="checkbox"
              name="isPublic"
              id="isPublic"
              checked={form.isPublic}
              onChange={handleChange}
              className="w-4 h-4 accent-purple-600"
            />
            <label htmlFor="isPublic" className="text-sm text-gray-700">
              Make this entry public
            </label>
          </div>

          <div className="flex gap-3 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="flex-1 px-4 py-3 border border-gray-200 rounded-xl text-gray-600 hover:bg-gray-50 transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={loading}
              className="flex-1 bg-purple-600 text-white py-3 rounded-xl font-medium hover:bg-purple-700 transition-colors disabled:opacity-50"
            >
              {loading ? "Saving..." : "Save Entry"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
