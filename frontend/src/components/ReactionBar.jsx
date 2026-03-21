import { useState, useEffect } from "react";
import { getReactions, addReaction, removeReaction } from "../api/reactions";
import { useAuth } from "../context/AuthContext";

const EMOJI_OPTIONS = ["🤍", "🌸", "💭", "✨", "🥹", "🌿"];

export default function ReactionBar({ entryId }) {
  const { user } = useAuth();
  const [reactions, setReactions] = useState([]);
  const [myReaction, setMyReaction] = useState(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    loadReactions();
  }, [entryId]);

  const loadReactions = async () => {
    try {
      const data = await getReactions(entryId);
      setReactions(data);
      if (user) {
        const mine = data.find((r) => r.username === user.username);
        setMyReaction(mine?.emoji || null);
      }
    } catch {
      // silent fail
    }
  };

  const handleReact = async (emoji) => {
    if (!user) return;
    setLoading(true);
    try {
      if (myReaction === emoji) {
        await removeReaction(entryId);
        setMyReaction(null);
        setReactions(reactions.filter((r) => r.username !== user.username));
      } else {
        await addReaction(entryId, emoji);
        setMyReaction(emoji);
        const updated = reactions.filter((r) => r.username !== user.username);
        setReactions([...updated, { username: user.username, emoji }]);
      }
    } catch {
      // silent fail
    } finally {
      setLoading(false);
    }
  };

  const countEmoji = (emoji) =>
    reactions.filter((r) => r.emoji === emoji).length;

  return (
    <div className="flex gap-2 flex-wrap mt-4 pt-4 border-t border-gray-50">
      {EMOJI_OPTIONS.map((emoji) => {
        const count = countEmoji(emoji);
        const isSelected = myReaction === emoji;
        return (
          <button
            key={emoji}
            onClick={() => handleReact(emoji)}
            disabled={loading || !user}
            className={`flex items-center gap-1 px-3 py-1.5 rounded-full text-sm
              transition-all border
              ${
                isSelected
                  ? "bg-purple-100 border-purple-400 text-purple-700 font-medium"
                  : count > 0
                    ? "bg-gray-50 border-gray-200 text-gray-600 hover:border-purple-300"
                    : "bg-white border-gray-100 text-gray-400 hover:border-gray-300"
              }
              ${!user ? "cursor-default" : "cursor-pointer"}
              disabled:opacity-50`}
          >
            <span>{emoji}</span>
            {count > 0 && <span>{count}</span>}
          </button>
        );
      })}
      {!user && (
        <span className="text-xs text-gray-400 self-center ml-1">
          Login to react
        </span>
      )}
    </div>
  );
}
