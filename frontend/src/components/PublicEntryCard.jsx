import ReactionBar from "./ReactionBar";

export default function PublicEntryCard({ entry }) {
  return (
    <div className="bg-white rounded-2xl shadow-sm p-6 hover:shadow-md transition-shadow">
      {/* Author */}
      <div className="flex items-center gap-2 mb-4">
        <span className="text-xl">{entry.authorAvatarEmoji}</span>
        <span className="text-sm font-medium text-gray-700">
          {entry.authorUsername}
        </span>
        <span className="text-gray-300">·</span>
        <span className="text-sm text-gray-400">{entry.entryDate}</span>
        {entry.mood && (
          <>
            <span className="text-gray-300">·</span>
            <span className="text-sm">{entry.moodEmoji}</span>
          </>
        )}
      </div>

      {/* Content */}
      {entry.title && (
        <h3 className="font-semibold text-gray-800 text-lg mb-2">
          {entry.title}
        </h3>
      )}
      <p className="text-gray-600 text-sm leading-relaxed line-clamp-4">
        {entry.body}
      </p>

      {/* Word count */}
      <p className="text-xs text-gray-400 mt-3">{entry.wordCount} words</p>

      {/* Reactions */}
      <ReactionBar entryId={entry.id} />
    </div>
  );
}
